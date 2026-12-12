package com.moamen.pos

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.MIGRATION_1_2
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * ترحيل النسخة 1 إلى 2 (عمود `products.scalePlu` وفهرسه): يُبنى مخطط النسخة 1 الحقيقي من أوامر `createSql`
 * في `1.json` المجمَّد، ثم تفتحه Room بالترحيل؛ فإن لم يطابق المخطط بعد الترحيل ما تتوقعه رمت خطأ
 * «Migration didn't properly handle».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration1To2Test {
    private lateinit var context: Context
    private val dbName = "migration_1_2_test.db"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun frozenV1(): JSONObject {
        val file = File("schemas/com.moamen.pos.data.AppDatabase/1.json")
        return JSONObject(file.readText(Charsets.UTF_8)).getJSONObject("database")
    }

    private fun createVersion1Database(): File {
        val database = frozenV1()
        val entities = database.getJSONArray("entities")
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                raw.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices")
                for (j in 0 until (indices?.length() ?: 0)) {
                    raw.execSQL(indices!!.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            raw.version = 1
        }
        return file
    }

    private fun namesOf(
        sqlite: androidx.sqlite.db.SupportSQLiteDatabase,
        pragma: String,
    ): List<String> {
        val names = mutableListOf<String>()
        sqlite.query(pragma).use { while (it.moveToNext()) names += it.getString(it.getColumnIndexOrThrow("name")) }
        return names
    }

    @Test
    fun theFrozenVersionOneSchemaMigratesToTheCurrentOneWithoutLosingTheTable() {
        createVersion1Database()
        val db =
            Room
                .databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(MIGRATION_1_2)
                .allowMainThreadQueries()
                .build()
        try {
            val sqlite = db.openHelper.writableDatabase
            val columns = namesOf(sqlite, "PRAGMA table_info(products)")
            assertTrue(columns.joinToString(), "scalePlu" in columns)
            val indices = namesOf(sqlite, "PRAGMA index_list(products)")
            assertTrue(indices.joinToString(), "index_products_scalePlu" in indices)
            assertEquals(2, sqlite.version)
        } finally {
            db.close()
        }
    }
}
