package com.moamen.pos.data.repository

/** تفاصيل اختيارية لسداد دين العميل؛ [invoices] الفارغة تعني الأقدم أولاً. */
data class DebtPaymentDetails(
    val note: String = "",
    val userId: Long? = null,
    val invoices: Set<Long> = emptySet(),
)
