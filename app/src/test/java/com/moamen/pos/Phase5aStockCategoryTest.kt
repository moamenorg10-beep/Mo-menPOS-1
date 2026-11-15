package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.sync.DeserializedRowResult
import com.moamen.pos.sync.SyncPayloadConverter
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** المرحلة 5-أ: عمود `stock_items.category` (التنظيف، النسخ الاحتياطي، CSV، المزامنة). */
class Phase5aStockCategoryTest : StockTestBase() {
    private val repo by lazy { PosRepository(dao) }
    private val extra = mutableListOf<AppDatabase>()

    @After
    fun closeExtra() {
        extra.forEach { it.close() }
    }

    private fun newEmptyDatabase(): AppDatabase =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also { extra += it }

    private suspend fun newItem(
        name: String,
        category: String = "",
        qty: Double = 0.0,
    ): Long =
        dao.createStockItemWithOpening(
            StockItem(name = name, unit = "كجم", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = 0L, category = category),
            q(qty),
        )

    private suspend fun categoryOf(id: Long): String = dao.getStockItemById(id)!!.category

    @Test
    fun newItemWithoutCategory_isStoredEmpty_andColumnDefaultCoversRawInserts() =
        runBlocking {
            val id = newItem("سكر")
            assertEquals("", categoryOf(id))

            // إدراج خام بلا العمود (كما تفعل حمولة مزامنة قديمة) يأخذ DEFAULT ''
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO stock_items (name, unit, costPerUnitMilli, stockQuantity, minStockAlert, itemType, trackingMode, updatedAt, uuid, hlc) " +
                    "VALUES ('ملح','كجم',0,0,0,'RAW','SIMPLE',0,'${UUID.randomUUID()}',0)",
            )
            val raw = dao.getAllIngredientsSync().first { it.name == "ملح" }
            assertEquals("", raw.category)
        }

    @Test
    fun create_trimsSpaces_andUnifiesCaseWithExistingCategory() =
        runBlocking {
            val a = newItem("حليب", "Dairy")
            val b = newItem("جبن", "  dairy  ")
            val c = newItem("زبدة", "مشروبات    ساخنة")
            assertEquals("Dairy", categoryOf(a))
            assertEquals("Dairy", categoryOf(b))
            assertEquals("مشروبات ساخنة", categoryOf(c))
            assertEquals(listOf("Dairy", "مشروبات ساخنة"), dao.getStockCategoriesSync())
        }

    @Test
    fun reservedLabels_areStoredAsNoCategory() =
        runBlocking {
            val a = newItem("أ", "بدون تصنيف")
            val b = newItem("ب", "الكل")
            val c = newItem("ج", "   ")
            assertEquals("", categoryOf(a))
            assertEquals("", categoryOf(b))
            assertEquals("", categoryOf(c))
            assertTrue(dao.getStockCategoriesSync().isEmpty())
        }

    @Test
    fun update_normalizesCategory_andEmptyRemovesIt() =
        runBlocking {
            val id = newItem("أرز", "حبوب")
            val other = newItem("عدس", "")
            val item = dao.getStockItemById(other)!!
            repo.updateStockItem(item.copy(category = " حبوب "))
            assertEquals("حبوب", categoryOf(other))

            repo.updateStockItem(dao.getStockItemById(id)!!.copy(category = ""))
            assertEquals("", categoryOf(id))
            assertEquals(listOf("حبوب"), dao.getStockCategoriesSync())
        }

    @Test
    fun backup_roundTrip_keepsCategory() =
        runBlocking {
            val id = newItem("بن", "مشروبات", 5.0)
            val json = BackupHelper.createFullBackupJson(repo.exportFullBackupData())
            val target = newEmptyDatabase()
            PosRepository(target.posDao())
                .restoreFullDatabase(BackupHelper.parseFullBackupJson(json, requireAllSections = true))
            val restored = target.posDao().getAllIngredientsSync().single()
            assertEquals("مشروبات", restored.category)
            assertEquals(dao.getStockItemById(id)!!.uuid, restored.uuid)
        }

    @Test
    fun restoringAnOldBackupWithoutTheField_succeedsWithNoCategory() =
        runBlocking {
            newItem("بن", "مشروبات", 5.0)
            newItem("شاي", "", 2.0)
            val root = JSONObject(BackupHelper.createFullBackupJson(repo.exportFullBackupData()))
            val arr = root.getJSONArray("stockItems")
            for (i in 0 until arr.length()) arr.getJSONObject(i).remove("category")
            // وحالة null صريحة من نسخة تالفة جزئياً
            arr.getJSONObject(0).put("category", JSONObject.NULL)

            val target = newEmptyDatabase()
            PosRepository(target.posDao())
                .restoreFullDatabase(BackupHelper.parseFullBackupJson(root.toString(), requireAllSections = true))
            val items = target.posDao().getAllIngredientsSync()
            assertEquals(2, items.size)
            assertTrue(items.all { it.category == "" })
        }

    @Test
    fun csv_exportsCategory_andOldSixColumnFilesStillImport() =
        runBlocking {
            val id = newItem("طحين", "مخبوزات", 3.0)
            val csv = BackupHelper.exportInventoryToCsv(listOf(dao.getStockItemById(id)!!))
            assertTrue(csv.lines().first().endsWith("التصنيف"))
            val back = BackupHelper.importInventoryFromCsv(csv)
            assertEquals("مخبوزات", back.single().category)

            val old =
                "الرقم التعريفي,اسم المادة,وحدة القياس,تكلفة الوحدة (ج.م),الكمية المتوفرة,حد التنبيه بالنواقص\n" +
                    "1,سكر,كجم,10.00,5,1\n"
            val oldItems = BackupHelper.importInventoryFromCsv(old)
            assertEquals("سكر", oldItems.single().name)
            assertEquals("", oldItems.single().category)
        }

    @Test
    fun sync_payloadCarriesCategory_andOldPayloadsAreAccepted() =
        runBlocking {
            val id = newItem("لحم", "مجمدات", 4.0)
            val uuid = dao.getStockItemById(id)!!.uuid
            val sqlite1 = db.openHelper.writableDatabase
            val json = SyncPayloadConverter.rowToJson(sqlite1, "stock_items", uuid)
            assertNotNull(json)
            assertEquals("مجمدات", json!!.getString("category"))

            // جهاز ثانٍ: الإدراج بالحقل
            val db2 = newEmptyDatabase()
            val s2 = db2.openHelper.writableDatabase
            val ok = SyncPayloadConverter.jsonToRowValues(s2, "stock_items", json) as DeserializedRowResult.Success
            assertTrue(s2.insert("stock_items", 0, ok.values) > 0)
            assertEquals(
                "مجمدات",
                db2
                    .posDao()
                    .getAllIngredientsSync()
                    .single()
                    .category,
            )

            // حمولة قديمة بلا الحقل: التحديث يُبقي التصنيف المحلي
            val old =
                JSONObject(json.toString()).apply {
                    remove("category")
                    put("name", "لحم بقري")
                }
            val oldOk = SyncPayloadConverter.jsonToRowValues(s2, "stock_items", old) as DeserializedRowResult.Success
            val rowId =
                db2
                    .posDao()
                    .getAllIngredientsSync()
                    .single()
                    .id
            s2.update("stock_items", 0, oldOk.values, "id = ?", arrayOf(rowId))
            val after = db2.posDao().getAllIngredientsSync().single()
            assertEquals("لحم بقري", after.name)
            assertEquals("مجمدات", after.category)

            // حمولة قديمة بلا الحقل لصف جديد: تُدرج بـ ''
            val fresh =
                JSONObject(json.toString()).apply {
                    remove("category")
                    put("uuid", UUID.randomUUID().toString())
                    put("name", "دجاج")
                }
            val freshOk = SyncPayloadConverter.jsonToRowValues(s2, "stock_items", fresh) as DeserializedRowResult.Success
            assertTrue(s2.insert("stock_items", 0, freshOk.values) > 0)
            assertEquals(
                "",
                db2
                    .posDao()
                    .getAllIngredientsSync()
                    .first { it.name == "دجاج" }
                    .category,
            )

            // null صريح لا يكسر قيد NOT NULL
            val nul =
                JSONObject(json.toString()).apply {
                    put("category", JSONObject.NULL)
                    put("uuid", UUID.randomUUID().toString())
                    put("name", "سمك")
                }
            val nulOk = SyncPayloadConverter.jsonToRowValues(s2, "stock_items", nul) as DeserializedRowResult.Success
            assertTrue(s2.insert("stock_items", 0, nulOk.values) > 0)
            assertEquals(
                "",
                db2
                    .posDao()
                    .getAllIngredientsSync()
                    .first { it.name == "سمك" }
                    .category,
            )
        }
}

class StockCategoriesPureTest {
    @Test
    fun clean_trimsCollapsesAndDropsReservedLabels() {
        assertEquals("أ ب", StockCategories.clean("  أ   ب "))
        assertEquals("", StockCategories.clean(null))
        assertEquals("", StockCategories.clean("بدون تصنيف"))
        assertEquals("", StockCategories.clean("بدون فئة"))
        assertEquals("", StockCategories.clean("الكل"))
    }

    @Test
    fun canonical_reusesExistingSpellingIgnoringCase() {
        assertEquals("Dairy", StockCategories.canonical("dairy ", listOf("Dairy", "Meat")))
        assertEquals("Fish", StockCategories.canonical(" Fish", listOf("Dairy")))
        assertEquals("", StockCategories.canonical("", listOf("Dairy")))
    }

    @Test
    fun matches_treatsEmptyAsNoCategory() {
        assertTrue(StockCategories.matches("", ""))
        assertTrue(StockCategories.matches("Dairy", " dairy"))
        assertTrue(!StockCategories.matches("Dairy", ""))
        assertEquals("بدون تصنيف", StockCategories.label(""))
    }
}
