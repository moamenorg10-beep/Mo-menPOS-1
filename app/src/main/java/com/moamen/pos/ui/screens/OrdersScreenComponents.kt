package com.moamen.pos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Shift
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val YESTERDAY_OFFSET = -1
private const val LAST_SEVEN_DAYS_OFFSET = -6
private const val FIRST_DAY_OF_MONTH = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OrdersTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.orders_screen_3),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 18.sp,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("orders_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
    )
}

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

@Composable
internal fun OrdersFilterDropdownRows(
    values: OrdersDropdownValues,
    actions: OrdersDropdownActions,
) {
    val currentShiftPreset = values.currentShiftPreset
    val datePreset = values.datePreset
    val statusFilter = values.statusFilter
    val typeFilter = values.typeFilter
    val labels = values.labels
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterDropdownMenu(
            label = stringResource(R.string.orders_screen_11),
            selectedValue = datePreset,
            options =
                listOf(
                    currentShiftPreset,
                    labels.today,
                    labels.yesterday,
                    labels.lastSevenDays,
                    labels.thisMonth,
                    labels.all,
                    labels.custom,
                ),
            onOptionSelected = actions.onDatePreset,
            modifier = Modifier.weight(1f),
        )
        FilterDropdownMenu(
            label = stringResource(R.string.orders_screen_17),
            selectedValue = statusFilter,
            options = listOf(labels.all, labels.completed, labels.cancelled, labels.refunded),
            onOptionSelected = actions.onStatusFilter,
            modifier = Modifier.weight(1f),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterDropdownMenu(
            label = stringResource(R.string.orders_screen_5),
            selectedValue = typeFilter,
            options = listOf(labels.all, labels.dineIn, labels.takeaway, labels.delivery),
            onOptionSelected = actions.onTypeFilter,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun OrdersCustomDateRange(
    values: OrdersCustomRangeValues,
    actions: OrdersCustomRangeActions,
) {
    val visible = values.visible
    val fromDate = values.fromDate
    val toDate = values.toDate
    val labels = values.labels
    if (!visible) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = fromDate,
            onValueChange = actions.onFromDate,
            label = { Text(labels.from, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
            singleLine = true,
            maxLines = 1,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PosPrimary,
                    unfocusedBorderColor = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                    focusedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                ),
        )
        OutlinedTextField(
            value = toDate,
            onValueChange = actions.onToDate,
            label = { Text(labels.to, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
            singleLine = true,
            maxLines = 1,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PosPrimary,
                    unfocusedBorderColor = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                    focusedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                ),
        )
    }
}

@Composable
internal fun OrdersSummaryBar(
    filteredCount: Int,
    deliverySum: Long,
    salesSum: Long,
    currencySymbol: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.orders_screen_12, filteredCount),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        stringResource(
                            R.string.orders_screen_16,
                            Money.format(deliverySum).toString(),
                            currencySymbol,
                        ),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(
                    text = stringResource(R.string.orders_screen_1),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${Money.format(salesSum)} $currencySymbol",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = PosSuccess,
                )
            }
        }
    }
}
