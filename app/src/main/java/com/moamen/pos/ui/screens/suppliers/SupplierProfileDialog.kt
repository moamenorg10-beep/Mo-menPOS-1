package com.moamen.pos.ui.screens.suppliers

import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.Payments
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.screens.*
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel

/** سند دفع للمورد (سداد دفعة من الرصيد المستحق أو مبلغ مدفوع على فاتورة توريد). */
private data class SupplierVoucher(
    val key: String,
    val timestamp: Long,
    val title: String,
    val detail: String,
    val caption: String,
    val amount: Long,
)

private const val DEBT_PAYMENT_PREFIX = "سداد مستحقات للمورد"

private fun paymentTypeLabel(type: String): String =
    when (type) {
        PurchasePaymentType.CREDIT -> "آجل"
        PurchasePaymentType.BANK -> "تحويل بنكي"
        else -> "نقدي"
    }

/** صفحة ملف المورد الكاملة: بيانات + رصيد + كل سندات الدفع + فواتير التوريد. */
@Composable
fun SupplierProfileDialog(
    supplier: Supplier,
    viewModel: PosViewModel,
    currencySymbol: String,
    onPayDebt: (Supplier) -> Unit,
    onDismiss: () -> Unit,
) {
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val suppliersNow by suppliersViewModel.suppliers.collectAsStateWithLifecycle()
    val liveSupplier = suppliersNow.firstOrNull { it.id == supplier.id } ?: supplier

    val invoicesFlow = remember(supplier.id) { suppliersViewModel.purchaseInvoicesForSupplier(supplier.id) }
    val invoices by invoicesFlow.collectAsStateWithLifecycle(initialValue = emptyList<PurchaseInvoice>())
    val cashTransactions by suppliersViewModel.cashTransactions.collectAsStateWithLifecycle()

    // كل سندات الدفع: سداد الدفعات من الرصيد + المبالغ المدفوعة على الفواتير (الأحدث أولاً)
    val vouchers =
        remember(cashTransactions, invoices, liveSupplier.id, liveSupplier.name) {
            val debtPayments =
                cashTransactions
                    .filter { tx ->
                        tx.type == CashTxType.OUT && (
                            // refId وحده لا يكفي: توريد المخزون يستخدم نفس الفئة ويحمل رقم صنف المخزون
                            (
                                tx.category == CashCategory.SUPPLIER_PAYMENT && tx.refId == liveSupplier.id &&
                                    tx.reason.startsWith(DEBT_PAYMENT_PREFIX)
                            ) ||
                                (tx.category == CashCategory.MANUAL && tx.reason.startsWith("$DEBT_PAYMENT_PREFIX: ${liveSupplier.name}"))
                        )
                    }.map { tx ->
                        val notes = if (tx.reason.contains("(")) tx.reason.substringAfter("(").substringBeforeLast(")") else ""
                        SupplierVoucher(
                            key = "cash_${tx.id}",
                            timestamp = tx.timestamp,
                            title = "سند دفع #${tx.id}",
                            detail = notes.ifBlank { "سداد دفعة من الرصيد المستحق" },
                            caption = "سداد مستحقات",
                            amount = tx.amount,
                        )
                    }
            val invoicePayments =
                invoices
                    .filter { it.paidAmount > 0L }
                    .map { inv ->
                        SupplierVoucher(
                            key = "invoice_${inv.id}",
                            timestamp = inv.createdAt,
                            title = "دفعة على فاتورة ${invoiceNumberLtr(inv.invoiceNumber)}",
                            detail = "طريقة الدفع: ${paymentTypeLabel(inv.paymentType)}",
                            caption = "دفعة فاتورة",
                            amount = inv.paidAmount,
                        )
                    }
            (debtPayments + invoicePayments).sortedByDescending { it.timestamp }
        }

    val totalPurchased = remember(invoices) { invoices.sumOf { it.totalAmount } }
    val totalPaid = remember(vouchers) { vouchers.sumOf { it.amount } }
    val balance = liveSupplier.balance

    val invoicePreview = rememberInvoicePreviewState()

    ProfilePageScaffold(title = stringResource(R.string.suppliers_supplier_profile_13), onBack = onDismiss) {
        item(key = "supplier_header") {
            ProfileHeaderCard(
                icon = Icons.Default.LocalShipping,
                accent = Amber600,
                title = liveSupplier.name,
                subtitle =
                    stringResource(
                        R.string.suppliers_supplier_card_1,
                        liveSupplier.category.toString(),
                        (liveSupplier.phone.ifBlank { stringResource(R.string.common_35) }).toString(),
                    ),
            )
        }

        item(key = "supplier_balance") {
            ProfileBalanceCard(
                title = stringResource(R.string.suppliers_supplier_profile_4),
                amountText = "${Money.format(balance)} $currencySymbol",
                caption =
                    if (balance > 0L) {
                        stringResource(
                            R.string.suppliers_supplier_profile_11,
                        )
                    } else {
                        stringResource(R.string.suppliers_supplier_profile_10)
                    },
                tone = if (balance > 0L) PosDanger else PosSuccess,
                actionLabel = if (balance > 0L) stringResource(R.string.suppliers_supplier_profile_5) else null,
                onAction =
                    if (balance > 0L) {
                        { onPayDebt(liveSupplier) }
                    } else {
                        null
                    },
            )
        }

        item(key = "supplier_stats") {
            ProfileStatsRow(
                listOf(
                    Triple(
                        stringResource(R.string.suppliers_supplier_profile_1),
                        "${Money.format(totalPurchased)} $currencySymbol",
                        PosPrimary,
                    ),
                    Triple(stringResource(R.string.suppliers_supplier_profile_2), "${Money.format(totalPaid)} $currencySymbol", PosSuccess),
                    Triple(stringResource(R.string.customers_customer_profile_4), "${invoices.size}", PosPrimary),
                ),
            )
        }

        // ---- سندات الدفع: كلها تحت بعضها ----
        item(key = "supplier_vouchers_header") {
            ProfileSectionHeader(stringResource(R.string.suppliers_supplier_profile_6), vouchers.size)
        }
        if (vouchers.isEmpty()) {
            item(key = "supplier_vouchers_empty") {
                ProfileEmptyState(stringResource(R.string.suppliers_supplier_profile_8))
            }
        } else {
            items(vouchers, key = { "voucher_${it.key}" }) { voucher ->
                ProfileRecordRow(
                    icon = Icons.Default.Payments,
                    tone = PosSuccess,
                    title = voucher.title,
                    subtitle = formatProfileDate(voucher.timestamp),
                    detail = voucher.detail,
                    amount = "${Money.format(voucher.amount)} $currencySymbol",
                    amountColor = PosSuccess,
                    caption = voucher.caption,
                )
            }
        }

        // ---- فواتير التوريد ----
        item(key = "supplier_invoices_header") {
            ProfileSectionHeader(stringResource(R.string.suppliers_supplier_profile_7), invoices.size)
        }
        if (invoices.isEmpty()) {
            item(key = "supplier_invoices_empty") {
                ProfileEmptyState(stringResource(R.string.suppliers_supplier_profile_9))
            }
        } else {
            items(invoices, key = { LazyKeys.purchase(it.id) }) { inv ->
                val remaining = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0L)
                ProfileRecordRow(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    tone = PosPrimary,
                    title = stringResource(R.string.common_1, invoiceNumberLtr(inv.invoiceNumber).toString()),
                    subtitle = formatProfileDate(inv.createdAt),
                    detail =
                        stringResource(
                            R.string.suppliers_supplier_profile_3,
                            paymentTypeLabel(
                                inv.paymentType,
                            ).toString(),
                            (
                                when (inv.paymentStatus) {
                                    PurchasePaymentStatus.PAID -> stringResource(R.string.suppliers_supplier_profile_16)
                                    PurchasePaymentStatus.PARTIAL -> stringResource(R.string.suppliers_supplier_profile_15)
                                    else -> stringResource(R.string.suppliers_supplier_profile_14)
                                }
                            ).toString(),
                        ),
                    amount = "${Money.format(inv.totalAmount)} $currencySymbol",
                    amountColor = PosPrimary,
                    caption =
                        if (remaining > 0L) {
                            stringResource(
                                R.string.suppliers_supplier_profile_12,
                                Money.format(remaining).toString(),
                            )
                        } else {
                            null
                        },
                    captionColor = PosDanger,
                    onClick = { invoicePreview.showPurchase(suppliersViewModel, inv) },
                )
            }
        }
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
