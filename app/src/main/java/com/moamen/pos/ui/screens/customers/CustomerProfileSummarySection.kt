package com.moamen.pos.ui.screens.customers

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.Order
import com.moamen.pos.ui.icons.Payments
import com.moamen.pos.ui.screens.*
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.Money

/** بطاقة الرصيد الآجل + مؤشرات العميل. */
fun LazyListScope.customerProfileSummaryItems(
    liveCustomer: Customer,
    customerPayments: List<CustomerPayment>,
    customerOrders: List<Order>,
    totalSpent: Long,
    currencySymbol: String,
    uiState: CustomerProfileState,
) {
    if (liveCustomer.creditBalance != 0L || customerPayments.isNotEmpty()) {
        item(key = "customer_balance") {
            val balance = liveCustomer.creditBalance
            ProfileBalanceCard(
                title = "الرصيد الآجل",
                amountText = "${Money.format(if (balance >= 0L) balance else -balance)} $currencySymbol",
                caption =
                    when {
                        balance > 0L -> "مستحق علينا تحصيله من العميل"
                        balance < 0L -> "رصيد لصالح العميل"
                        else -> "لا يوجد رصيد آجل"
                    },
                tone = if (balance > 0L) PosDanger else PosSuccess,
                actionLabel = if (balance > 0L) "سداد" else null,
                onAction =
                    if (balance > 0L) {
                        { uiState.showDebtPaymentDialog = true }
                    } else {
                        null
                    },
            )
        }
    }

    item(key = "customer_stats") {
        ProfileStatsRow(
            listOf(
                Triple("عدد الفواتير", "${customerOrders.size}", PosPrimary),
                Triple("إجمالي المشتريات", "${Money.format(totalSpent)} $currencySymbol", PosSuccess),
                Triple("نقاط الولاء", "⭐ ${liveCustomer.points}", PosPrimary),
            ),
        )
    }
}

/** كل سندات السداد تحت بعضها (الأحدث أولاً). */
fun LazyListScope.customerProfilePaymentItems(
    customerPayments: List<CustomerPayment>,
    currencySymbol: String,
) {
    if (customerPayments.isEmpty()) return

    item(key = "customer_payments_header") {
        ProfileSectionHeader("سندات السداد", customerPayments.size)
    }
    items(customerPayments, key = { "customer_payment_${it.id}" }) { p ->
        ProfileRecordRow(
            icon = Icons.Default.Payments,
            tone = PosSuccess,
            title = "سند سداد #${p.id}",
            subtitle = formatProfileDate(p.createdAt),
            detail = listOf(p.method, p.note).filter { it.isNotBlank() }.joinToString(" • "),
            amount = "${Money.format(p.amount)} $currencySymbol",
            amountColor = PosSuccess,
            caption = "دفعة مستلمة",
        )
    }
}
