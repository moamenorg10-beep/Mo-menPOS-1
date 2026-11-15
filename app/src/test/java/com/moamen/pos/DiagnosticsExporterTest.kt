package com.moamen.pos

import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.CrashContext
import com.moamen.pos.util.DiagnosticsExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** خطة 5.3: ملف التشخيص يجمع الانهيارات والسجل بترتيب مقروء ولا يُفسد أوقات الأسطر ولا يرمي استثناءً. */
class DiagnosticsExporterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var logDir: File
    private lateinit var crashDir: File

    @Before
    fun createFolders() {
        logDir = folder.newFolder("logs")
        crashDir = folder.newFolder("crashes")
    }

    private fun exporter(deviceModel: String = "Pixel Test"): DiagnosticsExporter {
        val context = CrashContext("1.0 (1)", 34, deviceModel)
        return DiagnosticsExporter(logDir, crashDir, context, { FIXED_NOW }, AppDateFormatter.UTC)
    }

    @Test
    fun suggestedFileName_carriesTheTimestamp() {
        assertEquals("momenpos-diagnostics-20261113-120000.txt", exporter().suggestedFileName())
    }

    @Test
    fun build_startsWithVersionAndDeviceHeader() {
        val lines = exporter().build().lines()

        assertEquals("Mo'men POS diagnostics", lines[0])
        assertEquals("generated: 2026-11-13 12:00:00", lines[1])
        assertEquals("app: 1.0 (1)", lines[2])
        assertEquals("android: API 34", lines[3])
        assertEquals("device: Pixel Test", lines[4])
    }

    @Test
    fun build_withNoFiles_reportsZeroFilesInBothSections() {
        val text = exporter().build()

        assertTrue(text.contains("== crash reports (newest first): 0 file(s) =="))
        assertTrue(text.contains("== app log (oldest first): 0 file(s) =="))
    }

    @Test
    fun build_listsCrashesNewestFirstBeforeTheLog() {
        File(crashDir, "crash-20261113-110000-000.txt").writeText("older crash\n")
        File(crashDir, "crash-20261113-115900-000.txt").writeText("newer crash\n")
        File(logDir, "app.log").writeText("log line\n")

        val text = exporter().build()

        val newer = text.indexOf("--- crash-20261113-115900-000.txt ---")
        val older = text.indexOf("--- crash-20261113-110000-000.txt ---")
        val log = text.indexOf("--- app.log ---")
        assertTrue(newer in 0 until older)
        assertTrue(older < log)
        assertTrue(text.contains("== crash reports (newest first): 2 file(s) =="))
    }

    @Test
    fun build_listsLogFilesOldestFirst() {
        File(logDir, "app.log").writeText("current\n")
        File(logDir, "app.1.log").writeText("middle\n")
        File(logDir, "app.2.log").writeText("oldest\n")

        val text = exporter().build()

        assertTrue(text.indexOf("oldest") < text.indexOf("middle"))
        assertTrue(text.indexOf("middle") < text.indexOf("current"))
        assertTrue(text.contains("== app log (oldest first): 3 file(s) =="))
    }

    @Test
    fun build_keepsFileContentsVerbatim_includingFullDates() {
        File(logDir, "app.log").writeText("2026-11-13 12:00:00.000 W/Tag: hello <num>\n")

        val text = exporter().build()

        assertTrue(text.contains("2026-11-13 12:00:00.000 W/Tag: hello <num>"))
    }

    @Test
    fun build_redactsPhoneNumbersInTheDeviceModel() {
        val text = exporter(deviceModel = "Phone 01012345678").build()

        assertTrue(text.contains("device: Phone <num>"))
    }

    @Test
    fun build_ignoresUnrelatedFilesInTheFolders() {
        File(logDir, "other.log").writeText("not ours")
        File(crashDir, "notes.txt").writeText("not ours")

        val text = exporter().build()

        assertTrue(text.contains("0 file(s)"))
        assertFalse(text.contains("not ours"))
    }

    private companion object {
        /** 2026-11-13 12:00:00 UTC */
        const val FIXED_NOW = 1_794_571_200_000L
    }
}
