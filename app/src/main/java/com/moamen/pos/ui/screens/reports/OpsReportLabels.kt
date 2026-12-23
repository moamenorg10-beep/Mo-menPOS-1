package com.moamen.pos.ui.screens.reports

import android.content.Context
import com.moamen.pos.R

/** نصوص تقارير المرحلة 6. القيم الافتراضية للاختبارات فقط؛ التطبيق يمرر [from]. */
data class OpsReportLabels(
    val cashier: String = "cashier",
    val invoices: String = "invoices",
    val total: String = "total",
    val credit: String = "credit",
    val discount: String = "discount",
    val paymentType: String = "payment_type",
    val amount: String = "amount",
    val cash: String = "cash",
    val card: String = "card",
    val wallet: String = "wallet",
    val product: String = "product",
    val category: String = "category",
    val quantity: String = "quantity",
    val net: String = "net",
    val promotion: String = "promotion",
    val time: String = "time",
    val action: String = "action",
    val details: String = "details",
    val override: String = "override",
    val overrideDenied: String = "override_denied",
    val priceChange: String = "price_change",
    val taxExempt: String = "tax_exempt",
    val salePriceEdit: String = "sale_price_edit",
    val shift: String = "shift",
    val closedAt: String = "closed_at",
    val opening: String = "opening",
    val expected: String = "expected",
    val actual: String = "actual",
    val difference: String = "difference",
    val unknown: String = "unknown",
    val itemsNote: String = "items_note",
    val paymentsNote: String = "payments_note",
) {
    companion object {
        fun from(context: Context): OpsReportLabels {
            fun s(id: Int) = context.getString(id)
            return OpsReportLabels(
                cashier = s(R.string.ops_cashier),
                invoices = s(R.string.ops_invoices),
                total = s(R.string.ops_total),
                credit = s(R.string.ops_credit),
                discount = s(R.string.ops_discount),
                paymentType = s(R.string.ops_payment_type),
                amount = s(R.string.ops_amount),
                cash = s(R.string.ops_cash),
                card = s(R.string.ops_card),
                wallet = s(R.string.ops_wallet),
                product = s(R.string.ops_product),
                category = s(R.string.ops_category),
                quantity = s(R.string.ops_quantity),
                net = s(R.string.ops_net),
                promotion = s(R.string.ops_promotion),
                time = s(R.string.ops_time),
                action = s(R.string.ops_action),
                details = s(R.string.ops_details),
                override = s(R.string.ops_override),
                overrideDenied = s(R.string.ops_override_denied),
                priceChange = s(R.string.ops_price_change),
                taxExempt = s(R.string.ops_tax_exempt),
                salePriceEdit = s(R.string.ops_sale_price_edit),
                shift = s(R.string.ops_shift),
                closedAt = s(R.string.ops_closed_at),
                opening = s(R.string.ops_opening),
                expected = s(R.string.ops_expected),
                actual = s(R.string.ops_actual),
                difference = s(R.string.ops_difference),
                unknown = s(R.string.ops_unknown),
                itemsNote = s(R.string.ops_items_note),
                paymentsNote = s(R.string.ops_payments_note),
            )
        }
    }
}
