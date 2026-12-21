package com.moamen.pos.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.data.model.Shift
import com.moamen.pos.util.AppDateFormatter

internal data class OrdersFilterLabels(
    val all: String,
    val completed: String,
    val cancelled: String,
    val refunded: String,
    val dineIn: String,
    val takeaway: String,
    val delivery: String,
    val today: String,
    val yesterday: String,
    val lastSevenDays: String,
    val thisMonth: String,
    val custom: String,
    val from: String,
    val to: String,
)

internal data class OrdersFilterContext(
    val searchQuery: String,
    val statusFilter: String,
    val typeFilter: String,
    val datePreset: String,
    val currentShiftPreset: String,
    val activeShift: Shift?,
    val allShifts: List<Shift>,
    val fromDate: String,
    val toDate: String,
    val fromTime: String,
    val toTime: String,
    val today: String,
    val dateFormatter: AppDateFormatter,
    val labels: OrdersFilterLabels,
)

internal data class OrdersDatePresetActions(
    val preset: String,
    val currentShiftPreset: String,
    val today: String,
    val dateFormatter: AppDateFormatter,
    val onPreset: (String) -> Unit,
    val onFromDate: (String) -> Unit,
    val onToDate: (String) -> Unit,
    val labels: OrdersFilterLabels,
)

internal data class OrdersDropdownValues(
    val currentShiftPreset: String,
    val datePreset: String,
    val statusFilter: String,
    val typeFilter: String,
    val labels: OrdersFilterLabels,
)

internal data class OrdersDropdownActions(
    val onDatePreset: (String) -> Unit,
    val onStatusFilter: (String) -> Unit,
    val onTypeFilter: (String) -> Unit,
)

internal data class OrdersCustomRangeValues(
    val visible: Boolean,
    val fromDate: String,
    val toDate: String,
    val labels: OrdersFilterLabels,
)

internal data class OrdersCustomRangeActions(
    val onFromDate: (String) -> Unit,
    val onToDate: (String) -> Unit,
)

@Composable
internal fun ordersFilterLabels(): OrdersFilterLabels =
    OrdersFilterLabels(
        all = stringResource(R.string.orders_filter_all),
        completed = stringResource(R.string.orders_filter_completed),
        cancelled = stringResource(R.string.orders_filter_cancelled),
        refunded = stringResource(R.string.orders_filter_refunded),
        dineIn = stringResource(R.string.orders_filter_dine_in),
        takeaway = stringResource(R.string.orders_filter_takeaway),
        delivery = stringResource(R.string.orders_filter_delivery),
        today = stringResource(R.string.orders_filter_today),
        yesterday = stringResource(R.string.orders_filter_yesterday),
        lastSevenDays = stringResource(R.string.orders_filter_last_7_days),
        thisMonth = stringResource(R.string.orders_filter_this_month),
        custom = stringResource(R.string.orders_filter_custom),
        from = stringResource(R.string.orders_filter_from),
        to = stringResource(R.string.orders_filter_to),
    )
