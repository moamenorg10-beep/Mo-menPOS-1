package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintJobStatus
import com.moamen.pos.util.PrintQueueStore
import com.moamen.pos.util.PrintRoutingStore
import com.moamen.pos.util.PrintRoutingTable
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationStore
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * الموزّع [PrintDispatcher] على طابعات شبكة وهمية (ServerSocket على loopback): بيتأكد إن البايتات بتتولّد بعد التوجيه
 * بورق المحطة، وإن الاحتياطي والطابور وإعادة الطباعة بيشتغلوا، وإن الميزة المقفولة سلوكها زي القديم بالظبط.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrintDispatcherTest {
    private lateinit var context: Context
    private val servers = mutableListOf<FakePrinter>()

    /** طابعة وهمية: بتقبل اتصالات وبتجمع كل اللي يتبعت لها (تتجمّع في [received] بالترتيب). */
    private class FakePrinter(
        port: Int = 0,
    ) {
        private val socket = ServerSocket(port)
        val port: Int = socket.localPort
        private val buffer = ByteArrayOutputStream()
        private val worker =
            thread(isDaemon = true) {
                try {
                    while (true) {
                        val client = socket.accept()
                        val data = client.getInputStream().readBytes()
                        synchronized(buffer) { buffer.write(data) }
                        client.close()
                    }
                } catch (_: java.io.IOException) {
                    // اتقفلت
                }
            }

        fun received(): ByteArray {
            // الإرسال بيخلص قبل ما الخيط يقرا، فنستنى لحظات لحد ما البايتات توصل (ثانية بالكتير)
            var waited = 0
            while (synchronized(buffer) { buffer.size() } == 0 && waited < 1000) {
                Thread.sleep(20)
                waited += 20
            }
            return synchronized(buffer) { buffer.toByteArray() }
        }

        fun close() {
            socket.close()
            worker.join(1000)
        }
    }

    private fun printer(port: Int = 0) = FakePrinter(port).also { servers += it }

    private fun closedPort(): Int = ServerSocket(0).use { it.localPort }

    private fun settingsFor(printer: FakePrinter) = PrinterSettings(connectionType = "NETWORK", networkIpAddress = "127.0.0.1", networkPort = printer.port, paperWidth = 58)

    private fun station(
        id: String,
        name: String,
        port: Int,
        paper: Int = 80,
    ) = PrintStation(id, "NETWORK", "", "", "127.0.0.1", port, paper, name)

    private fun enableStations(
        vararg extras: PrintStation,
        table: PrintRoutingTable = PrintRoutingTable(),
    ) {
        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = true))
        PrintStationStore.saveExtras(context, extras.toList())
        PrintRoutingStore.save(context, table)
    }

    /** بايت واحد بيدل على عرض الورق اللي اتولّدت بيه البايتات، علشان نثبت إن التوليد بعد التوجيه. */
    private val paperByte: (PrinterSettings) -> ByteArray = { byteArrayOf(it.paperWidth.toByte()) }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        AppSettingsManager.clearAll(context)
        val printerPrefs = context.getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
        printerPrefs.edit().clear().commit()
        File(context.filesDir, "print_queue").deleteRecursively()
    }

    @After
    fun tearDown() {
        servers.forEach { it.close() }
        servers.clear()
        AppSettingsManager.clearAll(context)
        val printerPrefs = context.getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
        printerPrefs.edit().clear().commit()
        File(context.filesDir, "print_queue").deleteRecursively()
    }

    @Test
    fun toggleOff_sendsOnceToDefault_withGlobalSettings_andNoQueueRecords(): Unit =
        runBlocking {
            val a = printer()
            val settings = settingsFor(a)
            // حتى لو في محطات وجدول محفوظين، الميزة مقفولة فمالهمش تأثير
            PrintStationStore.saveExtras(context, listOf(station("st_k", "مطبخ", closedPort())))
            PrintRoutingStore.save(context, PrintRoutingTable().withDocRoute(PrintDocType.CUSTOMER_RECEIPT, "st_k"))

            val outcome = PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settings, paperByte)

            assertTrue(outcome.result.isSuccess)
            assertNull(outcome.notice(context))
            assertArrayEquals(byteArrayOf(58), a.received())
            assertTrue(PrintQueueStore.load(context).isEmpty())
        }

    @Test
    fun toggleOn_routesDocToItsStation_andGeneratesBytesWithThatStationsPaper(): Unit =
        runBlocking {
            val a = printer()
            val b = printer()
            enableStations(
                station("st_k", "مطبخ", b.port, paper = 80),
                table = PrintRoutingTable().withDocRoute(PrintDocType.CUSTOMER_RECEIPT, "st_k"),
            )

            val outcome = PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settingsFor(a), paperByte)

            assertTrue(outcome.result.isSuccess)
            assertArrayEquals(byteArrayOf(80), b.received())
            assertEquals(0, a.received().size)
            val record = PrintQueueStore.load(context).single()
            assertEquals(PrintJobStatus.DONE, record.status)
            assertEquals("st_k", record.stationId)
        }

    @Test
    fun extraStationDown_fallsBackToDefault_regeneratesBytes_andReportsNotice(): Unit =
        runBlocking {
            val a = printer()
            enableStations(
                station("st_k", "مطبخ", closedPort(), paper = 80),
                table = PrintRoutingTable().withDocRoute(PrintDocType.KITCHEN_TICKET, "st_k"),
            )

            val outcome = PrintDispatcher.print(context, PrintDocType.KITCHEN_TICKET, settingsFor(a), paperByte)

            assertTrue(outcome.result.isSuccess)
            assertEquals(listOf("مطبخ"), outcome.fallbackStations)
            assertTrue(outcome.queuedStations.isEmpty())
            assertTrue(outcome.notice(context).orEmpty().contains("مطبخ"))
            // البايتات اتولّدت من جديد لورق الافتراضية (58) مش ورق المحطة الواقعة (80)
            assertArrayEquals(byteArrayOf(58), a.received())
            val record = PrintQueueStore.load(context).single()
            assertEquals(PrintJobStatus.DONE, record.status)
            assertTrue(record.viaFallback)
        }

    @Test
    fun fallbackOff_queuesFailedJob_andRetrySucceedsOnceStationIsBackWithOriginalBytes(): Unit =
        runBlocking {
            val a = printer()
            val kitchenPort = closedPort()
            enableStations(
                station("st_k", "مطبخ", kitchenPort, paper = 80),
                table = PrintRoutingTable(fallbackToDefault = false).withDocRoute(PrintDocType.KITCHEN_TICKET, "st_k"),
            )
            val settings = settingsFor(a)

            val outcome = PrintDispatcher.print(context, PrintDocType.KITCHEN_TICKET, settings, paperByte)

            assertTrue(outcome.result.isFailure)
            assertEquals(listOf("مطبخ"), outcome.queuedStations)
            assertTrue(outcome.notice(context).orEmpty().contains("مطبخ"))
            assertEquals(0, a.received().size) // مفيش احتياطي
            val queued = PrintQueueStore.load(context).single()
            assertEquals(PrintJobStatus.FAILED, queued.status)
            assertArrayEquals(byteArrayOf(80), PrintQueueStore.readBytes(context, queued.id))

            // لسه واقعة: الإعادة بتفشل وبتفضل في الطابور
            assertTrue(PrintDispatcher.retry(context, settings, queued.id).isFailure)
            assertEquals(PrintJobStatus.FAILED, PrintQueueStore.load(context).single().status)

            // المحطة رجعت
            val kitchen = printer(kitchenPort)
            assertTrue(PrintDispatcher.retry(context, settings, queued.id).isSuccess)
            assertArrayEquals(byteArrayOf(80), kitchen.received())
            assertEquals(PrintJobStatus.DONE, PrintQueueStore.load(context).single().status)
            assertNull(PrintQueueStore.readBytes(context, queued.id))
            // مستند اتطبع مش بيتعاد
            assertTrue(PrintDispatcher.retry(context, settings, queued.id).isFailure)
        }

    @Test
    fun defaultStationDown_queuesEvenWithFallbackEnabled(): Unit =
        runBlocking {
            enableStations()
            val settings = PrinterSettings(connectionType = "NETWORK", networkIpAddress = "127.0.0.1", networkPort = closedPort(), paperWidth = 58)

            val outcome = PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settings, paperByte)

            assertTrue(outcome.result.isFailure)
            assertEquals(listOf(""), outcome.queuedStations)
            assertEquals(PrintJobStatus.FAILED, PrintQueueStore.load(context).single().status)
        }

    @Test
    fun printerNotChosenYet_isConfigurationError_notQueued(): Unit =
        runBlocking {
            enableStations()
            val outcome = PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, PrinterSettings(connectionType = "NONE"), paperByte)
            assertTrue(outcome.result.isFailure)
            assertTrue(outcome.queuedStations.isEmpty())
            assertTrue(PrintQueueStore.load(context).isEmpty())
        }

    @Test
    fun retry_whenStationWasDeleted_failsWithoutTouchingTheQueuedJob(): Unit =
        runBlocking {
            val a = printer()
            val settings = settingsFor(a)
            enableStations(
                station("st_k", "مطبخ", closedPort()),
                table = PrintRoutingTable(fallbackToDefault = false).withDocRoute(PrintDocType.KITCHEN_TICKET, "st_k"),
            )
            PrintDispatcher.print(context, PrintDocType.KITCHEN_TICKET, settings, paperByte)
            val queued = PrintQueueStore.load(context).single()

            PrintStationStore.saveExtras(context, emptyList())

            assertTrue(PrintDispatcher.retry(context, settings, queued.id).isFailure)
            assertEquals(PrintJobStatus.FAILED, PrintQueueStore.load(context).single().status)
            assertNotNull(PrintQueueStore.readBytes(context, queued.id))
        }

    private data class Item(
        val name: String,
        val category: Long?,
    )

    @Test
    fun kitchen_splitsAcrossStationsByCategory_eachPartWithItsOwnTitle(): Unit =
        runBlocking {
            val a = printer()
            val b = printer()
            enableStations(
                station("st_b", "بار", b.port, paper = 58),
                table = PrintRoutingTable().withCategoryRoute(5L, "st_b"),
            )
            val items = listOf(Item("برجر", 1L), Item("شاي", 5L), Item("قهوة", 5L))

            val outcome =
                PrintDispatcher.printKitchen(context, settingsFor(a), items, { it.category }) { _, part, title ->
                    "$title|${part.joinToString(",") { it.name }}".toByteArray()
                }

            assertTrue(outcome.result.isSuccess)
            assertEquals("بار|شاي,قهوة", String(b.received()))
            val defaultTitle = context.getString(R.string.printer_station_default_short)
            assertEquals("$defaultTitle|برجر", String(a.received()))
        }

    @Test
    fun kitchen_oneStationOnly_hasNoSectionTitle_andOneBytesJob(): Unit =
        runBlocking {
            val a = printer()
            enableStations()
            val items = listOf(Item("برجر", 1L), Item("شاي", 5L))

            val outcome =
                PrintDispatcher.printKitchen(context, settingsFor(a), items, { it.category }) { _, part, title ->
                    "$title|${part.size}".toByteArray()
                }

            assertTrue(outcome.result.isSuccess)
            assertEquals("|2", String(a.received()))
            assertEquals(1, PrintQueueStore.load(context).size)
        }

    @Test
    fun kitchen_onePartFails_othersStillPrint_andFailureIsReported(): Unit =
        runBlocking {
            val a = printer()
            enableStations(
                station("st_b", "بار", closedPort(), paper = 58),
                table = PrintRoutingTable(fallbackToDefault = false).withCategoryRoute(5L, "st_b"),
            )
            val items = listOf(Item("برجر", 1L), Item("شاي", 5L))

            val outcome =
                PrintDispatcher.printKitchen(context, settingsFor(a), items, { it.category }) { _, part, title ->
                    "$title|${part.joinToString(",") { it.name }}".toByteArray()
                }

            assertTrue(outcome.result.isFailure)
            assertEquals(listOf("بار"), outcome.queuedStations)
            assertTrue(String(a.received()).endsWith("|برجر"))
            assertFalse(PrintQueueStore.load(context).none { it.status == PrintJobStatus.FAILED })
        }

    @Test
    fun cashDrawer_isDisabledForExtraStationBytes_butKeptForDefault(): Unit =
        runBlocking {
            val a = printer()
            val b = printer()
            enableStations(
                station("st_k", "مطبخ", b.port),
                table = PrintRoutingTable().withDocRoute(PrintDocType.REPORT, "st_k"),
            )
            val settings = settingsFor(a).copy(openCashDrawer = true)
            val drawerByte: (PrinterSettings) -> ByteArray = { byteArrayOf(if (it.openCashDrawer) 1 else 0) }

            PrintDispatcher.print(context, PrintDocType.REPORT, settings, drawerByte)
            PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settings, drawerByte)

            assertArrayEquals(byteArrayOf(0), b.received())
            assertArrayEquals(byteArrayOf(1), a.received())
        }
}
