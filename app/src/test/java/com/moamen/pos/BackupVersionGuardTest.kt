package com.moamen.pos

import com.moamen.pos.util.BackupHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupVersionGuardTest {
    private fun rejected(
        json: String,
        requireAllSections: Boolean = false,
    ): IllegalArgumentException? =
        runCatching { BackupHelper.parseFullBackupJson(json, requireAllSections) }
            .exceptionOrNull() as? IllegalArgumentException

    @Test
    fun formatStartsAtVersion1_andOnlyThatVersionIsAccepted() {
        assertEquals(1, BackupHelper.FORMAT_VERSION)
        assertEquals(1, BackupHelper.MIN_SUPPORTED_FORMAT_VERSION)
        val parsed = BackupHelper.parseFullBackupJson("""{"version":1,"orders":[],"orderItems":[]}""")
        assertEquals(1, parsed.version)
    }

    @Test
    fun anyOtherVersionIsRejected() {
        for (v in listOf(0, 2, 21, 25)) {
            val failure = rejected("""{"version":$v,"orders":[],"orderItems":[]}""")
            assertTrue("ملف v$v يجب أن يُرفض", failure != null)
            assertTrue(failure!!.message!!.contains("v$v"))
        }
    }

    @Test
    fun backupWithoutVersionIsRejected() {
        assertTrue(rejected("""{"orders":[]}""") != null)
    }

    @Test
    fun currentVersionMissingSectionIsRejectedWhenAllSectionsRequired() {
        val json = BackupHelper.createFullBackupJson(BackupHelper.FullBackupData())
        val withoutSection =
            org.json
                .JSONObject(json)
                .apply { remove("variantRecipes") }
                .toString()

        val failure = rejected(withoutSection, requireAllSections = true)
        assertTrue("قسم ناقص يجب أن يُرفض", failure != null)
        assertTrue(failure!!.message!!.contains("variantRecipes"))
    }

    @Test
    fun everySectionIsRequired_includingPurchaseReturnsAndAudit() {
        val json = BackupHelper.createFullBackupJson(BackupHelper.FullBackupData())
        for (section in listOf("purchaseReturnTransactions", "purchaseReturnItems", "auditLog")) {
            val without =
                org.json
                    .JSONObject(json)
                    .apply { remove(section) }
                    .toString()
            val failure = rejected(without, requireAllSections = true)
            assertTrue("غياب $section يجب أن يُرفض", failure != null)
            assertTrue(failure!!.message!!.contains(section))
        }
    }

    @Test
    fun completeCurrentVersionBackupIsAccepted() {
        val json = BackupHelper.createFullBackupJson(BackupHelper.FullBackupData())
        val parsed = BackupHelper.parseFullBackupJson(json, requireAllSections = true)
        assertEquals(BackupHelper.FORMAT_VERSION, parsed.version)
    }
}
