package com.moamen.pos.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPhone
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CustomerContactsDao {
    // ---------- العميل ----------
    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    abstract suspend fun getCustomer(id: Long): Customer?

    @Query("SELECT * FROM customers WHERE phone = :phone LIMIT 1")
    abstract suspend fun findCustomerByPrimaryPhone(phone: String): Customer?

    @Query("UPDATE customers SET phone = :phone WHERE id = :id")
    abstract suspend fun updatePrimaryPhone(
        id: Long,
        phone: String,
    )

    @Query("UPDATE customers SET address = :address WHERE id = :id")
    abstract suspend fun updatePrimaryAddress(
        id: Long,
        address: String,
    )

    // ---------- الأرقام الإضافية ----------
    @Query("SELECT * FROM customer_phones WHERE customerId = :customerId ORDER BY id")
    abstract fun observePhones(customerId: Long): Flow<List<CustomerPhone>>

    @Query("SELECT * FROM customer_phones WHERE customerId = :customerId ORDER BY id")
    abstract suspend fun getPhones(customerId: Long): List<CustomerPhone>

    @Query("SELECT * FROM customer_phones WHERE phone = :phone LIMIT 1")
    abstract suspend fun findSecondaryByPhone(phone: String): CustomerPhone?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertPhone(phone: CustomerPhone): Long

    @Query("DELETE FROM customer_phones WHERE id = :id")
    abstract suspend fun deletePhoneById(id: Long)

    @Query("DELETE FROM customer_phones WHERE customerId = :customerId")
    abstract suspend fun deleteAllPhones(customerId: Long)

    // ---------- العناوين الإضافية ----------
    @Query("SELECT * FROM customer_addresses WHERE customerId = :customerId ORDER BY id")
    abstract fun observeAddresses(customerId: Long): Flow<List<CustomerAddress>>

    @Query("SELECT * FROM customer_addresses WHERE customerId = :customerId ORDER BY id")
    abstract suspend fun getAddresses(customerId: Long): List<CustomerAddress>

    @Query("SELECT * FROM customer_addresses WHERE customerId = :customerId AND address = :address LIMIT 1")
    abstract suspend fun findAddress(
        customerId: Long,
        address: String,
    ): CustomerAddress?

    @Insert
    abstract suspend fun insertAddress(address: CustomerAddress): Long

    @Query("DELETE FROM customer_addresses WHERE id = :id")
    abstract suspend fun deleteAddressById(id: Long)

    @Query("DELETE FROM customer_addresses WHERE customerId = :customerId")
    abstract suspend fun deleteAllAddresses(customerId: Long)

    @Query("UPDATE customer_phones SET phone = :newPhone WHERE id = :id")
    abstract suspend fun updatePhone(
        id: Long,
        newPhone: String,
    )

    @Query("UPDATE customer_addresses SET address = :newAddress WHERE id = :id")
    abstract suspend fun updateAddress(
        id: Long,
        newAddress: String,
    )

    // ---------- عمليات مركّبة (داخل Transaction) ----------

    /**
     * ترقية رقم ثانوي ليصبح هو الرئيسي.
     * الرقم الرئيسي القديم ينتقل إلى جدول الأرقام الإضافية حتى لا يضيع.
     */
    @Transaction
    open suspend fun promotePhone(
        customerId: Long,
        secondary: CustomerPhone,
    ) {
        val customer = getCustomer(customerId) ?: return
        val oldPrimary = customer.phone
        deletePhoneById(secondary.id)
        updatePrimaryPhone(customerId, secondary.phone)
        if (oldPrimary.isNotBlank() && oldPrimary != secondary.phone) {
            insertPhone(CustomerPhone(customerId = customerId, phone = oldPrimary))
        }
    }

    /**
     * جعل عنوان معيّن هو الرئيسي (عند إتمام الطلب).
     * - لو هو بالفعل الرئيسي: لا شيء.
     * - لو كان ضمن الإضافية: يُحذف منها، ويُنقل العنوان الرئيسي القديم إلى الإضافية.
     * - لو عنوان جديد تمامًا: يصبح رئيسيًا والقديم ينتقل للإضافية.
     */
    @Transaction
    open suspend fun setPrimaryAddress(
        customerId: Long,
        newAddress: String,
    ) {
        val address = newAddress.trim()
        if (address.isEmpty()) return
        val customer = getCustomer(customerId) ?: return
        val oldPrimary = customer.address
        if (oldPrimary == address) return

        findAddress(customerId, address)?.let { deleteAddressById(it.id) }
        updatePrimaryAddress(customerId, address)
        if (oldPrimary.isNotBlank() && findAddress(customerId, oldPrimary) == null) {
            insertAddress(CustomerAddress(customerId = customerId, address = oldPrimary))
        }
    }

    /** استبدال كل الأرقام الإضافية بقائمة جديدة. */
    @Transaction
    open suspend fun replacePhones(
        customerId: Long,
        phones: List<String>,
    ) {
        deleteAllPhones(customerId)
        phones.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach {
            insertPhone(CustomerPhone(customerId = customerId, phone = it))
        }
    }

    /** استبدال كل العناوين الإضافية بقائمة جديدة. */
    @Transaction
    open suspend fun replaceAddresses(
        customerId: Long,
        addresses: List<String>,
    ) {
        deleteAllAddresses(customerId)
        addresses.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach {
            insertAddress(CustomerAddress(customerId = customerId, address = it))
        }
    }
}
