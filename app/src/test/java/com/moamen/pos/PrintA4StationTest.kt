package com.moamen.pos

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.ui.screens.reports.ReportColumn
import com.moamen.pos.ui.screens.reports.ReportExportMeta
import com.moamen.pos.ui.screens.reports.ReportExporter
import com.moamen.pos.ui.screens.reports.ReportRenderer
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.ReportTableRow
import com.moamen.pos.ui.screens.reports.ReportThermalLayout
import com.moamen.pos.util.A4Document
import com.moamen.pos.util.A4Job
import com.moamen.pos.util.A4PdfPrinter
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintQueueStore
import com.moamen.pos.util.PrintRouter
import com.moamen.pos.util.PrintRoutingStore
import com.moamen.pos.util.PrintRoutingTable
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules
import com.moamen.pos.util.PrintStationRules.Problem
import com.moamen.pos.util.PrintStationStore
import com.moamen.pos.util.PrintTemplate
import com.moamen.pos.util.PrintTemplates
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger

/**
 * المرحلة 7 (A4 وقوالب الحجم): محطة طابعة النظام، اختيار القالب حسب الحجم، قواعد التوجيه والتحقق والتخزين،
 * وزر «الطباعة على A4»، ومسار الإرسال لنافذة طباعة النظام، وقاعدة العرض الآمن للتقارير العريضة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrintA4StationTest {
    /** `A4PdfPrinter.print` بتنتقل لـ AppDispatchers.main؛ من غير ده `runBlocking` على خيط Robolectric الرئيسي بيتعلّق للأبد. */
    @get:Rule
    val mainDispatcher = MainDispatcherSwapRule()

    private lateinit var context: Context

    private val default = PrintStation(PrintStation.DEFAULT_ID, "NETWORK", "", "", "192.168.1.50", 9100, 58)
    private val kitchen = PrintStation("st_k", "NETWORK", "", "", "192.168.1.60", 9100, 80, "مطبخ")
    private val a4 = PrintStation("st_a4", PrintStation.CONNECTION_SYSTEM, "", "", "", 9100, PrintStation.PAPER_A4, "مكتب A4")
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
        multi: Boolean = true,
        a4Printing: Boolean = true,
    ) {
        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = multi, enableA4Printing = a4Printing))
    }

    // ---------------------------------------------------------------- القالب حسب الحجم

    @Test
    fun a4Station_isA4_andTakesTheFullTemplate() {
        assertTrue(a4.isA4)
        assertEquals(PrintTemplate.FULL, a4.template)
        assertEquals(PrintTemplate.FULL, PrintTemplates.forPaperWidth(PrintStation.PAPER_A4))
    }

    @Test
    fun thermalStations_takeTheCompactTemplate_andAreNotA4() {
        listOf(default, kitchen).forEach {
            assertFalse(it.isA4)
            assertEquals(PrintTemplate.COMPACT, it.template)
        }
        assertEquals(PrintTemplate.COMPACT, PrintTemplates.forPaperWidth(58))
        assertEquals(PrintTemplate.COMPACT, PrintTemplates.forPaperWidth(80))
    }

    @Test
    fun systemConnectionWithoutA4Paper_isNotAnA4Station() {
        assertFalse(a4.copy(paperWidth = 80).isA4)
    }

    @Test
    fun wideRule_58fitsThreeColumns_80fitsFour_andMatchesTheReportLayout() {
        assertEquals(3, PrintTemplates.thermalColumnCapacity(384))
        assertEquals(4, PrintTemplates.thermalColumnCapacity(576))
        assertFalse(PrintTemplates.isWideForThermal(3, 384))
        assertTrue(PrintTemplates.isWideForThermal(4, 384))
        assertFalse(PrintTemplates.isWideForThermal(4, 576))
        assertTrue(PrintTemplates.isWideForThermal(5, 576))
        // نفس قاعدة شكل الجدول الحراري اللي كانت قبل المرحلة 7 (مفيش تغيير في اللي بيتطبع)
        assertEquals(ReportThermalLayout.TABLE, ReportExporter.thermalLayout(3, 384))
        assertEquals(ReportThermalLayout.STACKED, ReportExporter.thermalLayout(4, 384))
        assertEquals(ReportThermalLayout.TABLE, ReportExporter.thermalLayout(4, 576))
        assertEquals(ReportThermalLayout.STACKED, ReportExporter.thermalLayout(5, 576))
    }

    @Test
    fun reportPdfIsLandscape_onlyAboveSixColumns() {
        fun table(columns: Int) = ReportTable("t", columns = List(columns) { ReportColumn("c$it") })
        assertFalse(ReportRenderer.isLandscape(table(6)))
        assertTrue(ReportRenderer.isLandscape(table(7)))
    }

    // ---------------------------------------------------------------- قواعد المحطة

    @Test
    fun systemStation_isValid_withA4Paper_andNoAddress() {
        assertNull(PrintStationRules.validate(a4, listOf(default)))
    }

    @Test
    fun systemStation_needsA4Paper_andThermalNeedsThermalPaper() {
        assertEquals(Problem.BAD_PAPER_WIDTH, PrintStationRules.validate(a4.copy(paperWidth = 80), listOf(default)))
        assertEquals(Problem.BAD_PAPER_WIDTH, PrintStationRules.validate(kitchen.copy(paperWidth = PrintStation.PAPER_A4), listOf(default)))
        assertNull(PrintStationRules.validate(kitchen.copy(paperWidth = 58), listOf(default)))
    }

    @Test
    fun systemStation_stillNeedsAUniqueName_butIsNotLimitedLikeUsb() {
        assertEquals(Problem.BLANK_NAME, PrintStationRules.validate(a4.copy(name = " "), listOf(default)))
        assertEquals(Problem.DUPLICATE_NAME, PrintStationRules.validate(a4.copy(id = "st_a5", name = "مطبخ"), listOf(default, kitchen)))
        val usbDefault = default.copy(connectionType = "USB")
        assertNull(PrintStationRules.validate(a4, listOf(usbDefault)))
    }

    @Test
    fun paperFor_followsTheConnectionType() {
        assertEquals(PrintStation.PAPER_A4, PrintStationRules.paperFor(PrintStation.CONNECTION_SYSTEM, 58))
        assertEquals(58, PrintStationRules.paperFor("NETWORK", 58))
        assertEquals(80, PrintStationRules.paperFor("USB", 80))
        // رجوع من A4 لحراري، أو قيمة غريبة: 80
        assertEquals(80, PrintStationRules.paperFor("BLUETOOTH", PrintStation.PAPER_A4))
        assertEquals(80, PrintStationRules.paperFor("NETWORK", 72))
    }

    // ---------------------------------------------------------------- التوجيه

    @Test
    fun report_routedToA4_reachesTheA4Station() {
        val table = PrintRoutingTable().withDocRoute(PrintDocType.REPORT, a4.id)
        assertSame(a4, PrintRouter.stationFor(PrintDocType.REPORT, listOf(default, kitchen, a4), table))
    }

    @Test
    fun docsWithoutA4Template_neverReachAnA4Station() {
        val stations = listOf(default, kitchen, a4)
        listOf(PrintDocType.CUSTOMER_RECEIPT, PrintDocType.KITCHEN_TICKET, PrintDocType.BARCODE_LABEL).forEach { docType ->
            assertFalse(docType.supportsA4)
            assertFalse(PrintRouter.canUse(docType, a4))
            val table = PrintRoutingTable(docRoutes = mapOf(docType to a4.id))
            assertSame(docType.name, default, PrintRouter.stationFor(docType, stations, table))
        }
        assertTrue(PrintDocType.REPORT.supportsA4)
        assertTrue(PrintRouter.canUse(PrintDocType.REPORT, a4))
        assertTrue(PrintRouter.canUse(PrintDocType.KITCHEN_TICKET, kitchen))
    }

    @Test
    fun kitchenCategoryRoutedToA4_followsTheKitchenStationInstead() {
        val stations = listOf(default, kitchen, a4)
        val table = PrintRoutingTable(docRoutes = mapOf(PrintDocType.KITCHEN_TICKET to kitchen.id), categoryRoutes = mapOf(7L to a4.id))
        val parts = PrintRouter.splitByStation(listOf("item"), { 7L }, stations, table)
        assertEquals(listOf(kitchen), parts.map { it.station })
    }

    // ---------------------------------------------------------------- زر «الطباعة على A4» والتخزين

    @Test
    fun a4Toggle_isOffByDefault_roundTrips_andResetsOff() {
        assertFalse(AppSettings().enableA4Printing)
        assertFalse(AppSettingsManager.getSettings(context).enableA4Printing)
        assertFalse(AppSettingsManager.isA4PrintingEnabled(context))

        // المفتاح وحده يُحفظ لكن الوحدة لا تعمل: A4 تحتاج محطات الطباعة المتعددة (اعتماد في بوابة الوحدات)
        AppSettingsManager.saveSettings(context, AppSettings(enableA4Printing = true))
        assertTrue(AppSettingsManager.getSettings(context).enableA4Printing)
        assertFalse(AppSettingsManager.isA4PrintingEnabled(context))

        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = true, enableA4Printing = true))
        assertTrue(AppSettingsManager.getSettings(context).enableA4Printing)
        assertTrue(AppSettingsManager.isA4PrintingEnabled(context))

        AppSettingsManager.resetToDefaults(context)
        assertFalse(AppSettingsManager.isA4PrintingEnabled(context))
    }

    @Test
    fun a4Station_roundTripsWithA4Paper() {
        PrintStationStore.saveExtras(context, listOf(kitchen, a4))
        assertEquals(listOf(kitchen, a4), PrintStationStore.loadExtras(context))
    }

    @Test
    fun sanitize_fixesPaperToMatchTheConnectionType() {
        val badA4 = a4.copy(paperWidth = 80)
        val badThermal = kitchen.copy(paperWidth = PrintStation.PAPER_A4)
        PrintStationStore.saveExtras(context, listOf(badA4, badThermal))
        val loaded = PrintStationStore.loadExtras(context)
        assertEquals(PrintStation.PAPER_A4, loaded.first { it.id == "st_a4" }.paperWidth)
        assertEquals(80, loaded.first { it.id == "st_k" }.paperWidth)
    }

    @Test
    fun a4Station_isHidden_untilBothTogglesAreOn_butStaysStored() {
        PrintStationStore.saveExtras(context, listOf(kitchen, a4))

        enable(multi = true, a4Printing = false)
        assertEquals(listOf(PrintStation.DEFAULT_ID, "st_k"), PrintStationStore.allStations(context, settings).map { it.id })
        assertEquals(2, PrintStationStore.loadExtras(context).size)

        enable(multi = true, a4Printing = true)
        assertEquals(listOf(PrintStation.DEFAULT_ID, "st_k", "st_a4"), PrintStationStore.allStations(context, settings).map { it.id })

        enable(multi = false, a4Printing = true)
        assertEquals(listOf(PrintStation.DEFAULT_ID), PrintStationStore.allStations(context, settings).map { it.id })
    }

    // ---------------------------------------------------------------- قاعدة العرض الآمن للتقارير العريضة

    @Test
    fun wideReportHint_isBlankWhenToggleOff_andFilledWhenOn() {
        assertEquals("", PrinterConfigManager.getSettings(context).wideReportHint)
        enable(multi = false, a4Printing = true)
        assertEquals("", PrinterConfigManager.getSettings(context).wideReportHint)
        enable(multi = true, a4Printing = true)
        assertTrue(PrinterConfigManager.getSettings(context).wideReportHint.isNotBlank())
    }

    private val meta = ReportExportMeta("متجر", "فرع", "", "اليوم", "2026/11/21")

    private fun firstChunkHeight(
        columns: Int,
        printerSettings: PrinterSettings,
    ): Int {
        val table =
            ReportTable(
                title = "تقرير",
                columns = List(columns) { ReportColumn("عمود$it") },
                rows = List(3) { ReportTableRow(List(columns) { "قيمة" }) },
            )
        var height = 0
        var seen = false
        ReportRenderer.forEachThermalChunk(table, meta, printerSettings) { bitmap ->
            if (!seen) height = bitmap.height
            seen = true
        }
        return height
    }

    @Test
    fun wideTable_getsAnExtraHintNote_butNarrowTableDoesNot() {
        val plain = PrinterSettings(paperWidth = 58)
        val hinted = plain.copy(wideReportHint = "الأفضل A4")
        assertTrue("تقرير عريض بتنبيه أطول", firstChunkHeight(6, hinted) > firstChunkHeight(6, plain))
        assertEquals("تقرير ضيق من غير تغيير", firstChunkHeight(3, hinted), firstChunkHeight(3, plain))
    }

    // ---------------------------------------------------------------- الإرسال لنافذة طباعة النظام

    @Test
    fun findActivity_unwrapsContextWrappers_andIsNullForApplicationContext() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        assertSame(activity, A4PdfPrinter.findActivity(activity))
        assertSame(activity, A4PdfPrinter.findActivity(ContextWrapper(ContextWrapper(activity))))
        assertNull(A4PdfPrinter.findActivity(context))
    }

    @Test
    fun reportRoutedToA4_buildsThePdfOnly_andReportsThePrintDialogPath() =
        runBlocking {
            enable()
            PrintStationStore.saveExtras(context, listOf(a4))
            PrintRoutingStore.save(context, PrintRoutingTable().withDocRoute(PrintDocType.REPORT, a4.id))
            val pdfCalls = AtomicInteger()
            val thermalCalls = AtomicInteger()
            val job =
                A4Job("تقرير") {
                    pdfCalls.incrementAndGet()
                    A4Document(ByteArray(4), landscape = true)
                }

            val outcome =
                PrintDispatcher.printWithA4(context, PrintDocType.REPORT, settings, job) {
                    thermalCalls.incrementAndGet()
                    ByteArray(0)
                }

            assertTrue(outcome.viaSystemDialog)
            assertEquals(1, pdfCalls.get())
            assertEquals(0, thermalCalls.get())
            // التطبيق من غير شاشة: نافذة الطباعة مش هتظهر، فالنتيجة فشل برسالة واضحة، ومفيش طابور (الـ PDF مش ESC/POS)
            assertTrue(outcome.result.isFailure)
            assertEquals(context.getString(R.string.print_a4_needs_screen), outcome.result.exceptionOrNull()?.message)
            assertTrue(PrintQueueStore.load(context).isEmpty())
            assertTrue(outcome.fallbackStations.isEmpty())
            assertTrue(outcome.queuedStations.isEmpty())
        }

    @Test
    fun a4ToggleOff_reportGoesTheThermalPath_andNeverBuildsThePdf() =
        runBlocking {
            enable(multi = true, a4Printing = false)
            PrintStationStore.saveExtras(context, listOf(a4))
            PrintRoutingStore.save(context, PrintRoutingTable().withDocRoute(PrintDocType.REPORT, a4.id))
            val pdfCalls = AtomicInteger()
            val thermalCalls = AtomicInteger()

            val job =
                A4Job("تقرير") {
                    pdfCalls.incrementAndGet()
                    A4Document(ByteArray(1))
                }

            val outcome =
                PrintDispatcher.printWithA4(context, PrintDocType.REPORT, settings, job) {
                    thermalCalls.incrementAndGet()
                    ByteArray(1)
                }

            assertFalse(outcome.viaSystemDialog)
            assertEquals(0, pdfCalls.get())
            assertEquals(1, thermalCalls.get())
        }

    @Test
    fun reportRoutedToThermalStation_neverBuildsThePdf() =
        runBlocking {
            enable()
            // محطة حرارية على بورت مقفول (فشل فوري من غير انتظار مهلة الشبكة)
            val closedPort = ServerSocket(0).use { it.localPort }
            val downKitchen = kitchen.copy(networkIpAddress = "127.0.0.1", networkPort = closedPort)
            PrintStationStore.saveExtras(context, listOf(downKitchen, a4))
            PrintRoutingStore.save(context, PrintRoutingTable().withDocRoute(PrintDocType.REPORT, downKitchen.id))
            val pdfCalls = AtomicInteger()
            val job =
                A4Job("تقرير") {
                    pdfCalls.incrementAndGet()
                    A4Document(ByteArray(1))
                }

            val outcome = PrintDispatcher.printWithA4(context, PrintDocType.REPORT, settings, job) { ByteArray(1) }

            assertFalse(outcome.viaSystemDialog)
            assertEquals(0, pdfCalls.get())
            assertNotNull(outcome.result.exceptionOrNull()) // المحطة الحرارية الوهمية مش واصلة، المهم إن الـ PDF ما اتولّدش
        }

    @Test
    fun toggleOff_plainPrintIsUntouched_forAnyDocType() =
        runBlocking {
            // الميزة كلها مقفولة: print القديمة بتبعت على الطابعة الحالية من غير أي أثر لـ A4
            val calls = AtomicInteger()
            val outcome =
                PrintDispatcher.print(context, PrintDocType.REPORT, settings) {
                    calls.incrementAndGet()
                    ByteArray(1)
                }
            assertFalse(outcome.viaSystemDialog)
            assertEquals(1, calls.get())
        }
}
