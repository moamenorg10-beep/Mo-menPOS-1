package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintJobRecord
import com.moamen.pos.util.PrintJobStatus
import com.moamen.pos.util.PrintQueueRules
import com.moamen.pos.util.PrintQueueStore
import com.moamen.pos.util.PrintRoutingStore
import com.moamen.pos.util.PrintRoutingTable
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** تخزين جدول التوجيه وطابور الطباعة في إعدادات الجهاز وملفات التطبيق (يحتاج SharedPreferences وfilesDir فعلياً). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrintRoutingAndQueueStoreTest {
    private lateinit var context: Context

    private fun reset() {
        val printerPrefs = context.getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
        printerPrefs.edit().clear().commit()
        File(context.filesDir, "print_queue").deleteRecursively()
    }

    private fun job(
        id: String,
        status: PrintJobStatus = PrintJobStatus.FAILED,
    ) = PrintJobRecord(id, PrintDocType.KITCHEN_TICKET, "st_k", "مطبخ", 1_000L, status, error = "connection refused")

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        reset()
    }

    @After
    fun tearDown() = reset()

    @Test
    fun routing_defaultsToEmptyTable_withFallbackOn() {
        assertEquals(PrintRoutingTable(), PrintRoutingStore.load(context))
        assertTrue(PrintRoutingStore.load(context).fallbackToDefault)
    }

    @Test
    fun routing_roundTrips() {
        val table =
            PrintRoutingTable(
                docRoutes = mapOf(PrintDocType.KITCHEN_TICKET to "st_k", PrintDocType.REPORT to "st_b"),
                categoryRoutes = mapOf(5L to "st_b", 9L to "default"),
                fallbackToDefault = false,
            )
        PrintRoutingStore.save(context, table)
        assertEquals(table, PrintRoutingStore.load(context))
    }

    @Test
    fun routing_decode_ignoresTrashAndSurvivesCorruptJson() {
        val messy =
            """{"docs":{"KITCHEN_TICKET":"st_k","NOPE":"st_x","REPORT":"default","BARCODE_LABEL":""},""" +
                """"categories":{"5":"st_b","abc":"st_y","6":""}}"""
        val table = PrintRoutingStore.decode(messy)
        assertEquals(mapOf(PrintDocType.KITCHEN_TICKET to "st_k"), table.docRoutes)
        assertEquals(mapOf(5L to "st_b"), table.categoryRoutes)
        assertTrue(table.fallbackToDefault)
        assertEquals(PrintRoutingTable(), PrintRoutingStore.decode("{not json"))
        assertEquals(PrintRoutingTable(), PrintRoutingStore.decode(null))
    }

    @Test
    fun queue_failedJob_keepsBytes_untilDiscarded() {
        val bytes = byteArrayOf(1, 2, 3, 0x1B, 0x40)
        PrintQueueStore.addFailed(context, job("j_a"), bytes)
        assertEquals(listOf("j_a"), PrintQueueStore.load(context).map { it.id })
        assertArrayEquals(bytes, PrintQueueStore.readBytes(context, "j_a"))

        PrintQueueStore.remove(context, "j_a")
        assertTrue(PrintQueueStore.load(context).isEmpty())
        assertNull(PrintQueueStore.readBytes(context, "j_a"))
    }

    @Test
    fun queue_markDone_deletesBytes_keepsHistory_andMarkFailedUpdatesError() {
        PrintQueueStore.addFailed(context, job("j_a"), byteArrayOf(9))
        PrintQueueStore.markFailed(context, "j_a", "timeout")
        assertEquals("timeout", PrintQueueStore.load(context).single().error)

        PrintQueueStore.markDone(context, "j_a")
        val record = PrintQueueStore.load(context).single()
        assertEquals(PrintJobStatus.DONE, record.status)
        assertEquals("", record.error)
        assertNull(PrintQueueStore.readBytes(context, "j_a"))
    }

    @Test
    fun queue_newestFirst_andTrimmedToLimits_withBytesCleanedUp() {
        repeat(PrintQueueRules.MAX_FAILED + 2) { PrintQueueStore.addFailed(context, job("j_f$it"), byteArrayOf(it.toByte())) }
        val loaded = PrintQueueStore.load(context)
        assertEquals(PrintQueueRules.MAX_FAILED, loaded.size)
        assertEquals("j_f${PrintQueueRules.MAX_FAILED + 1}", loaded.first().id) // الأحدث أولاً
        // أقدم اتنين اتحذفوا هم وبايتاتهم
        assertNull(PrintQueueStore.readBytes(context, "j_f0"))
        assertNull(PrintQueueStore.readBytes(context, "j_f1"))
        assertEquals(PrintQueueRules.MAX_FAILED, File(context.filesDir, "print_queue").listFiles().orEmpty().size)

        repeat(PrintQueueRules.MAX_DONE + 3) { PrintQueueStore.addDone(context, job("j_d$it", PrintJobStatus.DONE)) }
        assertEquals(PrintQueueRules.MAX_DONE, PrintQueueStore.load(context).count { it.status == PrintJobStatus.DONE })
    }

    @Test
    fun queue_decode_dropsUnsafeIdsAndUnknownValues_andReadBytesRejectsTraversal() {
        val json =
            """[{"id":"../x","docType":"REPORT","status":"FAILED"},""" +
                """{"id":"j_ok","docType":"NOPE","status":"FAILED"},""" +
                """{"id":"j_ok2","docType":"REPORT","status":"WEIRD"},""" +
                """{"id":"j_good","docType":"REPORT","status":"FAILED","stationName":"بار","createdAt":5}]"""
        val records = PrintQueueStore.decode(json)
        assertEquals(listOf("j_good"), records.map { it.id })
        assertEquals("بار", records.single().stationName)
        assertTrue(PrintQueueStore.decode("[broken").isEmpty())
        assertNull(PrintQueueStore.readBytes(context, "../evil"))
        assertFalse(PrintQueueStore.newJobId().isBlank())
        assertTrue(PrintQueueRules.isSafeId(PrintQueueStore.newJobId()))
    }
}
