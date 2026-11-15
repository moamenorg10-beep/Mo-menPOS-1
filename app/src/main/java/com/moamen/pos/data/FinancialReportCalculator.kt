package com.moamen.pos.data

import com.moamen.pos.data.dao.ReportDao
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.util.Money

/**
 * التنفيذ المرجعي (في الذاكرة) لحسابات التقارير. التطبيق نفسه يقرأ تجميعات SQL ([ReportDao])،
 * وهذا الكائن يبقى **مرجعاً للاختبار** (Phase7ReportsTest) يثبت أن SQL يطابقه للقرش.
 */
object FinancialReportCalculator {
    fun calculateTotalDiscounts(
        orders: List<Order>,
        orderItems: List<OrderItem>,
    ): Long {
        val orderIds = orders.mapTo(mutableSetOf()) { it.id }
        return orders.sumOf { it.discountAmount } +
            orderItems.filter { it.orderId in orderIds }.sumOf { it.discountAmount }
    }

    fun calculateRestockedCost(
        returnTransactions: List<ReturnTransaction>,
        orderItems: List<OrderItem>,
        returnItems: List<ReturnItem>,
    ): Long {
        val unitCostByOrderProduct =
            orderItems
                .groupBy { it.orderId to it.productId }
                .mapValues { (_, items) -> items.first().unitCostQirsh }
        val returnItemsByTransaction = returnItems.groupBy { it.returnTransactionId }

        return returnTransactions
            .asSequence()
            .filter { it.restockedToInventory }
            .sumOf { transaction ->
                returnItemsByTransaction[transaction.id].orEmpty().sumOf { item ->
                    val unitCostMilliQirsh = unitCostByOrderProduct[transaction.orderId to item.productId] ?: 0L
                    Money.costForQty(item.quantityReturned, unitCostMilliQirsh)
                }
            }
    }
}
