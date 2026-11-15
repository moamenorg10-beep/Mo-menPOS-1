package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.dao.CustomerContactsDao
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.RemovalOutcome
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppDateFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

data class IncomingCallData(
    val phoneNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val customer: Customer? = null,
    val pastOrdersCount: Int = 0,
    val totalSpent: Long = 0L,
    val lastOrderDate: String? = null,
    val lastOrderSummary: String = "",
    val isDismissed: Boolean = false,
)

/**
 * منطق الأطراف: العملاء (إضافة وتعديل وسداد دين وحذف)، الموردون، أرقام وعناوين العميل الإضافية،
 * وتعريف المتصل عند المكالمات الواردة.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor.
 * [PosViewModel] يحتفظ بنفس الدوال العامة ويفوّض إليه، فلا تتغير أي شاشة.
 *
 * @param currentUserId تُستدعى وقت السداد لمعرفة المستخدم الحالي (لا تُحفظ نتيجتها).
 * @param ordersForCaller تقرأ طلبات المتصل من القاعدة بالمعرّف/الهاتف (لا من نافذة العرض). وcustomers: دالة تقرأ أحدث قائمة عملاء.
 * @param selectCustomer تُستدعى لاختيار العميل في شاشة البيع بعد حفظه من المكالمة.
 * @param logFailure لتسجيل الخطأ دون كشف تفاصيله للمستخدم.
 */
