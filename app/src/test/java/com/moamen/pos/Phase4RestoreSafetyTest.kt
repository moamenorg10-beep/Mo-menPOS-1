package com.moamen.pos

import com.moamen.pos.data.DatabaseIntegrity
import com.moamen.pos.util.PreRestoreBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** المرحلة 4.4: فحص السلامة بعد الاستعادة ونسخة ما قبل الاستعادة. */
class Phase4RestoreSafetyTest : StockTestBase() {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun healthyDatabase_hasNoProblems() {
        assertTrue(DatabaseIntegrity.problems(db.openHelper.readableDatabase).isEmpty())
    }

    @Test
    fun orphanRow_isReportedByForeignKeyCheck() {
        val sqlite = db.openHelper.writableDatabase
        // اليتيم لا يُقبل مع تفعيل المفاتيح الأجنبية؛ نعطّلها لحظياً لمحاكاة ملف استعادة تالف
        sqlite.execSQL("PRAGMA foreign_keys = OFF")
        try {
            sqlite.execSQL(
                "INSERT INTO order_item_ingredients (orderItemId, stockItemId, quantityPerUnit, uuid) " +
                    "VALUES (999999, 888888, 1, 'orphan-1')",
            )
            val problems = DatabaseIntegrity.problems(sqlite)
            assertTrue("المتوقع foreign_key_check: $problems", problems.any { it.startsWith("foreign_key_check: order_item_ingredients") })
        } finally {
            sqlite.execSQL("PRAGMA foreign_keys = ON")
        }
    }

    @Test
    fun preRestoreBackup_keepsOnlyTheLastThree_andLeavesNoTempFiles() {
        val dir = File(tmp.root, PreRestoreBackup.DIR_NAME)
        val base = 1_800_000_000_000L
        repeat(5) { PreRestoreBackup.save(dir, "{\"n\":$it}", base + it * 1_000L) }
        val names = dir.listFiles()!!.map { it.name }.sorted()
        assertEquals(PreRestoreBackup.KEEP, names.size)
        assertTrue(names.none { it.endsWith(".tmp") })
        // الأحدث محفوظ والأقدم محذوف
        assertEquals("{\"n\":4}", File(dir, names.last()).readText())
        assertFalse(names.any { File(dir, it).readText() == "{\"n\":0}" })
    }
}
