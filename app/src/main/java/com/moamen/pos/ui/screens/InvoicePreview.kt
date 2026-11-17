package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel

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

    fun dismiss() {
        receiptText = null
        kitchenText = null
        order = null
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
        order = null
        kitchenText = null
        receiptText = receipt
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
    val receipt = state.receiptText ?: return
    val previewOrder = state.order
    ReceiptDialog(
        receiptText = receipt,
        kitchenText = state.kitchenText,
        onPrintReceipt =
            previewOrder?.let { o ->
                { viewModel.printOrderDirectly(o) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
            },
        onPrintKitchen =
            previewOrder?.let { o ->
                { viewModel.printKitchenTicket(o) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
            },
        receiptImage =
            previewOrder?.let { o ->
                suspend { viewModel.renderReceiptBitmap(o) }
            },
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
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            label = { Text("الكل", maxLines = 1, softWrap = false) },
        )
        FilterChip(
            selected = selectedFilter == doneKey,
            onClick = { onFilterSelected(doneKey) },
            label = { Text(doneLabel, maxLines = 1, softWrap = false) },
        )
    }
}