@Suppress("LongParameterList") // تبعيات تُحقن من PosViewModel (دوال قراءة/كتابة)، لا حالة متراكمة
internal class PartiesOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val customerContactsRepository: CustomerContactsRepository,
    private val customerContactsDao: CustomerContactsDao,
    private val permissions: PermissionGate,
    private val currentUserId: () -> Long?,
    private val ordersForCaller: suspend (customerId: Long?, phone: String) -> List<Order>,
    private val customers: () -> List<Customer>,
    private val selectCustomer: (Customer?) -> Unit,
    private val logFailure: (Throwable) -> Unit,
) {
    private val _incomingCallState = MutableStateFlow<IncomingCallData?>(null)
    val incomingCallState: StateFlow<IncomingCallData?> = _incomingCallState.asStateFlow()

    // --- Customers ---
    fun addCustomer(
        name: String,
        phone: String,
        address: String = "",
        notes: String = "",
        extraPhones: List<String> = emptyList(),
        extraAddresses: List<String> = emptyList(),
        onComplete: ((Long) -> Unit)? = null,
    ) {
        if (!permissions.has(Permission.POS)) return
        scope.launch {
            val normalizedPrimaryPhone = customerContactsRepository.normalizePhone(phone.trim())
            val newId =
                repository.insertCustomer(
                    Customer(
                        name = name.trim(),
                        phone = normalizedPrimaryPhone.ifBlank { "غير مسجل" },
                        points = 10,
                        totalOrders = 0,
                        address = address.trim(),
                        notes = notes.trim(),
                    ),
                )
            if (newId > 0L) {
                val validPhones =
                    extraPhones
                        .map { customerContactsRepository.normalizePhone(it) }
                        .filter { it.isNotBlank() && it != normalizedPrimaryPhone }
                val validAddresses =
                    extraAddresses
                        .map { it.trim() }
                        .filter { it.isNotBlank() && it != address.trim() }
                customerContactsRepository.savePhones(newId, validPhones)
                customerContactsRepository.saveAddresses(newId, validAddresses)
            }
            onComplete?.invoke(newId)
        }
    }

    fun updateCustomer(customer: Customer) {
        if (!permissions.has(Permission.POS)) return
        scope.launch {
            val normalizedPhone = customerContactsRepository.normalizePhone(customer.phone.trim())
            repository.updateCustomer(customer.copy(phone = normalizedPhone.ifBlank { "غير مسجل" }), currentUserId())
        }
    }

    fun updateCustomerWithContacts(
        customer: Customer,
        extraPhones: List<String>,
        extraAddresses: List<String>,
        onComplete: (() -> Unit)? = null,
    ) {
        if (!permissions.has(Permission.POS)) return
        scope.launch {
            val normalizedPrimaryPhone = customerContactsRepository.normalizePhone(customer.phone.trim())
            repository.updateCustomer(
                customer.copy(
                    phone = normalizedPrimaryPhone.ifBlank { "غير مسجل" },
                    address = customer.address.trim(),
                    name = customer.name.trim(),
                    notes = customer.notes.trim(),
                ),
                currentUserId(),
            )
            val validPhones =
                extraPhones
                    .map { customerContactsRepository.normalizePhone(it) }
                    .filter { it.isNotBlank() && it != normalizedPrimaryPhone }
            val validAddresses =
                extraAddresses
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it != customer.address.trim() }
            customerContactsRepository.savePhones(customer.id, validPhones)
            customerContactsRepository.saveAddresses(customer.id, validAddresses)
            onComplete?.invoke()
        }
    }

    /** سداد دين عميل آجل (كلي أو جزئي). المبلغ بالقرش. يتطلب وردية مفتوحة ولا يتجاوز الدين. */
    fun payCustomerDebt(
        customerId: Long,
        amount: Long,
        method: String,
        note: String = "",
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.POS)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            val id =
                try {
                    repository.payCustomerDebt(customerId, amount, method, note.trim(), currentUserId())
                } catch (e: android.database.sqlite.SQLiteException) {
                    logFailure(e)
                    -1L
                }
            if (id > 0L) {
                onResult(true, "تم تسجيل السداد بنجاح.")
            } else {
                onResult(false, "تعذر تسجيل السداد. تأكد من وجود وردية مفتوحة وأن المبلغ أكبر من صفر ولا يتجاوز الدين.")
            }
        }
    }

    /**
     * يرجع (true، "") عند الحذف الفعلي، و(true، رسالة) عند الإيقاف (للعميل ذي الطلبات/الدفعات: يُخفى من القوائم
     * ويبقى تاريخه)، و(false، سبب) عند الرفض (رصيد آجل غير مسدد).
     */
    fun deleteCustomer(
        id: Long,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.POS)) {
            onResult(false, "ليست لديك صلاحية حذف العملاء")
            return
        }
        scope.launch {
            when (repository.removeOrDeactivateCustomer(id, currentUserId())) {
                RemovalOutcome.DELETED -> onResult(true, "")
                RemovalOutcome.DEACTIVATED -> onResult(true, "تم إيقاف العميل بدل حذفه لوجود طلبات أو دفعات له؛ تاريخه محفوظ.")
                RemovalOutcome.REFUSED -> onResult(false, "لا يمكن حذف عميل عليه رصيد آجل؛ سدّد الدين أولاً")
                RemovalOutcome.NOT_FOUND -> onResult(false, "العميل غير موجود")
            }
        }
    }

    // --- Suppliers ---
    fun addSupplier(
        name: String,
        category: String,
        phone: String,
        address: String = "",
        email: String = "",
    ) {
        if (!permissions.has(Permission.PURCHASES)) return
        scope.launch {
            repository.insertSupplier(
                Supplier(
                    name = name.trim(),
                    category = category.trim().ifBlank { "توريدات عامة" },
                    phone = phone.trim().ifBlank { "غير مسجل" },
                    address = address.trim(),
                    email = email.trim(),
                ),
            )
        }
    }

    fun updateSupplier(supplier: Supplier) {
        if (!permissions.has(Permission.PURCHASES)) return
        scope.launch {
            repository.updateSupplier(supplier)
        }
    }

    fun deleteSupplier(
        id: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.PURCHASES)) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            when (repository.removeOrDeactivateSupplier(id, currentUserId())) {
                RemovalOutcome.DELETED -> onComplete(true, "تم حذف المورد.")
                RemovalOutcome.DEACTIVATED -> onComplete(true, "تم إيقاف المورد بدل حذفه لوجود فواتير أو مصروفات له؛ تاريخه محفوظ.")
                RemovalOutcome.REFUSED -> onComplete(false, "لا يمكن حذف مورد له رصيد مستحق؛ سدّد المستحق أولاً.")
                RemovalOutcome.NOT_FOUND -> onComplete(false, "المورد غير موجود.")
            }
        }
    }

    // --- Extra phones & addresses, caller ID ---
    suspend fun getExtraPhones(customerId: Long): List<String> = customerContactsRepository.getPhones(customerId).map { it.phone }

    suspend fun getExtraAddresses(customerId: Long): List<String> = customerContactsRepository.getAddresses(customerId).map { it.address }

    fun observeExtraPhones(customerId: Long): kotlinx.coroutines.flow.Flow<List<CustomerPhone>> = customerContactsRepository.observePhones(customerId)

    fun observeExtraAddresses(customerId: Long): kotlinx.coroutines.flow.Flow<List<CustomerAddress>> = customerContactsRepository.observeAddresses(customerId)

    fun updateExtraPhone(
        id: Long,
        newPhone: String,
    ) {
        scope.launch {
            val normalized = customerContactsRepository.normalizePhone(newPhone.trim())
            if (normalized.isNotBlank()) {
                customerContactsRepository.updatePhone(id, normalized)
            }
        }
    }

    fun deleteExtraPhone(id: Long) {
        scope.launch {
            customerContactsRepository.deletePhone(id)
        }
    }

    fun updateExtraAddress(
        id: Long,
        newAddress: String,
    ) {
        scope.launch {
            if (newAddress.trim().isNotBlank()) {
                customerContactsRepository.updateAddress(id, newAddress.trim())
            }
        }
    }

    fun deleteExtraAddress(id: Long) {
        scope.launch {
            customerContactsRepository.deleteAddress(id)
        }
    }

    fun addExtraPhone(
        customerId: Long,
        phone: String,
    ) {
        scope.launch {
            val normalized = customerContactsRepository.normalizePhone(phone.trim())
            if (normalized.isNotBlank()) {
                customerContactsDao.insertPhone(CustomerPhone(customerId = customerId, phone = normalized))
            }
        }
    }

    fun addExtraAddress(
        customerId: Long,
        address: String,
    ) {
        scope.launch {
            if (address.trim().isNotBlank()) {
                customerContactsDao.insertAddress(CustomerAddress(customerId = customerId, address = address.trim()))
            }
        }
    }

    /** تغيير الهاتف الرئيسي للعميل مباشرة من ملف العميل. */
    fun updatePrimaryPhone(
        customerId: Long,
        newPhone: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.POS)) {
            onResult(false, "ليست لديك صلاحية تعديل بيانات العميل.")
            return
        }
        scope.launch {
            val normalized = customerContactsRepository.normalizePhone(newPhone.trim())
            if (normalized.isBlank()) {
                onResult(false, "أدخل رقم هاتف صحيح.")
                return@launch
            }
            val primaryOwner = customerContactsDao.findCustomerByPrimaryPhone(normalized)
            val secondaryOwner = customerContactsDao.findSecondaryByPhone(normalized)
            if ((primaryOwner != null && primaryOwner.id != customerId) ||
                (secondaryOwner != null && secondaryOwner.customerId != customerId)
            ) {
                onResult(false, "هذا الرقم مسجل لعميل آخر.")
                return@launch
            }
            // لو الرقم كان ضمن الأرقام الإضافية لنفس العميل يُحذف منها حتى لا يتكرر
            if (secondaryOwner != null) customerContactsDao.deletePhoneById(secondaryOwner.id)
            customerContactsDao.updatePrimaryPhone(customerId, normalized)
            onResult(true, "تم تحديث الهاتف الرئيسي.")
        }
    }

    /** تغيير العنوان الرئيسي للعميل مباشرة من ملف العميل (يُسمح بتفريغه). */
    fun updatePrimaryAddress(
        customerId: Long,
        newAddress: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.POS)) {
            onResult(false, "ليست لديك صلاحية تعديل بيانات العميل.")
            return
        }
        scope.launch {
            val address = newAddress.trim()
            // لو العنوان كان ضمن الإضافية يُحذف منها حتى لا يتكرر
            if (address.isNotEmpty()) {
                customerContactsDao.findAddress(customerId, address)?.let { customerContactsDao.deleteAddressById(it.id) }
            }
            customerContactsDao.updatePrimaryAddress(customerId, address)
            onResult(true, "تم تحديث العنوان الرئيسي.")
        }
    }

    fun saveCustomerContacts(
        customerId: Long,
        phones: List<String>,
        addresses: List<String>,
    ) {
        scope.launch {
            customerContactsRepository.savePhones(customerId, phones.map { customerContactsRepository.normalizePhone(it) })
            customerContactsRepository.saveAddresses(customerId, addresses)
        }
    }

    fun handleIncomingCall(phoneRaw: String) {
        scope.launch {
            val matchedCustomer = customerContactsRepository.resolveCaller(phoneRaw)
            val cleanPhone = customerContactsRepository.normalizePhone(phoneRaw)

            // من القاعدة مباشرة (لا من نافذة العرض): عدد الطلبات السابقة والمبلغ المنفق يخصّان كل تاريخ العميل.
            val matchedOrders =
                if (matchedCustomer != null) {
                    ordersForCaller(matchedCustomer.id, cleanPhone)
                } else if (cleanPhone.length >= 6) {
                    ordersForCaller(null, cleanPhone)
                } else {
                    emptyList()
                }

            val completedOrders = matchedOrders.filter { it.status == OrderStatus.COMPLETED }
            val ordersCount = matchedOrders.size
            val totalSpent = completedOrders.sumOf { it.totalAmount }
            val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar"))
            val lastDate = matchedOrders.firstOrNull()?.createdAt?.let { sdf.format(Date(it)) }

            val lastSummary =
                if (matchedOrders.isNotEmpty()) {
                    "آخر فاتورة: #${matchedOrders.first().orderNumber} بقيمة ${matchedOrders.first().totalAmount} ج.م"
                } else {
                    "لا توجد طلبيات سابقة"
                }

            _incomingCallState.value =
                IncomingCallData(
                    phoneNumber = cleanPhone,
                    timestamp = System.currentTimeMillis(),
                    customer = matchedCustomer,
                    pastOrdersCount = ordersCount,
                    totalSpent = totalSpent,
                    lastOrderDate = lastDate,
                    lastOrderSummary = lastSummary,
                )
        }
    }

    fun dismissIncomingCall() {
        _incomingCallState.value = null
    }

    fun saveCustomerFromCall(
        name: String,
        phone: String,
        address: String,
        notes: String,
        onSaved: (Customer) -> Unit = {},
    ) {
        val cleanPhone = phone.trim()
        if (name.isBlank()) return
        scope.launch {
            val existing = customers().firstOrNull { it.phone.trim() == cleanPhone && cleanPhone.isNotEmpty() }
            if (existing != null) {
                val updated = existing.copy(name = name, address = address, notes = notes)
                repository.updateCustomer(updated)
                selectCustomer(updated)
                _incomingCallState.value = _incomingCallState.value?.copy(customer = updated)
                onSaved(updated)
            } else {
                val newCust = Customer(name = name, phone = cleanPhone, address = address, notes = notes)
                val newId = repository.insertCustomer(newCust)
                val savedCust = newCust.copy(id = newId)
                selectCustomer(savedCust)
                _incomingCallState.value = _incomingCallState.value?.copy(customer = savedCust)
                onSaved(savedCust)
            }
        }
    }
}
