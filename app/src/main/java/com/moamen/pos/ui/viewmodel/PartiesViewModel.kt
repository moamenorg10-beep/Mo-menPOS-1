package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** العملاء والموردون وجهات الاتصال وشاشة المتصل. المنطق في [PartiesOperations]. */
class PartiesViewModel(
    application: Application,
    private val repository: PosRepository,
    private val customerContactsRepository: CustomerContactsRepository,
    private val sessionState: SessionState,
    private val cartState: CartState,
) : AndroidViewModel(application) {
    private val permissions = PermissionGate { sessionState.currentUser.value }

    // مطابقة المتصل تحتاج قائمة العملاء حاضرة دائماً، فلا تنتظر مشتركاً في الشاشة.
    private val customersSnapshot = repository.allCustomers.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // --- Customers, Suppliers, Contacts & Caller ID ---
    // المنطق كله في PartiesOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val parties =
        PartiesOperations(
            scope = viewModelScope,
            repository = repository,
            customerContactsRepository = customerContactsRepository,
            permissions = permissions,
            currentUserId = { sessionState.currentUser.value?.id },
            ordersForCaller = repository::getOrdersForCaller,
            customers = { customersSnapshot.value },
            selectCustomer = cartState::selectCustomer,
            logFailure = ::logFailure,
        )

    val incomingCallState: StateFlow<IncomingCallData?> = parties.incomingCallState

    fun addCustomer(
        name: String,
        phone: String,
        address: String = "",
        notes: String = "",
        extraPhones: List<String> = emptyList(),
        extraAddresses: List<String> = emptyList(),
        onComplete: ((Long) -> Unit)? = null,
    ) = parties.addCustomer(name, phone, address, notes, extraPhones, extraAddresses, onComplete)

    fun updateCustomer(customer: Customer) = parties.updateCustomer(customer)

    fun updateCustomerWithContacts(
        customer: Customer,
        extraPhones: List<String>,
        extraAddresses: List<String>,
        onComplete: (() -> Unit)? = null,
    ) = parties.updateCustomerWithContacts(customer, extraPhones, extraAddresses, onComplete)

    /** سداد دين عميل آجل (كلي أو جزئي). المبلغ بالقرش. يتطلب وردية مفتوحة ولا يتجاوز الدين. */
    fun payCustomerDebt(
        customerId: Long,
        amount: Long,
        method: String,
        note: String = "",
        invoices: Set<Long> = emptySet(),
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.payCustomerDebt(customerId, amount, method, note, invoices, onResult)

    fun deleteCustomer(
        id: Long,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.deleteCustomer(id, onResult)

    fun addSupplier(
        name: String,
        category: String,
        phone: String,
        address: String = "",
        email: String = "",
    ) = parties.addSupplier(name, category, phone, address, email)

    fun updateSupplier(supplier: Supplier) = parties.updateSupplier(supplier)

    fun deleteSupplier(
        id: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.deleteSupplier(id, onComplete)

    fun observeExtraPhones(customerId: Long): kotlinx.coroutines.flow.Flow<List<CustomerPhone>> = parties.observeExtraPhones(customerId)

    fun observeExtraAddresses(customerId: Long): kotlinx.coroutines.flow.Flow<List<CustomerAddress>> = parties.observeExtraAddresses(customerId)

    fun updateExtraPhone(
        id: Long,
        newPhone: String,
    ) = parties.updateExtraPhone(id, newPhone)

    fun deleteExtraPhone(id: Long) = parties.deleteExtraPhone(id)

    fun updateExtraAddress(
        id: Long,
        newAddress: String,
    ) = parties.updateExtraAddress(id, newAddress)

    fun deleteExtraAddress(id: Long) = parties.deleteExtraAddress(id)

    fun addExtraPhone(
        customerId: Long,
        phone: String,
    ) = parties.addExtraPhone(customerId, phone)

    fun updatePrimaryPhone(
        customerId: Long,
        newPhone: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.updatePrimaryPhone(customerId, newPhone, onResult)

    fun updatePrimaryAddress(
        customerId: Long,
        newAddress: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.updatePrimaryAddress(customerId, newAddress, onResult)

    fun addExtraAddress(
        customerId: Long,
        address: String,
    ) = parties.addExtraAddress(customerId, address)

    fun saveCustomerContacts(
        customerId: Long,
        phones: List<String>,
        addresses: List<String>,
    ) = parties.saveCustomerContacts(customerId, phones, addresses)

    fun handleIncomingCall(phoneRaw: String) = parties.handleIncomingCall(phoneRaw)

    fun dismissIncomingCall() = parties.dismissIncomingCall()

    fun saveCustomerFromCall(
        name: String,
        phone: String,
        address: String,
        notes: String,
        onSaved: (Customer) -> Unit = {},
    ) = parties.saveCustomerFromCall(name, phone, address, notes, onSaved)
}
