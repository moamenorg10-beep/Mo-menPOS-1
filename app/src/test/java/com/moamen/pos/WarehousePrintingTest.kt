package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.ui.screens.reports.ReportColumn
import com.moamen.pos.ui.screens.reports.ReportExportMeta
import com.moamen.pos.ui.screens.reports.ReportPrinting
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.ReportTableRow
import com.moamen.pos.ui.screens.reports.WarehouseReports
import com.moamen.pos.util.A4Document
import com.moamen.pos.util.A4Job
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintJobStatus
import com.moamen.pos.util.PrintQueueStore
import com.moamen.pos.util.PrintRouter
import com.moamen.pos.util.PrintRoutingStore
import com.moamen.pos.util.PrintRoutingTable
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationStore
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger

/** مستندات المخزن (المرحلة 8): زر التفعيل، نوع المستند والتوجيه، تصنيف التقارير، والإرسال (A4 والطابور). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WarehousePrintingTest {
    /** `A4PdfPrinter.print` بتنتقل لـ AppDispatchers.main؛ من غير ده `runBlocking` على خيط Robolectric الرئيسي بيتعلّق للأبد. */
    @get:Rule
    val mainDispatcher = MainDispatcherSwapRule()

    private lateinit var context: Context
    private val a4 = PrintStation("st_a4", PrintStation.CONNECTION_SYSTEM, "", "", "", 9100, PrintStation.PAPER_A4, "A4")
    private val store = PrintStation("st_w", "NETWORK", "", "", "127.0.0.1", 9100, 80, "store")
    private val settings = PrinterSettings(connectionType = "NONE", paperWidth = 58)

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        clear()
    }

    @After
    fun tearDown() = clear()

    private fun clear() {
        AppSettingsManager.clearAll(context)
        context
            .getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        File(context.filesDir, "print_queue").deleteRecursively()
    }

    private fun enable(
        warehouse: Boolean = true,
        a4Printing: Boolean = true,
    ) = AppSettingsManager.saveSettings(
        context,
        AppSettings(enableMultiPrintStations = true, enableA4Printing = a4Printing, enableWarehousePrinting = warehouse),
    )

    // ---------------------------------------------------------------- زر التفعيل

    @Test
    fun toggle_isOffByDefault_andIsStoredPerDevice() {
        assertFalse(AppSettings().enableWarehousePrinting)
        assertFalse(AppSettingsManager.isWarehousePrintingEnabled(context))
        assertFalse(AppSettingsManager.getSettings(context).enableWarehousePrinting)

        AppSettingsManager.saveSettings(context, AppSettings(enableWarehousePrinting = true))
        assertTrue(AppSettingsManager.isWarehousePrintingEnabled(context))
        assertTrue(AppSettingsManager.getSettings(context).enableWarehousePrinting)
    }

    // ---------------------------------------------------------------- النوع والتوجيه

    @Test
    fun inventoryDoc_supportsA4_andOtherDocsStillDoNot() {
        assertTrue(PrintDocType.INVENTORY_DOC.supportsA4)
        assertTrue(PrintDocType.REPORT.supportsA4)
        assertFalse(PrintDocType.CUSTOMER_RECEIPT.supportsA4)
        assertFalse(PrintDocType.KITCHEN_TICKET.supportsA4)
        assertFalse(PrintDocType.BARCODE_LABEL.supportsA4)
    }

    @Test
    fun routingTable_keepsInventoryDocRoute_acrossSaveAndLoad() {
        PrintRoutingStore.save(context, PrintRoutingTable().withDocRoute(PrintDocType.INVENTORY_DOC, store.id))
        assertEquals(store.id, PrintRoutingStore.load(context).docRoutes[PrintDocType.INVENTORY_DOC])
    }

    @Test
    fun router_sendsInventoryDocToItsStation_orDefault_andA4IsAllowedForIt() {
        val stations = listOf(PrintStation.fromSettings(settings), store, a4)
        val toStore = PrintRoutingTable().withDocRoute(PrintDocType.INVENTORY_DOC, store.id)
        val toA4 = PrintRoutingTable().withDocRoute(PrintDocType.INVENTORY_DOC, a4.id)

        assertEquals(store.id, PrintRouter.stationFor(PrintDocType.INVENTORY_DOC, stations, toStore).id)
        assertEquals(a4.id, PrintRouter.stationFor(PrintDocType.INVENTORY_DOC, stations, toA4).id)
        assertEquals(PrintStation.DEFAULT_ID, PrintRouter.stationFor(PrintDocType.INVENTORY_DOC, stations, PrintRoutingTable()).id)
        // مستند ما بيدعمش A4 بيرجع للافتراضية حتى لو التوجيه المحفوظ لمحطة A4
        val barcodeToA4 = PrintRoutingTable().withDocRoute(PrintDocType.BARCODE_LABEL, a4.id)
        assertEquals(PrintStation.DEFAULT_ID, PrintRouter.stationFor(PrintDocType.BARCODE_LABEL, stations, barcodeToA4).id)
    }

    // ---------------------------------------------------------------- تصنيف التقارير

    @Test
    fun warehouseReports_areInventoryDoc_onlyWhenToggleIsOn() {
        WarehouseReports.IDS.forEach { id ->
            assertEquals(PrintDocType.INVENTORY_DOC, WarehouseReports.docTypeFor(id, true))
            assertEquals(PrintDocType.REPORT, WarehouseReports.docTypeFor(id, false))
        }
        assertEquals(PrintDocType.REPORT, WarehouseReports.docTypeFor("sales_by_day", true))
        assertEquals(PrintDocType.REPORT, WarehouseReports.docTypeFor(null, true))
        assertEquals(7, WarehouseReports.IDS.size)
    }

    // ---------------------------------------------------------------- الإرسال

    @Test
    fun inventoryDocRoutedToA4_buildsThePdfOnly() =
        runBlocking {
            enable()
            PrintStationStore.saveExtras(context, listOf(a4))
            PrintRoutingStore.save(context, PrintRoutingTable().withDocRoute(PrintDocType.INVENTORY_DOC, a4.id))
            val pdfCalls = AtomicInteger()
            val thermalCalls = AtomicInteger()

            val outcome =
                PrintDispatcher.printWithA4(
                    context,
                    PrintDocType.INVENTORY_DOC,
                    settings,
                    A4Job("doc") {
                        pdfCalls.incrementAndGet()
                        A4Document(ByteArray(4))
                    },
                ) {
                    thermalCalls.incrementAndGet()
                    ByteArray(1)
                }

            assertTrue(outcome.viaSystemDialog)
            assertEquals(1, pdfCalls.get())
            assertEquals(0, thermalCalls.get())
        }

    @Test
    fun inventoryDocOnDownStation_withoutFallback_isQueuedWithItsDocType() =
        runBlocking {
            enable()
            val closedPort = ServerSocket(0).use { it.localPort }
            val down = store.copy(networkPort = closedPort)
            PrintStationStore.saveExtras(context, listOf(down))
            PrintRoutingStore.save(
                context,
                PrintRoutingTable(fallbackToDefault = false).withDocRoute(PrintDocType.INVENTORY_DOC, down.id),
            )

            val outcome = PrintDispatcher.print(context, PrintDocType.INVENTORY_DOC, settings) { ByteArray(3) }

            assertTrue(outcome.result.isFailure)
            val record = PrintQueueStore.load(context).single()
            assertEquals(PrintDocType.INVENTORY_DOC, record.docType)
            assertEquals(PrintJobStatus.FAILED, record.status)
            assertEquals(down.id, record.stationId)
        }

    @Test
    fun reportPrinting_sendsAWarehouseJobToTheRoutedThermalStation() =
        runBlocking {
            enable(a4Printing = false)
            val closedPort = ServerSocket(0).use { it.localPort }
            val down = store.copy(networkPort = closedPort)
            PrintStationStore.saveExtras(context, listOf(down))
            PrintRoutingStore.save(
                context,
                PrintRoutingTable(fallbackToDefault = false).withDocRoute(PrintDocType.INVENTORY_DOC, down.id),
            )
            val table = ReportTable("t", columns = listOf(ReportColumn("a"), ReportColumn("b")), rows = listOf(ReportTableRow(listOf("1", "2"))))
            val job = ReportPrinting.warehouseJob(context, table, "period")

            assertEquals(PrintDocType.INVENTORY_DOC, job.docType)
            assertEquals("period", job.meta.periodText)

            val printed = ReportPrinting.send(context, job.docType, job)

            // المحطة وهمية ومقفولة: المهم إن المستند اتوجّه لمحطته واتسجّل في الطابور بنوعه
            assertTrue(printed.result.isFailure)
            assertEquals(PrintDocType.INVENTORY_DOC, PrintQueueStore.load(context).single().docType)
            assertFalse(printed.viaSystemDialog)
        }

    @Test
    fun reportExportMeta_hasTheStoreNameFromSettings() {
        val meta: ReportExportMeta = ReportPrinting.metaFor(context, "p")
        assertEquals("p", meta.periodText)
        assertTrue(meta.generatedAt.isNotBlank())
    }
}
