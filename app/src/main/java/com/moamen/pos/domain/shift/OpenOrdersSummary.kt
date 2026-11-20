package com.moamen.pos.domain.shift

import com.moamen.pos.data.model.TableNumbers

/**
 * ملخص الطلبات المفتوحة (الفواتير المعلّقة اللي لسه ما اتدفعتش) لتنبيه قفل الوردية.
 * [count] كل الطلبات المفتوحة، و[tables] أرقام الطاولات اللي عليها طلبات (مرتبة ومن غير تكرار).
 */
data class OpenOrdersSummary(
    val count: Int,
    val tables: List<String>,
) {
    val hasOpenOrders: Boolean get() = count > 0

    companion object {
        fun of(openTableNumbers: List<String?>): OpenOrdersSummary =
            OpenOrdersSummary(openTableNumbers.size, TableNumbers.occupied(openTableNumbers))
    }
}
