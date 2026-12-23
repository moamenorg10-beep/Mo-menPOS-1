package com.moamen.pos.ui.screens.reports

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.ReportData
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReportsViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.ReportsPrefs
import com.moamen.pos.util.SavedReportPeriod
import kotlinx.coroutines.CancellationException
import org.koin.androidx.compose.koinViewModel
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * صفحة «الاستعلامات» (خطة تحويل صفحة الاستعلامات — المرحلة 1).
 * تبقى نقطة الدخول `reports` وحارس `canAccessReports` في MainActivity كما هما. الصفحة قائمة أقسام وصفوف مبنية
 * من [ReportCatalog]، وكل صف يفتح عارضًا: الصفوف المنقولة من التبويبات القديمة تعرض محتواها القديم نفسه،
 * وباقي الصفوف تعرض [ReportViewerScreen]: جدول مبنيّ من [SalesStoreReports] (المرحلة 2: المتجر والمبيعات) أو [CustomerReports] (المرحلة 3: العملاء) أو [SupplierReports] (المرحلة 4: المشتريات والموردون) أو [InventoryReports] (المرحلة 5: المخازن)
 * أو [CashExpenseReports] (المرحلة 6: الصندوق والمصروفات) أو [TaxReturnReports] (المرحلة 7: الإقرار الضريبي) أو جدول مؤقت حتى تُبنى في مرحلتها.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val reportsViewModel: ReportsViewModel = koinViewModel()
    val context = LocalContext.current
    // التكلفة والربح والتصدير من صلاحيات العمليات؛ من ينقصه التصدير يطلب موافقة مدير (الفرض الفعلي في الـViewModels)
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    val costViewDeniedText = stringResource(R.string.cost_view_denied)
    val ingredients by reportsViewModel.ingredients.collectAsStateWithLifecycle()
    val customers by reportsViewModel.customers.collectAsStateWithLifecycle()
    val suppliers by reportsViewModel.suppliers.collectAsStateWithLifecycle()
    val allExpenses by reportsViewModel.expenses.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val users by reportsViewModel.users.collectAsStateWithLifecycle()
    var cashier by remember { mutableStateOf<ReportParamValue?>(null) }
    val allCashiersLabel = stringResource(R.string.ops_all_cashiers)
    val cashierLabel = stringResource(R.string.ops_cashier)
    val cashiers =
        listOf(ReportParamValue("", allCashiersLabel)) + users.map { ReportParamValue(it.id.toString(), it.displayName) }
    val cashierId = cashier?.key?.toLongOrNull()
    val printerSettings = remember { PrinterConfigManager.getSettings(context) }

    // الفترة: الافتراضية التي حفظها المستخدم إن وُجدت، وإلا اليوم
    val savedPeriod = remember { ReportsPrefs.loadPeriod(context) }
    val (defaultStartMillis, defaultEndMillis) = remember { reportTodayBounds() }
    var selectedPreset by rememberSaveable {
        mutableStateOf(
            ReportDateFilterPreset.values().firstOrNull { it.name == savedPeriod?.presetName }
                ?: ReportDateFilterPreset.TODAY,
        )
    }
    var customStartMillis by rememberSaveable { mutableLongStateOf(savedPeriod?.startMillis ?: defaultStartMillis) }
    var customEndMillis by rememberSaveable { mutableLongStateOf(savedPeriod?.endMillis ?: defaultEndMillis) }

    var showCustomRangeDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickPeriodsDialog by rememberSaveable { mutableStateOf(false) }
    // المرحلة 8: التقرير الذي تُعرض له نافذة التصدير (حفظ PDF / CSV والطباعة والمشاركة في ReportExportHost)
    var exportJob by remember { mutableStateOf<ReportExportJob?>(null) }
    var orderSearchQuery by rememberSaveable { mutableStateOf("") }

    // التقرير المفتوح (null = قائمة الاستعلامات) ومعاملاته، والتقرير الذي ينتظر اختيار معاملاته
    var openDef by remember { mutableStateOf<ReportDef?>(null) }
    var openParams by remember { mutableStateOf<Map<ReportParam, ReportParamValue>>(emptyMap()) }
    var pendingParamDef by remember { mutableStateOf<ReportDef?>(null) }

    // حالة المفاتيح داخل الصفوف وخيار نقدًا / بطاقة: تُحمَّل من التفضيلات وتُحفظ عند كل تغيير
    val optionStates =
        remember {
            mutableStateMapOf<String, Boolean>().apply {
                ReportCatalog.all.forEach { def ->
                    def.options.forEach { option ->
                        val stateKey = reportOptionStateKey(def, option)
                        put(stateKey, ReportsPrefs.getOption(context, stateKey, option.defaultOn))
                    }
                }
            }
        }
    var cashMethod by rememberSaveable { mutableStateOf(reportCashMethodOf(ReportsPrefs.getCashMethodName(context))) }

    // حساب بداية ونهاية الفترة بناءً على الفلتر المختار
    val (filterStartMillis, filterEndMillis) =
        remember(selectedPreset, customStartMillis, customEndMillis) {
            reportFilterRange(selectedPreset, customStartMillis, customEndMillis)
        }

    // المرحلة 7-أ: أرقام الفترة تُجمَّع في SQL (فهارس التاريخ) وتُحمَّل قوائم الفترة فقط، لا الجداول كاملة.
    val report by remember(filterStartMillis, filterEndMillis) {
        reportsViewModel.observeReport(filterStartMillis, filterEndMillis)
    }.collectAsStateWithLifecycle(initialValue = ReportData())
    val summary = report.summary

    val filteredOrders = report.orders.filter { cashierId == null || it.userId == cashierId }
    val filteredExpenses = report.expenses
    val filteredPurchases = report.purchases
    val filteredReturns = report.returns.filter { cashierId == null || it.userId == cashierId }
    val filteredPurchaseReturns = report.purchaseReturns

    // المخزون والموردون جداول صغيرة (لا تنمو بعدد الفواتير) فتبقى أرصدتها من تدفقاتها المباشرة
    val inventoryValuation = InventoryReports.stockValuation(ingredients)
    val totalSupplierDebt = suppliers.sumOf { it.balance }

    val noTaxLabel = stringResource(R.string.tax_report_zero_rate)
    val taxWordLabel = stringResource(R.string.tax_report_tax_word)
    val legacyTaxLabel = stringResource(R.string.tax_report_legacy_row)
    val deliveryRowLabel = stringResource(R.string.tax_report_delivery_row)
    val remainingColumnLabel = stringResource(R.string.report_remaining_column)
    val promotionDiscountLabel = stringResource(R.string.report_promotion_discounts)
    val customerDiscountLabel = stringResource(R.string.report_customer_discounts)
    val reportFormats =
        remember(noTaxLabel, taxWordLabel, legacyTaxLabel, deliveryRowLabel) {
            ReportFormats(
                taxLabels =
                    TaxReturnLabels(
                        noTax = noTaxLabel,
                        tax = taxWordLabel,
                        legacy = legacyTaxLabel,
                        delivery = deliveryRowLabel,
                    ),
                discountSourceLabels = promotionDiscountLabel to customerDiscountLabel,
                remainingLabel = remainingColumnLabel,
                ops = OpsReportLabels.from(context),
            )
        }
    val dateTimeFormatter = remember { AppDateFormatter(DATE_TIME_PATTERN, Locale.forLanguageTag("ar")) }
    val dateFormatter = remember { AppDateFormatter("yyyy/MM/dd", Locale.forLanguageTag("ar")) }

    val startFormatted =
        remember(filterStartMillis) {
            if (filterStartMillis == 0L) "البداية" else dateTimeFormatter.format(Date(filterStartMillis))
        }
    val endFormatted =
        remember(filterEndMillis) {
            if (filterEndMillis == Long.MAX_VALUE) "الآن" else dateTimeFormatter.format(Date(filterEndMillis))
        }
    val startDateLabel =
        remember(filterStartMillis) {
            if (filterStartMillis == 0L) "البداية" else dateFormatter.format(Date(filterStartMillis))
        }
    val endDateLabel =
        remember(filterEndMillis) {
            if (filterEndMillis == Long.MAX_VALUE) "الآن" else dateFormatter.format(Date(filterEndMillis))
        }
    val periodText = stringResource(R.string.reports_screen_1, startFormatted.toString(), endFormatted.toString())

    // منتقي التاريخ: «من» يبدأ من بداية اليوم و«إلى» ينتهي بنهايته (والوقت المخصص يبقى من «فترات سريعة»)
    fun pickDate(isStart: Boolean) {
        val current = if (isStart) filterStartMillis else filterEndMillis
        val initial = if (current == 0L || current == Long.MAX_VALUE) System.currentTimeMillis() else current
        val cal = Calendar.getInstance().apply { timeInMillis = initial }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val (newStart, newEnd) =
                    reportRangeAfterPicking(
                        isStart = isStart,
                        pickedDayMillis = reportMillisOfDate(year, month, day),
                        currentStart = filterStartMillis,
                        currentEnd = filterEndMillis,
                    )
                customStartMillis = newStart
                customEndMillis = newEnd
                selectedPreset = ReportDateFilterPreset.CUSTOM
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    // زر الحفظ بجانب التاريخ: يحفظ الفترة الحالية كفترة افتراضية (افتراض القسم 5 من الخطة)
    fun savePeriodAsDefault() {
        ReportsPrefs.savePeriod(
            context,
            SavedReportPeriod(
                presetName = selectedPreset.name,
                startMillis = customStartMillis,
                endMillis = customEndMillis,
            ),
        )
        Toast.makeText(context, "تم حفظ الفترة كفترة افتراضية", Toast.LENGTH_SHORT).show()
    }

    fun openReport(def: ReportDef) {
        if (def.id in ReportCatalog.costRestrictedIds && !overrideGate.viewModel.can(ActionPermission.COST_VIEW)) {
            Toast.makeText(context, costViewDeniedText, Toast.LENGTH_SHORT).show()
            return
        }
        if (def.params.isEmpty()) {
            openParams = emptyMap()
            openDef = def
        } else {
            pendingParamDef = def
        }
    }

    // ------------------------------------------------------------ المرحلة 8: التصدير
    fun exportMeta(): ReportExportMeta =
        ReportExportMeta(
            storeName = printerSettings.storeName.ifBlank { "مطعم وكافيه Mo'men POS" },
            branchName = printerSettings.branchName.ifBlank { "الفرع الرئيسي" },
            taxNumber = printerSettings.taxNumber,
            periodText = periodText,
            generatedAt = dateTimeFormatter.format(Date()),
            paramLines = ReportExporter.paramLines(openParams + cashierParam(openDef, cashier), cashierLabel),
        )

    fun openExport(table: ReportTable) {
        overrideGate.run(setOf(ActionPermission.REPORTS_EXPORT)) {
            val warehousePrinting = viewModel.features.isOn(FeatureId.WAREHOUSE_PRINTING, appSettings)
            exportJob = ReportExportJob(table, exportMeta(), WarehouseReports.docTypeFor(openDef?.id, warehousePrinting))
        }
    }

    // جداول الصفوف القديمة المنقولة (عرضها التفاعلي يبقى، والتصدير من القوائم نفسها)
    fun legacyExportTable(view: LegacyReportView): ReportTable =
        when (view) {
            LegacyReportView.PROFIT_SUMMARY -> ProfitSummaryReport.build(summary, appSettings.currencySymbol)
            LegacyReportView.SALES_INVOICES -> LegacyListReports.salesInvoices(filteredOrders, reportFormats)
            LegacyReportView.PURCHASE_INVOICES -> LegacyListReports.purchaseInvoices(filteredPurchases, reportFormats)
            LegacyReportView.SALES_RETURNS -> LegacyListReports.salesReturns(filteredReturns, reportFormats)
            LegacyReportView.PURCHASE_RETURNS -> LegacyListReports.purchaseReturns(filteredPurchaseReturns, reportFormats)
        }

    // زر الرجوع في النظام يعود من التقرير المفتوح إلى قائمة الاستعلامات
    BackHandler(enabled = openDef != null) { openDef = null }

    val activeDef = openDef
    if (activeDef == null) {
        Scaffold(
            topBar = {
                ReportsTopBar(
                    onBack = onBack,
                    onProfitSummaryClick = { openReport(ReportCatalog.profitSummary) },
                )
            },
        ) { innerPadding ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
            ) {
                ReportsQueriesList(
                    period =
                        ReportsPeriodControls(
                            startLabel = startDateLabel,
                            endLabel = endDateLabel,
                            onPickStart = { pickDate(isStart = true) },
                            onPickEnd = { pickDate(isStart = false) },
                            onQuickPeriods = { showQuickPeriodsDialog = true },
                            onSavePeriod = { savePeriodAsDefault() },
                        ),
                    rowOptions =
                        ReportRowOptions(
                            states = optionStates,
                            onChange = { def, option, value ->
                                val stateKey = reportOptionStateKey(def, option)
                                optionStates[stateKey] = value
                                ReportsPrefs.setOption(context, stateKey, value)
                            },
                            cashMethod = cashMethod,
                            onCashMethodChange = { method ->
                                cashMethod = method
                                ReportsPrefs.setCashMethodName(context, method.name)
                            },
                        ),
                    onOpenReport = { def -> openReport(def) },
                    cashierFilter =
                        CashierFilter(
                            options = cashiers,
                            selected = cashier,
                            onChange = { chosen -> cashier = chosen.takeIf { it.key.isNotEmpty() } },
                        ),
                )
            }
        }
    } else {
        val request =
            ReportRequest(
                def = activeDef,
                fromMillis = filterStartMillis,
                toMillis = filterEndMillis,
                params = openParams + cashierParam(activeDef, cashier),
                options =
                    activeDef.options.associate { option ->
                        option.key to (optionStates[reportOptionStateKey(activeDef, option)] ?: option.defaultOn)
                    },
                cashMethod = if (activeDef.hasCashMethodChoice) cashMethod else null,
            )
        val legacyView = activeDef.legacyView
        if (legacyView == null) {
            // المراحل 2 إلى 7: الصفوف المبنيّة تُحمَّل بياناتها من ReportDao وتُعاد عند تغيّر الفترة أو المعاملات (العميل...)
            // أو أرقام التقرير؛ وما لم يُبنَ بعد يعرض الجدول المؤقت لمرحلته.
            val reportRepository = reportsViewModel.reportRepository
            val reportTable by produceState<ReportTable>(
                ReportTables.loading(activeDef),
                request,
                summary,
            ) {
                value =
                    try {
                        ReportBuilders.build(request, reportRepository, reportFormats)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: android.database.sqlite.SQLiteException) {
                        ReportTables.failed(activeDef, e.message)
                    } catch (e: IllegalArgumentException) {
                        ReportTables.failed(activeDef, e.message)
                    } catch (e: IllegalStateException) {
                        ReportTables.failed(activeDef, e.message)
                    }
            }
            ReportViewerScreen(
                request = request,
                table = reportTable,
                storeName = printerSettings.storeName,
                branchName = printerSettings.branchName,
                periodText = periodText,
                onBack = { openDef = null },
                onExport = { openExport(reportTable) },
            )
        } else {
            ReportViewerScaffold(
                title = activeDef.titleAr,
                periodText = periodText,
                onBack = { openDef = null },
                actions = {
                    ReportExportActionButton(onClick = { openExport(legacyExportTable(legacyView)) })
                },
            ) { innerPadding ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                ) {
                    LegacyReportBody(
                        view = legacyView,
                        summary = summary,
                        orders = filteredOrders,
                        expenses = filteredExpenses,
                        purchases = filteredPurchases,
                        returns = filteredReturns,
                        purchaseReturns = filteredPurchaseReturns,
                        customers = customers,
                        inventoryValuation = inventoryValuation,
                        totalSupplierDebt = totalSupplierDebt,
                        currencySymbol = appSettings.currencySymbol,
                        orderSearchQuery = orderSearchQuery,
                        onOrderSearchQueryChange = { orderSearchQuery = it },
                        onOpenPrint = { openExport(legacyExportTable(LegacyReportView.PROFIT_SUMMARY)) },
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    // نافذة الفترات السريعة (اليوم، أمس، ...، تخصيص تاريخ ووقت)
    if (showQuickPeriodsDialog) {
        ReportQuickPeriodsDialog(
            selected = selectedPreset,
            onSelect = { preset ->
                showQuickPeriodsDialog = false
                selectedPreset = preset
                if (preset == ReportDateFilterPreset.CUSTOM) {
                    showCustomRangeDialog = true
                }
            },
            onDismiss = { showQuickPeriodsDialog = false },
        )
    }

    // نافذة اختيار تاريخ ووقت مخصص (Custom Date & Time Range Picker Dialog)
    if (showCustomRangeDialog) {
        CustomDateTimeRangeDialog(
            initialStartMillis = filterStartMillis.takeIf { it != 0L } ?: customStartMillis,
            initialEndMillis = filterEndMillis.takeIf { it != Long.MAX_VALUE } ?: customEndMillis,
            onDismiss = { showCustomRangeDialog = false },
            onApply = { newStart, newEnd ->
                customStartMillis = newStart
                customEndMillis = newEnd
                selectedPreset = ReportDateFilterPreset.CUSTOM
                showCustomRangeDialog = false
                Toast.makeText(context, context.getString(R.string.reports_screen_3), Toast.LENGTH_SHORT).show()
            },
        )
    }

    // اختيار معاملات التقرير (عميل / مورد / ...) قبل فتحه
    pendingParamDef?.let { def ->
        ReportParamPickerDialog(
            def = def,
            optionsFor = { param -> reportParamOptions(param, customers, suppliers, ingredients, allExpenses) },
            onDismiss = { pendingParamDef = null },
            onConfirm = { chosen ->
                openParams = chosen
                openDef = def
                pendingParamDef = null
            },
        )
    }

    // نافذة التصدير (المرحلة 8): طباعة حرارية، PDF، CSV، مشاركة نص
    ReportExportHost(exportJob = exportJob, onDismiss = { exportJob = null })
}

// هامش الربح بمنزلة عشرية واحدة. يبقى في هذا الملف لأن حارس NoRawMilliFormatTest يعرف القيمة المزدوجة بالاسم ReportsScreen.kt
internal fun formatGrossMargin(grossMargin: Double): String = String.format(Locale.US, "%.1f", grossMargin)
