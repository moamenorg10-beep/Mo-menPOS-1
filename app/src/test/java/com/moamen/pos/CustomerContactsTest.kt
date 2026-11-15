package com.moamen.pos

import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CustomerContactsTest : StockTestBase() {
    private val contactsDao by lazy { db.customerContactsDao() }
    private val repo by lazy { CustomerContactsRepository(contactsDao) }

    @Test
    fun testCustomerContactsCRUD() =
        runBlocking {
            val customerId =
                dao.insertCustomer(
                    Customer(
                        name = "أحمد محمد",
                        phone = "01012345678",
                        address = "شارع التحرير",
                    ),
                )

            // Save multiple extra phones and addresses
            repo.savePhones(customerId, listOf("01198765432", "01233334444"))
            repo.saveAddresses(customerId, listOf("ميدان الدقي", "مدينة نصر"))

            val phones = repo.getPhones(customerId)
            val addresses = repo.getAddresses(customerId)

            assertEquals(2, phones.size)
            assertEquals(2, addresses.size)
            assertTrue(phones.any { it.phone == "01198765432" })
            assertTrue(addresses.any { it.address == "ميدان الدقي" })

            // Update single phone and address
            val firstPhone = phones.first { it.phone == "01198765432" }
            repo.updatePhone(firstPhone.id, "01100000000")
            val updatedPhones = repo.getPhones(customerId)
            assertTrue(updatedPhones.any { it.phone == "01100000000" })
            assertFalse(updatedPhones.any { it.phone == "01198765432" })

            // Delete single phone
            repo.deletePhone(firstPhone.id)
            val phonesAfterDelete = repo.getPhones(customerId)
            assertEquals(1, phonesAfterDelete.size)

            // Delete single address
            val firstAddress = addresses.first()
            repo.deleteAddress(firstAddress.id)
            val addressesAfterDelete = repo.getAddresses(customerId)
            assertEquals(1, addressesAfterDelete.size)
        }

    @Test
    fun testCallerResolutionAndPrimaryPhonePromotion() =
        runBlocking {
            val customerId =
                dao.insertCustomer(
                    Customer(
                        name = "محمود علي",
                        phone = "01011112222",
                        address = "المعادي",
                    ),
                )

            repo.savePhones(customerId, listOf("01255556666"))

            // Call from secondary phone with country code
            val resolved = repo.resolveCaller("201255556666")
            assertNotNull(resolved)
            assertEquals(customerId, resolved!!.id)
            // Secondary phone should now be primary
            assertEquals("01255556666", resolved.phone)

            // Old primary should now be in secondary
            val secondaryPhones = repo.getPhones(customerId)
            assertTrue(secondaryPhones.any { it.phone == "01011112222" })
        }

    @Test
    fun testSetPrimaryAddressPromotion() =
        runBlocking {
            val customerId =
                dao.insertCustomer(
                    Customer(
                        name = "سارة إبراهيم",
                        phone = "01511113333",
                        address = "الزمالك",
                    ),
                )

            repo.saveAddresses(customerId, listOf("مصر الجديدة", "التجمع الخامس"))

            // Set an existing secondary address as primary
            repo.setPrimaryAddress(customerId, "مصر الجديدة")

            val customerAfter = contactsDao.getCustomer(customerId)
            assertNotNull(customerAfter)
            assertEquals("مصر الجديدة", customerAfter!!.address)

            // Old primary should be in secondary
            val secondary = repo.getAddresses(customerId)
            assertTrue(secondary.any { it.address == "الزمالك" })
        }

    @Test
    fun testCascadeDeleteOnCustomerRemoval() =
        runBlocking {
            val customerId =
                dao.insertCustomer(
                    Customer(
                        name = "عميل للتجربة",
                        phone = "01099998888",
                        address = "شبرا",
                    ),
                )

            repo.savePhones(customerId, listOf("01111111111"))
            repo.saveAddresses(customerId, listOf("شبرا الخيمة"))

            assertEquals(1, repo.getPhones(customerId).size)
            assertEquals(1, repo.getAddresses(customerId).size)

            // Delete customer
            dao.deleteCustomer(customerId)

            assertEquals(0, repo.getPhones(customerId).size)
            assertEquals(0, repo.getAddresses(customerId).size)
        }

    @Test
    fun testBackupRestoreWithCustomerContacts() {
        val backupData =
            BackupHelper.FullBackupData(
                customers =
                    listOf(
                        Customer(id = 1, name = "عميل النسخة", phone = "01000000000", address = "القاهرة"),
                    ),
                customerPhones =
                    listOf(
                        CustomerPhone(id = 1, customerId = 1, phone = "01122223333"),
                    ),
                customerAddresses =
                    listOf(
                        CustomerAddress(id = 1, customerId = 1, address = "الجيزة"),
                    ),
            )

        val json = BackupHelper.createFullBackupJson(backupData)
        val restored = BackupHelper.parseFullBackupJson(json, requireAllSections = false)

        assertEquals(1, restored.customers.size)
        assertEquals(1, restored.customerPhones.size)
        assertEquals(1, restored.customerAddresses.size)
        assertEquals("01122223333", restored.customerPhones.first().phone)
        assertEquals("الجيزة", restored.customerAddresses.first().address)
    }
}
