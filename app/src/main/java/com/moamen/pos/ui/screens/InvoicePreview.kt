@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.screens.reports.ReportPrinting
import com.moamen.pos.ui.screens.reports.WarehouseDocText
import com.moamen.pos.ui.screens.reports.WarehouseDocuments
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppSettingsManager

/**
 * معاينة الفاتورة بنفس نافذة الإيصال المستخدمة في الطلبات والمشتريات (ReceiptDialog).
 * تُستعمل في كل الشاشات التي تعرض فاتورة مبيعات أو مشتريات أو إشعار مرتجع، حتى يفتح
 * الضغط على أي فاتورة نفس المعاينة بدل تكرار الكود في كل شاشة.
 */
@Stable
class InvoicePreviewState {
    var receiptText by mutableStateOf<String?>(null)
    var kitchenText by mutableStateOf<String?>(null)

    /** فاتورة المبيعات المعروضة (لتفعيل طباعة الفاتورة وبون المطبخ وصورة الفاتورة)؛ null للمشتريات والمرتجعات. */
    var order by mutableStateOf<Order?>(null)

    /** معرّف إشعار المرتجع المعروض (لزر طباعته كصورة)؛ null لغير إشعارات المرتجع. */
    var returnId by mutableStateOf<Long?>(null)

    /** فاتورة الشراء المعروضة وبنودها (لزر طباعتها كمستند مخزن، المرحلة 8)؛ null لغير فواتير الشراء. */
    var purchase by mutableStateOf<PurchaseInvoice?>(null)
    var purchaseItems by mutableStateOf<List<PurchaseItem>>(emptyList())

    fun dismiss() {
        receiptText = null
        kitchenText = null
        order = null
        returnId = null
        purchase = null
        purchaseItems = emptyList()
    }
}

@Composable
fun rememberInvoicePreviewState(): InvoicePreviewState = remember { InvoicePreviewState() }

/** معاينة فاتورة مبيعات: فاتورة العميل + بون المطبخ (مثل شاشة سجل الفواتير تماماً). */
fun InvoicePreviewState.showOrder(
    viewModel: ReturnsViewModel,
    target: Order,
) {
    viewModel.reprintOrderWithKitchen(target) { receipt, kitchen ->
        order = target
        kitchenText = kitchen
        receiptText = receipt
    }
}

/** معاينة فاتورة مشتريات / توريد (مثل سجل المشتريات تماماً). */
fun InvoicePreviewState.showPurchase(
    viewModel: SuppliersViewModel,
    target: PurchaseInvoice,
) {
    viewModel.reprintPurchaseInvoice(target) { receipt ->
        viewModel.loadPurchaseItemsSync(target.id, { items ->
            order = null
            kitchenText = null
            purchase = target
            purchaseItems = items
            receiptText = receipt
        }, {
            order = null
            kitchenText = null
            receiptText = receipt
        })
    }
}

/** معاينة إشعار مرتجع مبيعات. */
fun InvoicePreviewState.showReturn(
    viewModel: ReturnsViewModel,
    target: ReturnTransaction,
) {
    viewModel.reprintReturnReceipt(target) { receipt ->
        order = null
        kitchenText = null
        returnId = target.id
        receiptText = receipt
    }
}

/** يرسم نافذة المعاينة عندما يكون هناك فاتورة مفتوحة. ضعه مرة واحدة في الشاشة. */
@Composable
fun InvoicePreviewHost(
    state: InvoicePreviewState,
    viewModel: PosViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val receipt = state.receiptText ?: return
    val previewOrder = state.order
    val previewPurchase = state.purchase
    val previewReturnId = state.returnId
    val purchaseDocument = previewPurchase?.takeIf { AppSettingsManager.isWarehousePrintingEnabled(context) }
    ReceiptDialog(
        receiptText = receipt,
        kitchenText = state.kitchenText,
        onPrintReceipt =
            previewOrder?.let { o ->
                { viewModel.printOrderDirectly(o) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
            } ?: purchaseDocument?.let { invoice ->
                {
                    // فاتورة شراء: مستند مخزن بالقالب المناسب لمحطته (المرحلة 8)
                    val table =
                        WarehouseDocuments.purchaseInvoice(
                            invoice,
                            state.purchaseItems,
                            WarehouseDocText.of(context),
                            AppSettingsManager.getSettings(context).currencySymbol,
                        )
                    ReportPrinting.launch(context, scope, ReportPrinting.warehouseJob(context, table))
                }
            } ?: previewReturnId?.let { id ->
                // إشعار مرتجع: بيتطبع كصورة زي فاتورة العميل
                { viewModel.printReturnVoucher(id) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
            },
        onPrintKitchen =
            previewOrder?.let { o ->
                { viewModel.printKitchenTicket(o) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
            },
        receiptImage =
            previewOrder?.let { o ->
                suspend { viewModel.renderReceiptBitmap(o) }
            },
        kitchenImage =
            previewOrder?.let { o ->
                suspend { viewModel.renderKitchenBitmap(o) }
            },
        whatsappPhone = previewOrder?.customerPhone,
        onDismiss = { state.dismiss() },
    )
}

// ---------------------------------------------------------------------------------------------
// فلاتر الحالة المشتركة بين صفحة الإلغاء وصفحة الإرجاع (نفس التصميم ونفس آلية العمل)
// ---------------------------------------------------------------------------------------------

const val INVOICE_FILTER_ACTIVE = "ACTIVE"
const val INVOICE_FILTER_ALL = "ALL"
const val INVOICE_FILTER_CANCELLED = "CANCELLED"
const val INVOICE_FILTER_RETURNED = "RETURNED"

/**
 * صف شرائح الفلتر: [الشريحة الأولى = المتاحة للإجراء] ، [الكل] ، [الشريحة الثالثة = المنفَّذ عليها الإجراء].
 * @param activeKey/doneKey مفتاحا الشريحتين الأولى والثالثة (الكل دائماً [INVOICE_FILTER_ALL]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceStatusFilterChips(
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    activeLabel: String,
    doneLabel: String,
    accent: Color,
    doneKey: String,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selectedFilter == INVOICE_FILTER_ACTIVE,
            onClick = { onFilterSelected(INVOICE_FILTER_ACTIVE) },
            label = { Text(activeLabel, maxLines = 1, softWrap = false) },
            colors =
                FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent,
                    selectedLabelColor = Color.White,
                ),
        )
        FilterChip(
            selected = selectedFilter == INVOICE_FILTER_ALL,
            onClick = { onFilterSelected(INVOICE_FILTER_ALL) },
            label = { Text(stringResource(R.string.common_all), maxLines = 1, softWrap = false) },
        )
        FilterChip(
            selected = selectedFilter == doneKey,
            onClick = { onFilterSelected(doneKey) },
            label = { Text(doneLabel, maxLines = 1, softWrap = false) },
        )
    }
}
