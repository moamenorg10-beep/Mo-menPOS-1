package com.moamen.pos.ui.screens.customers

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.Order
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.screens.*
import com.moamen.pos.ui.theme.PosPrimary

/** ترتيب أقسام صفحة العميل: التعريف ← الرصيد والمؤشرات ← بيانات الاتصال ← السدادات ← الفواتير. */
fun LazyListScope.customerProfileContent(
    liveCustomer: Customer,
    customerPayments: List<CustomerPayment>,
    customerOrders: List<Order>,
    totalSpent: Long,
    extraPhones: List<CustomerPhone>,
    extraAddresses: List<CustomerAddress>,
    currencySymbol: String,
    uiState: CustomerProfileState,
    onOrderClick: (Order) -> Unit = {},
    remaining: Map<Long, Long> = emptyMap(),
) {
    item(key = "customer_header") {
        ProfileHeaderCard(
            icon = Icons.Default.Person,
            accent = PosPrimary,
            title = liveCustomer.name,
            subtitle = stringResource(R.string.common_12, (liveCustomer.phone.ifBlank { stringResource(R.string.common_35) }).toString()),
        )
    }

    customerProfileSummaryItems(
        liveCustomer = liveCustomer,
        customerPayments = customerPayments,
        customerOrders = customerOrders,
        totalSpent = totalSpent,
        currencySymbol = currencySymbol,
        uiState = uiState,
    )

    item(key = "customer_contacts_header") { ProfileSectionHeader(stringResource(R.string.customers_customer_profile_15)) }
    item(key = "customer_contacts") {
        CustomerProfileContactsCard(
            liveCustomer = liveCustomer,
            extraPhones = extraPhones,
            extraAddresses = extraAddresses,
            uiState = uiState,
        )
    }
    if (liveCustomer.notes.isNotBlank()) {
        item(key = "customer_notes") {
            ProfileEmptyState(stringResource(R.string.customers_customer_profile_30, liveCustomer.notes.toString()))
        }
    }

    customerProfilePaymentItems(customerPayments = customerPayments, currencySymbol = currencySymbol)

    customerProfileOrderItems(
        customerOrders = customerOrders,
        currencySymbol = currencySymbol,
        onOrderClick = onOrderClick,
        remaining = remaining,
        uiState = uiState,
    )
}
