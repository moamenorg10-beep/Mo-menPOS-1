package com.moamen.pos

import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintJobRecord
import com.moamen.pos.util.PrintJobStatus
import com.moamen.pos.util.PrintQueueRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** قواعد تقليم طابور الطباعة ومعرّف الملف الآمن (نقية بدون Android). */
class PrintQueueRulesTest {
    private fun job(
        id: String,
        status: PrintJobStatus,
    ) = PrintJobRecord(id, PrintDocType.KITCHEN_TICKET, "st_k", "مطبخ", 0L, status)

    @Test
    fun trim_keepsNewestFailedAndNewestDone_dropsTheRest() {
        val failed = (1..PrintQueueRules.MAX_FAILED + 3).map { job("f$it", PrintJobStatus.FAILED) }
        val done = (1..PrintQueueRules.MAX_DONE + 5).map { job("d$it", PrintJobStatus.DONE) }
        // الأحدث أولاً: بيتخلط الاتنين
        val all = failed.zip(done + failed.map { it.copy(status = PrintJobStatus.DONE, id = "x" + it.id) }).flatMap { listOf(it.first, it.second) }
        val trimmed = PrintQueueRules.trim(all)
        assertEquals(PrintQueueRules.MAX_FAILED, trimmed.kept.count { it.status == PrintJobStatus.FAILED })
        assertEquals(PrintQueueRules.MAX_DONE, trimmed.kept.count { it.status == PrintJobStatus.DONE })
        assertEquals(all.size, trimmed.kept.size + trimmed.dropped.size)
        // المحذوف أقدم من المحتفَظ بيه جوه نفس الحالة
        val keptFailedIds = trimmed.kept.filter { it.status == PrintJobStatus.FAILED }.map { it.id }
        assertEquals(failed.take(PrintQueueRules.MAX_FAILED).map { it.id }, keptFailedIds)
    }

    @Test
    fun trim_underLimits_dropsNothing_andKeepsOrder() {
        val all = listOf(job("a", PrintJobStatus.DONE), job("b", PrintJobStatus.FAILED), job("c", PrintJobStatus.DONE))
        val trimmed = PrintQueueRules.trim(all)
        assertEquals(all, trimmed.kept)
        assertTrue(trimmed.dropped.isEmpty())
    }

    @Test
    fun isSafeId_acceptsGeneratedIds_rejectsPathTricks() {
        assertTrue(PrintQueueRules.isSafeId("j_0123456789ab"))
        assertFalse(PrintQueueRules.isSafeId(""))
        assertFalse(PrintQueueRules.isSafeId("../evil"))
        assertFalse(PrintQueueRules.isSafeId("a/b"))
        assertFalse(PrintQueueRules.isSafeId("a.bin"))
        assertFalse(PrintQueueRules.isSafeId("x".repeat(41)))
        assertFalse(PrintQueueRules.isSafeId("مطبخ"))
    }
}
