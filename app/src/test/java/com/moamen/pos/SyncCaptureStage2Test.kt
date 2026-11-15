package com.moamen.pos

import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.DeviceInfo
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.StockItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * اختبارات المرحلة 2 من خطة المزامنة:
 * - مشغّلات التقاط التغييرات (sync_queue) عند الإدراج والتحديث والحذف.
 * - لا التقاط قبل ربط المتجر (storeId فارغ).
 * - لا التقاط ولا تجاوز لـ HLC أثناء تطبيق تعديلات خارجية (applyingRemote = 1).
 * - استمرار التقاط التغييرات حتى عند تعطيل المزامنة (syncEnabled = 0).
 * - تقدم HLC بشكل رتيب على الجداول الثمانية عند التعديل المحلي.
 */
class SyncCaptureStage2Test : StockTestBase() {
    private val sqlite get() = db.openHelper.writableDatabase

    @Before
    fun ensureTriggersInstalled() {
        AppDatabase.installTriggers(sqlite)
    }

    private fun setDeviceState(
        storeId: String,
        applyingRemote: Boolean,
        syncEnabled: Boolean,
    ) {
        sqlite.execSQL(
            """
            INSERT INTO device_info (id, deviceId, deviceCode, createdAt, storeId, lastBatchNo, applyingRemote, syncEnabled, hlcLast, clockOffsetMs)
            VALUES (1, 'DEV-1', 'A', 1000, '$storeId', 0, ${if (applyingRemote) 1 else 0}, ${if (syncEnabled) 1 else 0}, 0, 0)
            ON CONFLICT(id) DO UPDATE SET
                storeId = excluded.storeId,
                lastBatchNo = excluded.lastBatchNo,
                applyingRemote = excluded.applyingRemote,
                syncEnabled = excluded.syncEnabled;
            """.trimIndent(),
        )
    }

    private fun getQueueCount(): Long {
        sqlite.query("SELECT COUNT(*) FROM sync_queue").use { c ->
            c.moveToFirst()
            return c.getLong(0)
        }
    }

    private fun getLastQueueItem(): Triple<String, String, String>? {
        sqlite.query("SELECT tableName, rowUuid, operation FROM sync_queue ORDER BY id DESC LIMIT 1").use { c ->
            if (c.moveToFirst()) {
                return Triple(c.getString(0), c.getString(1), c.getString(2))
            }
            return null
        }
    }

    @Test
    fun noSyncQueueBeforeJoiningStore() =
        runBlocking {
            // متجر لم ينضم بعد (storeId فارغ)
            setDeviceState(storeId = "", applyingRemote = false, syncEnabled = false)

            val cat = Category(name = "مشروبات")
            val catId = dao.insertCategory(cat)
            assertTrue(catId > 0)

            assertEquals("يجب ألا يُسجل أي تغيير في الطابور قبل الانضمام لمتجر", 0L, getQueueCount())
        }

    @Test
    fun syncQueueCapturesInsertUpdateDeleteAfterJoining() =
        runBlocking {
            setDeviceState(storeId = "STORE-XYZ", applyingRemote = false, syncEnabled = true)

            // 1. INSERT
            val customer = Customer(name = "عميل تجريبي", phone = "01011112222")
            val custId = dao.insertCustomer(customer)
            val inserted = dao.getCustomerById(custId)!!
            val count = getQueueCount()
            if (count != 1L) {
                val all =
                    sqlite.query("SELECT id, tableName, rowUuid, operation FROM sync_queue").use { c ->
                        buildList {
                            while (c.moveToNext()) {
                                add("${c.getLong(0)}: ${c.getString(1)} ${c.getString(2)} ${c.getString(3)}")
                            }
                        }
                    }
                throw AssertionError("Expected 1 but got $count: $all")
            }
            assertEquals(1L, count)
            var last = getLastQueueItem()!!
            assertEquals("customers", last.first)
            assertEquals(inserted.uuid, last.second)
            assertEquals("INSERT", last.third)

            // 2. UPDATE
            dao.updateCustomer(inserted.copy(name = "عميل معدل"))
            assertEquals(2L, getQueueCount())
            last = getLastQueueItem()!!
            assertEquals("customers", last.first)
            assertEquals(inserted.uuid, last.second)
            assertEquals("UPDATE", last.third)

            // 3. DELETE (مسح السجل)
            sqlite.execSQL("DELETE FROM customers WHERE id = $custId")
            assertEquals(3L, getQueueCount())
            last = getLastQueueItem()!!
            assertEquals("customers", last.first)
            assertEquals(inserted.uuid, last.second)
            assertEquals("DELETE", last.third)
        }

