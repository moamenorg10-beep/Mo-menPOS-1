package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

class OrdersViewModel(
    repository: PosRepository,
) : ViewModel() {
    val orderCount: StateFlow<Int> =
        repository.ordersCount.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            0,
        )

    val shifts: StateFlow<List<Shift>> =
        repository.allShifts.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val activeShift: StateFlow<Shift?> =
        repository.activeShift.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            null,
        )

    private val ordersWindow = OrdersWindow(viewModelScope, repository, activeShift)

    val orders: StateFlow<List<Order>> = ordersWindow.orders

    fun requestOrdersFrom(
        owner: String,
        fromMillis: Long?,
    ) = ordersWindow.request(owner, fromMillis)
}
