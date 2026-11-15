package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.CustomerContactsDao
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPhone

class CustomerContactsRepository(
    private val dao: CustomerContactsDao,
) {
    /**
     * يبحث بالرقم الرئيسي أولًا، ثم بالأرقام الإضافية.
     * لو وُجد في الإضافية: يُرقَّى ليصبح الرئيسي (والقديم ينتقل للإضافية).
     * يرجع العميل بعد التحديث، أو null لو الرقم غير معروف.
     */
    suspend fun resolveCaller(rawPhone: String): Customer? {
        val phone = normalizePhone(rawPhone)

        dao.findCustomerByPrimaryPhone(phone)?.let { return it }

        val secondary = dao.findSecondaryByPhone(phone) ?: return null
        dao.promotePhone(secondary.customerId, secondary)
        return dao.getCustomer(secondary.customerId)
    }

    suspend fun setPrimaryAddress(
        customerId: Long,
        address: String,
    ) = dao.setPrimaryAddress(customerId, address)

    fun observePhones(customerId: Long) = dao.observePhones(customerId)

    fun observeAddresses(customerId: Long) = dao.observeAddresses(customerId)

    suspend fun getPhones(customerId: Long) = dao.getPhones(customerId)

    suspend fun getAddresses(customerId: Long) = dao.getAddresses(customerId)

    suspend fun savePhones(
        customerId: Long,
        phones: List<String>,
    ) = dao.replacePhones(customerId, phones)

    suspend fun saveAddresses(
        customerId: Long,
        addresses: List<String>,
    ) = dao.replaceAddresses(customerId, addresses)

    suspend fun updatePhone(
        id: Long,
        newPhone: String,
    ) = dao.updatePhone(id, newPhone)

    suspend fun updateAddress(
        id: Long,
        newAddress: String,
    ) = dao.updateAddress(id, newAddress)

    suspend fun deletePhone(id: Long) = dao.deletePhoneById(id)

    suspend fun deleteAddress(id: Long) = dao.deleteAddressById(id)

    suspend fun insertPhone(
        customerId: Long,
        phone: String,
    ) = dao.insertPhone(CustomerPhone(customerId = customerId, phone = phone))

    suspend fun insertAddress(
        customerId: Long,
        address: String,
    ) = dao.insertAddress(CustomerAddress(customerId = customerId, address = address))

    suspend fun findCustomerByPrimaryPhone(phone: String) = dao.findCustomerByPrimaryPhone(phone)

    suspend fun findSecondaryPhone(phone: String) = dao.findSecondaryByPhone(phone)

    suspend fun updatePrimaryPhone(
        customerId: Long,
        phone: String,
    ) = dao.updatePrimaryPhone(customerId, phone)

    suspend fun findAddress(
        customerId: Long,
        address: String,
    ) = dao.findAddress(customerId, address)

    suspend fun updatePrimaryAddress(
        customerId: Long,
        address: String,
    ) = dao.updatePrimaryAddress(customerId, address)

    fun normalizePhone(raw: String): String {
        var d = raw.filter { it.isDigit() }
        if (d.startsWith("0020")) {
            d = "0" + d.removePrefix("0020")
        } else if (d.startsWith("20") && d.length == 12) {
            d = "0" + d.removePrefix("20")
        }
        return d
    }
}
