package com.moamen.pos

import com.moamen.pos.sync.BatchFile
import com.moamen.pos.sync.RemoteFileInfo
import com.moamen.pos.sync.SyncCleanupPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

/** قواعد التنظيف والاستحقاق كدوال نقية (المرحلة 7)، بلا Robolectric لأنها لا تلمس Android ولا JSON. */
class SyncCleanupPolicyTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day
    private val old = now - 31 * day
    private val recent = now - 1 * day

    private fun batch(
        id: String,
        device: String,
        no: Long,
        created: Long,
    ) = BatchFile(id, device, no, created)

    private fun snap(
        id: String,
        created: Long,
    ) = RemoteFileInfo(id, "snap", 1L, created)

    @Test
    fun deletesOnlyBatchesCoveredBySnapshotAndOlderThanRetention() {
        val batches =
            listOf(
                batch("a1", "devA", 1, old), // مغطّاة وقديمة: تُحذف
                batch("a3", "devA", 3, old), // مغطّاة (الحد 3) وقديمة: تُحذف
                batch("a4", "devA", 4, old), // أحدث من الحد: تبقى
                batch("a2r", "devA", 2, recent), // مغطّاة لكنها حديثة: تبقى
                batch("b1", "devB", 1, old), // جهاز ليس في الخريطة: يبقى
            )

        val plan = SyncCleanupPolicy.plan(batches, listOf(snap("s1", now - 2 * day)), mapOf("devA" to 3L), now)

        assertEquals(listOf("a1", "a3"), plan.batchFileIds)
        assertEquals(emptyList<String>(), plan.snapshotFileIds)
    }

    @Test
    fun batchExactlyAtRetentionCutoff_isKept_justOlderIsDeleted() {
        val cutoff = now - SyncCleanupPolicy.BATCH_RETENTION_MS
        val batches = listOf(batch("edge", "devA", 1, cutoff), batch("older", "devA", 2, cutoff - 1))

        val plan = SyncCleanupPolicy.plan(batches, listOf(snap("s", 1)), mapOf("devA" to 2L), now)

        assertEquals(listOf("older"), plan.batchFileIds)
    }

    @Test
    fun keepsOnlyNewestSnapshot() {
        val snapshots = listOf(snap("s1", 1), snap("s3", 3), snap("s2", 2))

        val plan = SyncCleanupPolicy.plan(emptyList(), snapshots, mapOf("devA" to 0L), now)

        assertEquals(listOf("s1", "s2"), plan.snapshotFileIds)
    }

    @Test
    fun withoutSnapshot_nothingIsDeleted() {
        val plan = SyncCleanupPolicy.plan(listOf(batch("a1", "devA", 1, old)), emptyList(), null, now)

        assertEquals(emptyList<String>(), plan.batchFileIds)
        assertEquals(emptyList<String>(), plan.snapshotFileIds)
    }

    @Test
    fun unreadableNewestSnapshot_meansNoCoverage_soSnapshotsAreKeptToo() {
        val plan =
            SyncCleanupPolicy.plan(
                listOf(batch("a1", "devA", 1, old)),
                listOf(snap("s1", 1), snap("s2", 2)),
                null,
                now,
            )

        assertEquals(emptyList<String>(), plan.batchFileIds)
        assertEquals(emptyList<String>(), plan.snapshotFileIds)
    }

    @Test
    fun batchesAfter_countsOnlyStrictlyNewerBatches() {
        val batches = listOf(batch("1", "d", 1, 100), batch("2", "d", 2, 200), batch("3", "d", 3, 300))

        assertEquals(2, SyncCleanupPolicy.batchesAfter(batches, 100))
        assertEquals(0, SyncCleanupPolicy.batchesAfter(batches, 300))
    }
}
