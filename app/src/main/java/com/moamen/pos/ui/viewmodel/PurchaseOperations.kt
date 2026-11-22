package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.data.model.AppResult
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnWithItems
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.EscPosHelper
import com.moamen.pos.util.Money
import com.moamen.pos.util.appErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * منطق المشتريات والتوريد (فواتير الشراء، سداد الموردين، الإلغاء، المرتجع، التعديل).
 *
 * لا يعرف شيئًا عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor.
 * [PosViewModel] يحتفظ بنفس الدوال العامة ويفوّض إليه، فلا تتغير أي شاشة.
 *
 * @param hasPurchasesPermission تُستدعى وقت كل عملية (لا تُحفظ نتيجتها) لقراءة المستخدم الحالي.
 * @param appSettings تُستدعى وقت الطباعة لقراءة اسم المتجر والعملة الحاليين.
 * @param logFailure لتسجيل الخطأ دون كشف تفاصيله للمستخدم.
 */
@Suppress("LongParameterList") // تبعيات تفويض PosViewModel؛ دمجها في حامل لا يضيف معنى سلوكياً
internal class PurchaseOperations(
    private val scope: CoroutineScope,
    private val context: Context,
    private val repository: PosRepository,
    private val lookups: LookupRepository,
    private val hasPurchasesPermission: () -> Boolean,
    private val appSettings: () -> AppSettings,
    private val logFailure: (Throwable) -> Unit,
    private val currentUserId: () -> Long? = { null },
) {
    // --- حالة تعديل فاتورة شراء ---
    private val _editingInvoice = MutableStateFlow<PurchaseInvoice?>(null)
    val editingInvoice: StateFlow<PurchaseInvoice?> = _editingInvoice.asStateFlow()

    private val _editingItems = MutableStateFlow<List<PurchaseItem>>(emptyList())
    val editingItems: StateFlow<List<PurchaseItem>> = _editingItems.asStateFlow()

    // --- إنشاء / تعديل الفاتورة ---
    fun createInvoice(
        supplierId: Long,
        supplierName: String,
        items: List<PurchaseItem>,
        paidAmount: Long,
        paymentType: String,
        notes: String,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!hasPurchasesPermission()) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        if (items.isEmpty()) {
            onComplete(false, "يجب إضافة صنف واحد على الأقل لفاتورة التوريد!")
            return
        }
        val total = items.sumOf { it.totalCost }
        if (total < 0L || paidAmount < 0L || paidAmount > total) {
            onComplete(false, "تحقق من إجمالي الفاتورة والمبلغ المسدد؛ لا يمكن أن يتجاوز السداد قيمة الفاتورة.")
            return
        }
        if (paymentType == PurchasePaymentType.CREDIT && paidAmount > 0L) {
            onComplete(false, "اختر السداد النقدي أو البنكي عند تسجيل دفعة، أو اجعل المبلغ المسدد صفرًا للشراء الآجل.")
            return
        }
        val paymentStatus =
            when {
                paidAmount >= total -> PurchasePaymentStatus.PAID
                paidAmount > 0L -> PurchasePaymentStatus.PARTIAL
                else -> PurchasePaymentStatus.UNPAID
            }
        val oldEditInvoice = _editingInvoice.value

        val invoice =
            PurchaseInvoice(
                // الرقم (مثل A-7) وdeviceId وseq يُسندها DAO داخل معاملة الحفظ، فهذه القيمة مؤقتة وتُتجاهل.
                // فاتورة التعديل تأخذ رقماً جديداً (القديمة تُلغى وتبقى برقمها): إعادة استعمال الرقم كانت ستكسر القيد الفريد.
                invoiceNumber = "",
                supplierId = supplierId,
                supplierName = supplierName,
                totalAmount = total,
                paidAmount = paidAmount,
                paymentType = paymentType,
                paymentStatus = paymentStatus,
                notes = notes,
                createdAt = System.currentTimeMillis(),
            )

        scope.launch {
            try {
                val id =
                    if (oldEditInvoice != null) {
                        when (val result = repository.updatePurchaseInvoice(oldEditInvoice.id, invoice, items, currentUserId())) {
                            is AppResult.Success -> {
                                result.value
                            }

                            is AppResult.Failure -> {
                                onComplete(false, context.appErrorMessage(result.error))
                                return@launch
                            }
                        }
                    } else {
                        repository.executePurchase(invoice, items, currentUserId())
                    }
                if (id > 0) {
                    _editingInvoice.value = null
                    _editingItems.value = emptyList()
                    val invoiceNumber = repository.getPurchaseInvoiceById(id)?.invoiceNumber.orEmpty()
                    val msg =
                        if (oldEditInvoice != null) {
                            "تم حفظ تعديلات فاتورة المشتريات: صدرت الفاتورة #$invoiceNumber بدلاً من #${oldEditInvoice.invoiceNumber} (ألغيت القديمة) وتم تحديث المخزون والصندوق بنجاح!"
                        } else {
                            "تم تسجيل فاتورة الشراء والتوريد #$invoiceNumber وتحديث المخزون بنجاح!"
                        }
                    onComplete(true, msg)
                } else {
                    onComplete(false, "حدث خطأ أثناء حفظ فاتورة التوريد")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                onComplete(false, "فشل تسجيل الفاتورة: ${e.localizedMessage}")
            }
        }
    }

    fun createInvoice(
        supplierId: Long,
        supplierName: String,
        items: List<PurchaseItem>,
        paidAmount: Double,
        paymentType: String,
        notes: String,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!hasPurchasesPermission()) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        createInvoice(
            supplierId = supplierId,
            supplierName = supplierName,
            items = items,
            paidAmount = Money.fromPounds(paidAmount),
            paymentType = paymentType,
            notes = notes,
            onComplete = onComplete,
        )
    }

    // --- سداد المورد ---
    fun paySupplierBalance(
        supplierId: Long,
        amount: Long,
        notes: String,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!hasPurchasesPermission()) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        if (amount <= 0L) {
            onComplete(false, "يرجى إدخال مبلغ سداد صحيح أكبر من الصفر")
            return
        }
        scope.launch {
            try {
                val success = repository.paySupplierDebt(supplierId, amount, notes)
                if (success) {
                    onComplete(true, "تم تسجيل سند صرف وسداد مبلغ ${Money.format(amount)} للمورد بنجاح!")
                } else {
                    onComplete(false, "تعذر سداد الحساب، تأكد من بيانات المورد")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                onComplete(false, "خطأ أثناء السداد: ${e.localizedMessage}")
            }
        }
    }

    fun paySupplierBalance(
        supplierId: Long,
        amount: Double,
        notes: String,
        onComplete: (Boolean, String) -> Unit,
    ) {
        paySupplierBalance(supplierId, Money.fromPounds(amount), notes, onComplete)
    }

    // --- الحذف ---
    fun deleteInvoice(
        invoiceId: Long,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!hasPurchasesPermission()) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            try {
                val deleted = repository.deletePurchaseInvoice(invoiceId)
                if (deleted) {
                    onComplete(true, "تم حذف الفاتورة الفارغة.")
                } else {
                    onComplete(false, "لا يمكن حذف فاتورة توريد مسجلة؛ استخدم إجراء إلغاء موثق لتسوية أثرها.")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                onComplete(false, "تعذر حذف الفاتورة: ${e.localizedMessage}")
            }
        }
    }

    // --- التعديل والتحميل ---
    fun loadInvoiceForEdit(
        invoice: PurchaseInvoice,
        onLoaded: () -> Unit,
    ) {
        scope.launch {
            val items = repository.getPurchaseItemsForInvoiceSync(invoice.id)
            _editingItems.value = items
            _editingInvoice.value = invoice
            onLoaded()
        }
    }

    fun clearEditingInvoice() {
        _editingInvoice.value = null
        _editingItems.value = emptyList()
    }

    fun loadItemsSync(
        invoiceId: Long,
        onLoaded: (List<PurchaseItem>) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        scope.launch {
            try {
                val items = repository.getPurchaseItemsForInvoiceSync(invoiceId)
                onLoaded(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                logFailure(e)
                onFailure("تعذر تحميل أصناف فاتورة التوريد.")
            }
        }
    }

    /** مرتجعات فاتورة شراء مع بنودها، الأحدث أولاً (لطباعة إيصال المرتجع، المرحلة 8). */
    fun loadReturnsWithItems(
        invoiceId: Long,
        onLoaded: (List<PurchaseReturnWithItems>) -> Unit,
    ) {
        scope.launch {
            try {
                onLoaded(repository.getPurchaseReturnsWithItems(invoiceId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                logFailure(e)
                onLoaded(emptyList())
            }
        }
    }

    fun loadReturnQuantities(
        invoiceId: Long,
        onLoaded: (Map<Long, Long>) -> Unit,
    ) {
        scope.launch {
            val quantities =
                lookups
                    .getPurchaseReturnMovements(invoiceId)
                    .groupBy { it.itemId }
                    .mapValues { (_, movements) -> movements.sumOf { -it.qtyDelta } }
            onLoaded(quantities)
        }
    }

    // --- الإلغاء والمرتجع ---
    fun cancelInvoice(
        invoiceId: Long,
        reason: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!hasPurchasesPermission()) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            try {
                when (val result = repository.cancelPurchaseInvoice(invoiceId, reason, currentUserId())) {
                    is AppResult.Success -> {
                        if (result.value) {
                            onResult(true, "تم إلغاء فاتورة المشتريات وتعديل المخزون والصندوق بنجاح.")
                        } else {
                            onResult(false, "تعذر الإلغاء: الفاتورة ملغاة مسبقاً أو عليها مرتجعات مسجلة.")
                        }
                    }

                    is AppResult.Failure -> {
                        onResult(false, context.appErrorMessage(result.error))
                    }
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                onResult(false, "خطأ أثناء الإلغاء: ${e.localizedMessage}")
            }
        }
    }

    fun processReturn(
        invoice: PurchaseInvoice,
        returnedQuantities: Map<Long, Long>,
        refundMethod: String,
        reason: String,
        onResult: (Boolean, String, Long) -> Unit,
    ) {
        if (!hasPurchasesPermission()) {
            onResult(false, PERMISSION_DENIED_MESSAGE, 0L)
            return
        }
        scope.launch {
            try {
                if (returnedQuantities.isEmpty() || returnedQuantities.values.all { it <= 0L }) {
                    onResult(false, "يرجى تحديد كمية صنف واحد على الأقل لإرجاعه.", 0L)
                    return@launch
                }
                val refundAmount =
                    when (
                        val result =
                            repository.processPurchaseReturn(
                                invoice.id,
                                returnedQuantities,
                                refundMethod,
                                reason,
                                currentUserId(),
                            )
                    ) {
                        is AppResult.Success -> {
                            result.value
                        }

                        is AppResult.Failure -> {
                            onResult(false, context.appErrorMessage(result.error), 0L)
                            return@launch
                        }
                    }
                if (refundAmount > 0L) {
                    onResult(true, "تم إرجاع المواد للمورد بنجاح وتسوية المبلغ المسترد!", refundAmount)
                } else {
                    onResult(false, "تعذر إتمام مرتجع المشتريات، يرجى مراجعة الكميات المحددة.", 0L)
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                onResult(false, "خطأ أثناء تسجيل المرتجع: ${e.localizedMessage}", 0L)
            }
        }
    }

    /** يبني نص إيصال فاتورة الشراء المحفوظة ويسلّمه إلى [onReady]. */
    fun reprintInvoice(
        invoice: PurchaseInvoice,
        onReady: (String) -> Unit,
    ) {
        scope.launch {
            val items = repository.getPurchaseItemsForInvoiceSync(invoice.id)
            val settings = appSettings()
            val storeName = settings.storeName.ifBlank { "Mo'men POS" }
            val currency = settings.currencySymbol
            val receipt = EscPosHelper.buildPurchaseReceiptText(invoice, items, storeName, currency)
            onReady(receipt)
        }
    }
}
