package com.moamen.pos

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.sync.SyncMergeEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.zip.GZIPInputStream

/** العرض وبنده ينتقلان بين جهازين مع ربط المفاتيح بمعرّفات الجهاز المستقبل. */
@RunWith(RobolectricTestRunner::class)
class PricingSyncTest {
    private fun database() =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<android.content.Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    private val dbA = database()
    private val dbB = database()

    @After
    fun tearDown() {
        dbA.close()
        dbB.close()
    }

    @Test
    fun promotionWithItemReachesSecondDevice() =
        runBlocking {
            listOf(dbA to "A", dbB to "B").forEach { (db, code) ->
                val sqlite = db.openHelper.writableDatabase
                AppDatabase.installTriggers(sqlite)
                sqlite.execSQL("DELETE FROM device_info WHERE id = 1")
                sqlite.execSQL(
                    "INSERT INTO device_info (id, deviceId, deviceCode, createdAt, storeId, lastBatchNo, applyingRemote, " +
                        "syncEnabled, hlcLast, clockOffsetMs) VALUES (1, 'dev$code', '$code', 1000, 'store', 0, 0, 1, 0, 0)",
                )
            }
            dbA.posDao().insertCategory(Category(name = "drinks", sortOrder = 1))
            val categoryId =
                dbA.openHelper.writableDatabase.query("SELECT id FROM categories WHERE name = 'drinks'").use {
                    it.moveToFirst()
                    it.getLong(0)
                }
            dbA.posDao().createPromotion(
                PromotionEntity(name = "p"),
                PromotionItemEntity(promotionId = 0, categoryId = categoryId, effectValue = 1000),
            )

            val outbox = SyncMergeEngine(dbA).packageOutboxBatch(dbA.openHelper.writableDatabase, "devA")!!
            val json = GZIPInputStream(outbox.payload.inputStream()).bufferedReader().use { it.readText() }
            SyncMergeEngine(dbB).applyIncomingBatch(dbB.openHelper.writableDatabase, JSONObject(json))

            val promotion = dbB.posDao().getAllPromotionsSync().single()
            assertEquals(
                promotion.id,
                dbB
                    .posDao()
                    .getAllPromotionItemsSync()
                    .single()
                    .promotionId,
            )
        }
}
