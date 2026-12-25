package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.data.model.ShiftStatus
import com.moamen.pos.data.paymentSplit
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.shift.ShiftCashCalculator
import com.moamen.pos.domain.shift.ShiftCashEntry
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrintDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DEFAULT_STORE_NAME = "المتجر"

internal class ShiftRecords(
    val orders: () -> List<Order>,
    val returns: () -> List<ReturnTransaction>,
    val expenses: () -> List<Expense>,
    val cashTransactions: () -> List<CashTransaction>,
)

internal class ShiftSession(
    /** لقراءة اسم المتجر والعملة والكاشير الحاليين. */
    val appSettings: () -> AppSettings,
    /** يُستدعى باسم الكاشير الجديد ليُحفظ في إعدادات التطبيق. */
    val onCashierChanged: (String) -> Unit,
    val currentUserId: () -> Long? = { null },
    val onShiftClosed: () -> Unit = {},
)

internal class ShiftLabels(
    val rounding: () -> String = { "" },
    val zDetails: () -> ZDetailLabels = { ZDetailLabels() },
)

/**
 * منطق الورديات: الحساب اللحظي، فتح الوردية، إغلاقها، حذفها، وتقارير X وZ.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor.
 * [PosViewModel] يحتفظ بنفس الدوال العامة ويفوّض إليه، فلا تتغير أي شاشة.
 *
 * @param records دوال تُستدعى وقت كل حساب لقراءة أحدث القوائم (لا تُحفظ نتائجها).
 * @param session حالة الجلسة الحالية وما يترتب على تغيّر الوردية.
 * @param labels عناوين سطور تقارير الوردية.
 */
