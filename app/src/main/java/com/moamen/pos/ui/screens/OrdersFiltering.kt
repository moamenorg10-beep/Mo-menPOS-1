package com.moamen.pos.ui.screens

import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.util.AppDateFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val YESTERDAY_OFFSET = -1
private const val LAST_SEVEN_DAYS_OFFSET = -6
private const val FIRST_DAY_OF_MONTH = 1

internal fun filterOrders(
    orders: List<Order>,
    context: OrdersFilterContext,
): List<Order> = orders.filter { order -> matchesOrderFilters(order, context) }

private fun matchesOrderFilters(
    order: Order,
    context: OrdersFilterContext,
): Boolean {
    val orderDate = context.dateFormatter.format(Date(order.createdAt))
    val orderTime = AppDateFormatter("HH:mm", Locale.US).format(Date(order.createdAt))
    return matchesOrderQuery(order, context) &&
        matchesOrderStatus(order, context) &&
        matchesOrderType(order, context) &&
        matchesOrderPreset(order, context, orderDate) &&
        (context.fromDate.isBlank() || orderDate >= context.fromDate) &&
        (context.toDate.isBlank() || orderDate <= context.toDate) &&
        (context.fromTime.isBlank() || orderTime >= context.fromTime) &&
        (context.toTime.isBlank() || orderTime <= context.toTime)
}

private fun matchesOrderQuery(
    order: Order,
    context: OrdersFilterContext,
): Boolean =
    context.searchQuery.isBlank() ||
        DocumentNumbers.matches(order.orderNumber, context.searchQuery) ||
        order.customerName.contains(context.searchQuery, ignoreCase = true) ||
        order.customerPhone.contains(context.searchQuery, ignoreCase = true)

private fun matchesOrderStatus(
    order: Order,
    context: OrdersFilterContext,
): Boolean =
    when (context.statusFilter) {
        context.labels.completed -> order.status == OrderStatus.COMPLETED
        context.labels.cancelled -> order.status == OrderStatus.CANCELLED
        context.labels.refunded -> order.status == OrderStatus.REFUNDED || order.status == OrderStatus.PARTIALLY_REFUNDED
        else -> true
    }

private fun matchesOrderType(
    order: Order,
    context: OrdersFilterContext,
): Boolean =
    when (context.typeFilter) {
        context.labels.dineIn -> order.orderType == OrderType.DINE_IN
        context.labels.takeaway -> order.orderType == OrderType.TAKEAWAY
        context.labels.delivery -> order.orderType == OrderType.DELIVERY
        else -> true
    }

private fun matchesOrderPreset(
    order: Order,
    context: OrdersFilterContext,
    orderDate: String,
): Boolean {
    if (context.datePreset != context.currentShiftPreset) return true
    val currentShift = context.activeShift
    val presetMatches =
        if (currentShift != null) {
            order.shiftId == currentShift.id || order.createdAt >= currentShift.startTime
        } else {
            val latestShift = context.allShifts.maxByOrNull { it.id }
            if (latestShift == null) {
                orderDate == context.today
            } else {
                val latestShiftEndTime = latestShift.endTime
                order.shiftId == latestShift.id ||
                    (
                        latestShiftEndTime != null &&
                            order.createdAt >= latestShift.startTime &&
                            order.createdAt <= latestShiftEndTime
                    ) ||
                    (latestShiftEndTime == null && order.createdAt >= latestShift.startTime)
            }
        }
    return presetMatches
}

internal fun applyOrdersDatePreset(
    actions: OrdersDatePresetActions,
) {
    val preset = actions.preset
    val currentShiftPreset = actions.currentShiftPreset
    val todayStr = actions.today
    val dateFormatter = actions.dateFormatter
    val onPreset = actions.onPreset
    val onFromDate = actions.onFromDate
    val onToDate = actions.onToDate
    val labels = actions.labels
    onPreset(preset)
    val calendar = Calendar.getInstance()
    when (preset) {
        currentShiftPreset -> {
            onFromDate("")
            onToDate("")
        }

        labels.today -> {
            onFromDate(todayStr)
            onToDate(todayStr)
        }

        labels.yesterday -> {
            calendar.add(Calendar.DAY_OF_YEAR, YESTERDAY_OFFSET)
            val yesterday = dateFormatter.format(calendar.time)
            onFromDate(yesterday)
            onToDate(yesterday)
        }

        labels.lastSevenDays -> {
            calendar.add(Calendar.DAY_OF_YEAR, LAST_SEVEN_DAYS_OFFSET)
            onFromDate(dateFormatter.format(calendar.time))
            onToDate(todayStr)
        }

        labels.thisMonth -> {
            calendar.set(Calendar.DAY_OF_MONTH, FIRST_DAY_OF_MONTH)
            onFromDate(dateFormatter.format(calendar.time))
            onToDate(todayStr)
        }

        labels.all -> {
            onFromDate("")
            onToDate("")
        }
    }
}
