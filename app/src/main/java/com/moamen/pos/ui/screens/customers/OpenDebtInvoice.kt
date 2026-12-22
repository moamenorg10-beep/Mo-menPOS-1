package com.moamen.pos.ui.screens.customers

/** فاتورة آجلة مفتوحة كما تُعرض في نافذة السداد. */
data class OpenDebtInvoice(
    val orderId: Long,
    val orderNumber: String,
    val remaining: Long,
)