internal class ShiftOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val records: ShiftRecords,
    private val session: ShiftSession,
    private val labels: ShiftLabels = ShiftLabels(),
) {
    private val _actionInProgress = MutableStateFlow(false)

    fun calculateShiftLiveStats(
        shift: Shift,
        source: ShiftRecords = records,
    ): ShiftLiveStats {
        val startTime = shift.startTime
        val endTime = shift.endTime ?: System.currentTimeMillis()

        // Direct association by shiftId with legacy fallback to timestamp window
        val shiftOrders =
            source.orders().filter {
                (
                    (it.shiftId != null && it.shiftId == shift.id) ||
                        (it.shiftId == null && it.createdAt in startTime..endTime)
                ) &&
                    ShiftCashCalculator.countsAsShiftSale(it.status)
            }

        // المرحلة 5-أ: المرتجعات والمصروفات وحركات الكاش تُنسب للوردية بمعرّفها مباشرة؛
        // الصفوف غير المنسوبة (قديمة) فقط تُحتسب بنافذة التوقيت.
        fun inShift(
            rowShiftId: Long?,
            timestamp: Long,
        ) = ShiftCashCalculator.belongsToShift(rowShiftId, timestamp, shift.id, startTime, endTime)
        val shiftReturns = source.returns().filter { inShift(it.shiftId, it.createdAt) }
        val shiftExpenses = source.expenses().filter { inShift(it.shiftId, it.date) }
        val shiftCashTx = source.cashTransactions().filter { inShift(it.shiftId, it.timestamp) }

        // B3: التوزيع من الأجزاء المحفوظة (نقدي/بطاقة/QR/آجل) مع رجوع للمنطق القديم للفواتير القديمة فقط
        val shiftSplits = shiftOrders.map { it.paymentSplit() }
        val cashSales = shiftSplits.sumOf { it.cash }
        val cardSales = shiftSplits.sumOf { it.card }
        val qrSales = shiftSplits.sumOf { it.qr }
        val creditSales = shiftSplits.sumOf { it.credit }

        val totalSales = shiftOrders.sumOf { it.totalAmount }
        // المرتجعات كإيراد بقيمتها الكاملة، أما النقد الخارج من الدرج فبالمبلغ الفعلي (بدون الدين الملغي)
        val totalReturns = shiftReturns.sumOf { it.totalRefundAmount }
        val cashReturns = ReturnSettlement.cashRefundsOf(shiftReturns)
        val totalExpenses = shiftExpenses.sumOf { it.amount }
        val totalTax = shiftOrders.sumOf { it.taxAmount }

        val expectedCashInDrawer =
            ShiftCashCalculator.calculateExpectedCash(
                openingCash = shift.openingCash,
                cashSales = cashSales,
                cashReturns = cashReturns,
                expenses = totalExpenses,
                cashTransactions =
                    shiftCashTx.map { ShiftCashEntry(it.type, it.category, it.amount, it.reason) },
            )

        val durationMillis = endTime - startTime
        val hours = (durationMillis / (1000 * 60 * 60)).toInt()
        val minutes = ((durationMillis / (1000 * 60)) % 60).toInt()
        val durationFormatted = if (hours > 0) "$hours ساعة و $minutes دقيقة" else "$minutes دقيقة"

        return ShiftLiveStats(
            shift = shift,
            currentCashSales = cashSales,
            currentCardSales = cardSales,
            currentQrSales = qrSales,
            currentCreditSales = creditSales,
            currentRounding = shiftOrders.sumOf { it.roundingAdjustment },
            roundingLabel = labels.rounding(),
            currentTotalSales = totalSales,
            currentReturns = totalReturns,
            currentExpenses = totalExpenses,
            currentTax = totalTax,
            currentOrdersCount = shiftOrders.size,
            currentExpectedCash = expectedCashInDrawer,
            durationFormatted = durationFormatted,
        )
    }

    // يتحقق من الصلاحية والعهدة وتفرد الوردية، ثم يعرض نتيجة معاملة البدء.
    @Suppress("CyclomaticComplexMethod", "LongMethod", "ReturnCount")
    fun startShift(
        openingCash: Long,
        cashierName: String,
        notes: String,
        onResult: (Shift?, String?) -> Unit,
    ) {
        if (!permissions.has(Permission.SHIFTS)) {
            onResult(null, PERMISSION_DENIED_MESSAGE)
            return
        }
        if (openingCash < 0L) {
            onResult(null, "يرجى إدخال مبلغ عهدة افتتاحية صحيح")
            return
        }
        if (session.appSettings().requireOpeningCash && openingCash == 0L) {
            onResult(null, "العهدة الافتتاحية مطلوبة من الإعدادات. أدخل مبلغاً أكبر من صفر.")
            return
        }
        if (_actionInProgress.value) return
        _actionInProgress.value = true

        scope.launch(AppDispatchers.io) {
            try {
                val currentOpenShift = repository.getActiveShiftSync()
                if (currentOpenShift != null) {
                    withContext(Dispatchers.Main) {
                        _actionInProgress.value = false
                        onResult(
                            null,
                            "توجد وردية مفتوحة بالفعل (رقم: ${currentOpenShift.shiftNumber} - الكاشير: ${currentOpenShift.cashierName}). يرجى إغلاقها أولاً قبل فتح وردية جديدة.",
                        )
                    }
                    return@launch
                }

                val effectiveCashier = cashierName.ifBlank { session.appSettings().currentCashierName }

                val newShift =
                    Shift(
                        // الرقم (مثل A-12) وdeviceId وseq يُسندها DAO داخل المعاملة؛ هذه القيمة مؤقتة وتُتجاهل
                        shiftNumber = "",
                        cashierName = effectiveCashier,
                        startTime = System.currentTimeMillis(),
                        openingCash = openingCash,
                        expectedCash = openingCash,
                        status = ShiftStatus.OPEN,
                        notes = notes,
                    )
                val id = repository.startShiftTransaction(newShift, session.currentUserId())
                if (id <= 0L) {
                    val activeShift = repository.getActiveShiftSync()
                    val message =
                        activeShift?.let {
                            "توجد وردية مفتوحة بالفعل (رقم: ${it.shiftNumber} - الكاشير: ${it.cashierName}). يرجى إغلاقها أولاً قبل فتح وردية جديدة."
                        } ?: "تعذر فتح الوردية. تحقق من مبلغ العهدة وحاول مرة أخرى."
                    withContext(Dispatchers.Main) {
                        _actionInProgress.value = false
                        onResult(null, message)
                    }
                    return@launch
                }
                // تُقرأ من القاعدة (لا newShift.copy): فيها الرقم الصادر وdeviceId وseq، ومنها تُغلق الوردية لاحقاً
                val createdShift = repository.getShiftById(id) ?: newShift.copy(id = id)

                // Update app settings cashier if different
                if (cashierName.isNotBlank() && cashierName != session.appSettings().currentCashierName) {
                    session.onCashierChanged(cashierName)
                }

                withContext(Dispatchers.Main) {
                    _actionInProgress.value = false
                    onResult(createdShift, null)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                withContext(Dispatchers.Main) {
                    _actionInProgress.value = false
                    onResult(null, "فشل فتح الوردية: ${e.localizedMessage}")
                }
            }
        }
    }

    fun closeShift(
        shift: Shift,
        actualCash: Long,
        closingNotes: String,
        onResult: (Shift?, String?, String?) -> Unit,
    ) {
        if (!permissions.has(Permission.SHIFTS)) {
            onResult(null, null, PERMISSION_DENIED_MESSAGE)
            return
        }
        if (shift.status != ShiftStatus.OPEN || actualCash < 0L) {
            onResult(null, null, "بيانات إغلاق الوردية غير صالحة")
            return
        }
        if (_actionInProgress.value) return
        _actionInProgress.value = true

        scope.launch(AppDispatchers.io) {
            try {
                // القراءة والحساب والإغلاق معاملة واحدة، فلا تسقط حركة تُضاف لحظة الإغلاق
                val (closedShift, stats) =
                    repository.inTransaction {
                        val orders = repository.readAllOrders()
                        val returns = repository.readAllReturns()
                        val expenses = repository.readAllExpenses()
                        val cash = repository.readAllCash()
                        val stats = calculateShiftLiveStats(shift, ShiftRecords({ orders }, { returns }, { expenses }, { cash }))
                        val endTime = System.currentTimeMillis()
                        val diff = actualCash - stats.currentExpectedCash

                        val closedShift =
                            shift.copy(
                                endTime = endTime,
                                expectedCash = stats.currentExpectedCash,
                                actualCash = actualCash,
                                cashDifference = diff,
                                totalCashSales = stats.currentCashSales,
                                totalCardSales = stats.currentCardSales,
                                totalQrSales = stats.currentQrSales,
                                totalSales = stats.currentTotalSales,
                                totalReturns = stats.currentReturns,
                                totalExpenses = stats.currentExpenses,
                                totalTax = stats.currentTax,
                                orderCount = stats.currentOrdersCount,
                                status = ShiftStatus.CLOSED,
                                closingNotes = closingNotes,
                            )
                        val closeCash =
                            if (actualCash > 0L) {
                                CashTransaction(
                                    type = CashTxType.OUT,
                                    amount = actualCash,
                                    reason = "تسوية وإغلاق الوردية #${shift.shiftNumber} وتوريد النقدية للخزينة",
                                    timestamp = endTime,
                                    category = CashCategory.SHIFT_CLOSE,
                                    refId = shift.id,
                                    shiftId = shift.id,
                                    userId = session.currentUserId(),
                                )
                            } else {
                                null
                            }
                        check(repository.closeShiftTransaction(closedShift, closeCash, session.currentUserId())) {
                            "shift_close_failed"
                        }
                        closedShift to stats
                    }

                val receiptText = loadZReportText(closedShift, stats)
                session.onShiftClosed()
                withContext(Dispatchers.Main) {
                    _actionInProgress.value = false
                    onResult(closedShift, receiptText, null)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                withContext(Dispatchers.Main) {
                    _actionInProgress.value = false
                    onResult(null, null, "فشل إغلاق وتقفيل الوردية: ${e.localizedMessage}")
                }
            } catch (e: IllegalStateException) {
                withContext(Dispatchers.Main) {
                    _actionInProgress.value = false
                    onResult(null, null, "فشل إغلاق وتقفيل الوردية: ${e.localizedMessage}")
                }
            }
        }
    }

    /** يرجع النتيجة على الخيط الرئيسي: (true، "") عند الحذف، أو (false، سبب الرفض). */
    fun deleteShift(
        shiftId: Long,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.SHIFTS)) {
            onResult(false, "ليست لديك صلاحية حذف الورديات")
            return
        }
        scope.launch(AppDispatchers.io) {
            val deleted = repository.deleteShift(shiftId, session.currentUserId())
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onResult(deleted, if (deleted) "" else "لا يمكن حذف وردية مرتبطة بطلبات أو مرتجعات أو دفعات أو حركات خزينة أو مصروفات")
            }
        }
    }

    /** تقرير Z مع التفاصيل المقروءة من القاعدة إن كان مفتاح «تقرير Z تفصيلي» مفعّلاً. */
    suspend fun loadZReportText(
        shift: Shift,
        stats: ShiftLiveStats? = null,
    ): String {
        val settings = session.appSettings()
        val store = settings.storeName.ifBlank { DEFAULT_STORE_NAME }
        return ShiftReportFormatter.zReport(shift, stats, store, settings.currencySymbol, loadZExtra(shift))
    }

    private suspend fun loadZExtra(shift: Shift): ZExtra? {
        if (!session.appSettings().detailedZReport) return null
        return ZExtra(repository.loadZReportDetails(shift), labels.zDetails())
    }

    fun generateZReportText(
        shift: Shift,
        stats: ShiftLiveStats? = null,
    ): String {
        val settings = session.appSettings()
        return ShiftReportFormatter.zReport(shift, stats, settings.storeName.ifBlank { DEFAULT_STORE_NAME }, settings.currencySymbol)
    }

    /** تقرير الوردية كمستند طباعة بالصورة: X (لحظي) أو Z (إغلاق). نفس محتوى النص المعروض. */
    suspend fun shiftReportDocument(
        shift: Shift,
        isXReport: Boolean,
    ): PrintDocument {
        val settings = session.appSettings()
        val store = settings.storeName.ifBlank { DEFAULT_STORE_NAME }
        return if (isXReport) {
            ShiftReportFormatter.xDocument(shift, calculateShiftLiveStats(shift), store, settings.currencySymbol)
        } else {
            ShiftReportFormatter.zDocument(shift, null, store, settings.currencySymbol, loadZExtra(shift))
        }
    }

    fun generateXReportText(shift: Shift): String {
        val stats = calculateShiftLiveStats(shift)
        val settings = session.appSettings()
        return ShiftReportFormatter.xReport(shift, stats, settings.storeName.ifBlank { DEFAULT_STORE_NAME }, settings.currencySymbol)
    }
}
