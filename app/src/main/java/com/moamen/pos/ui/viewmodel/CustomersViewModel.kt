package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

class CustomersViewModel(
    private val posRepository: PosRepository,
    private val customerContactsRepository: CustomerContactsRepository,
) : ViewModel() {
    val customers: StateFlow<List<Customer>> =
        posRepository.allCustomers.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val payments: StateFlow<List<CustomerPayment>> =
        posRepository.allCustomerPayments.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    fun ordersForCustomer(customerId: Long): Flow<List<Order>> = posRepository.getOrdersForCustomer(customerId)

    fun observePhones(customerId: Long): Flow<List<CustomerPhone>> = customerContactsRepository.observePhones(customerId)

    fun observeAddresses(customerId: Long): Flow<List<CustomerAddress>> = customerContactsRepository.observeAddresses(customerId)

    suspend fun getExtraPhones(customerId: Long): List<String> = customerContactsRepository.getPhones(customerId).map { it.phone }

    suspend fun getExtraAddresses(customerId: Long): List<String> = customerContactsRepository.getAddresses(customerId).map { it.address }
}