    @Test
    fun syncQueueCapturesEvenWhenSyncDisabledAfterJoining() =
        runBlocking {
            // عند تعطيل المزامنة من الإعدادات العامة (syncEnabled = 0) بعد الانضمام
            setDeviceState(storeId = "STORE-XYZ", applyingRemote = false, syncEnabled = false)

            val item =
                StockItem(
                    name = "مخزون تجريبي",
                    unit = "قطعة",
                    costPerUnitMilli = 5000L,
                    stockQuantity = 10_000L,
                    minStockAlert = 1000L,
                )
            val itemId = dao.insertStockItemNew(item)
            val inserted = dao.getStockItemById(itemId)!!

            assertEquals(1L, getQueueCount())
            val last = getLastQueueItem()!!
            assertEquals("stock_items", last.first)
            assertEquals(inserted.uuid, last.second)
            assertEquals("INSERT", last.third)
        }

    @Test
    fun noSyncQueueWhenApplyingRemote() =
        runBlocking {
            // أثناء تطبيق ما وصل من أجهزة أخرى (applyingRemote = 1)
            setDeviceState(storeId = "STORE-XYZ", applyingRemote = true, syncEnabled = true)

            val cat = Category(name = "حلويات قادمة من جهاز آخر")
            val catId = dao.insertCategory(cat)
            assertTrue(catId > 0)

            assertEquals("لا يجوز تسجيل أي تغيير يُحدثه محرك الاستقبال نفسه", 0L, getQueueCount())
        }

    @Test
    fun hlcAdvancesMonotonicallyOnLocalWrites() =
        runBlocking {
            setDeviceState(storeId = "STORE-XYZ", applyingRemote = false, syncEnabled = true)

            val cat1 = Category(name = "فئة 1")
            val id1 = dao.insertCategory(cat1)
            val row1 = dao.getCategoryById(id1)!!
            assertTrue("يجب أن يكون HLC أكبر من 0", row1.hlc > 0L)

            val cat2 = Category(name = "فئة 2")
            val id2 = dao.insertCategory(cat2)
            val row2 = dao.getCategoryById(id2)!!
            assertTrue("يجب أن يتقدم HLC رتيباً", row2.hlc > row1.hlc)

            // تحديث الفئة الأولى يرفع HLC فوق الثانية
            dao.updateCategory(row1.copy(name = "فئة 1 معدلة"))
            val row1Updated = dao.getCategoryById(id1)!!
            assertTrue("تحديث الصف يرفع HLC", row1Updated.hlc > row2.hlc)
        }

    @Test
    fun hlcNotOverwrittenWhenApplyingRemote() =
        runBlocking {
            setDeviceState(storeId = "STORE-XYZ", applyingRemote = true, syncEnabled = true)

            val incomingHlc = 1234567890L
            val cat = Category(name = "فئة عن بعد", hlc = incomingHlc)
            val id = dao.insertCategory(cat)
            val inserted = dao.getCategoryById(id)!!

            assertEquals("عند تطبيق تعديل عن بعد لا يجب تغيير HLC الوارد", incomingHlc, inserted.hlc)
        }
}
