package com.moamen.pos

import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.CrashContext
import com.moamen.pos.util.CrashHandler
import com.moamen.pos.util.CrashReporter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** خطة 5.2: تقرير الانهيار المحلي محدود العدد ومحجوب البيانات، والمعالج يسلّم دائمًا للمعالج السابق. */
class CrashReporterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var now = FIXED_NOW
    private val context = CrashContext("1.0 (1)", 34, "Pixel Test")
    private var savedHandler: Thread.UncaughtExceptionHandler? = null

    @Before
    fun saveDefaultHandler() {
        savedHandler = Thread.getDefaultUncaughtExceptionHandler()
    }

    @After
    fun restoreDefaultHandler() {
        Thread.setDefaultUncaughtExceptionHandler(savedHandler)
    }

    private fun reporter(
        dir: File,
        maxReports: Int = CrashReporter.DEFAULT_MAX_REPORTS,
    ) = CrashReporter(dir, context, maxReports, { now }, AppDateFormatter.UTC)

    @Test
    fun report_writesHeaderAndExceptionDetails() {
        val dir = folder.newFolder("crashes")
        val thread = Thread({}, "worker-1")

        val file = reporter(dir).report(thread, IllegalStateException("boom"))

        assertEquals("crash-20261113-120000-000.txt", file?.name)
        val lines = file?.readLines().orEmpty()
        assertEquals("Mo'men POS crash report", lines[0])
        assertEquals("time: 2026-11-13 12:00:00.000", lines[1])
        assertEquals("app: 1.0 (1)", lines[2])
        assertEquals("android: API 34", lines[3])
        assertEquals("device: Pixel Test", lines[4])
        assertEquals("thread: worker-1", lines[5])
        assertEquals("", lines[6])
        assertEquals("java.lang.IllegalStateException: boom", lines[7])
        assertTrue(lines[8].startsWith("\tat "))
    }

    @Test
    fun report_redactsPhoneNumbersAndEmails() {
        val dir = folder.newFolder("crashes")
        val error = IllegalArgumentException("no customer 01012345678 or ali@example.com")

        val text = reporter(dir).report(Thread.currentThread(), error)?.readText().orEmpty()

        assertTrue(text.contains("<num>"))
        assertTrue(text.contains("<email>"))
        assertFalse(text.contains("01012345678"))
        assertFalse(text.contains("ali@example.com"))
    }

    @Test
    fun report_keepsOnlyTheNewestReports() {
        val dir = folder.newFolder("crashes")
        val crashReporter = reporter(dir, maxReports = 3)
        for (index in 0 until 6) {
            now = FIXED_NOW + index * 1_000L
            crashReporter.report(Thread.currentThread(), RuntimeException("crash $index"))
        }

        val files = crashReporter.reportFiles()

        assertEquals(3, files.size)
        assertEquals(
            listOf("crash-20261113-120005-000.txt", "crash-20261113-120004-000.txt", "crash-20261113-120003-000.txt"),
            files.map { it.name },
        )
        assertTrue(files.first().readText().contains("crash 5"))
    }

    @Test
    fun reportFiles_ignoresOtherFilesInTheFolder() {
        val dir = folder.newFolder("crashes")
        File(dir, "notes.txt").writeText("not a report")
        val crashReporter = reporter(dir)
        crashReporter.report(Thread.currentThread(), RuntimeException("x"))

        assertEquals(1, crashReporter.reportFiles().size)
        assertTrue(File(dir, "notes.txt").exists())
    }

    @Test
    fun unusableDirectory_returnsNullAndNeverThrows() {
        val blocker = folder.newFile("blocker")

        val file = reporter(File(blocker, "crashes")).report(Thread.currentThread(), RuntimeException("x"))

        assertNull(file)
    }

    @Test
    fun handler_writesReportThenDelegatesToThePreviousHandler() {
        val dir = folder.newFolder("crashes")
        val seen = mutableListOf<Throwable>()
        val previous = Thread.UncaughtExceptionHandler { _, error -> seen += error }
        val error = RuntimeException("fatal")

        CrashHandler(reporter(dir), previous).uncaughtException(Thread.currentThread(), error)

        assertEquals(1, reporter(dir).reportFiles().size)
        assertEquals(1, seen.size)
        assertSame(error, seen.first())
    }

    @Test
    fun handler_stillDelegates_whenTheReportCannotBeWritten() {
        val blocker = folder.newFile("blocker")
        var delegated = false
        val previous = Thread.UncaughtExceptionHandler { _, _ -> delegated = true }

        CrashHandler(reporter(File(blocker, "crashes")), previous).uncaughtException(Thread.currentThread(), RuntimeException("x"))

        assertTrue(delegated)
    }

    @Test
    fun handler_withoutPreviousHandler_doesNotThrow() {
        val dir = folder.newFolder("crashes")

        CrashHandler(reporter(dir), null).uncaughtException(Thread.currentThread(), RuntimeException("x"))

        assertEquals(1, reporter(dir).reportFiles().size)
    }

    @Test
    fun install_setsTheDefaultHandlerOnce() {
        val dir = folder.newFolder("crashes")
        Thread.setDefaultUncaughtExceptionHandler(null)

        CrashHandler.install(reporter(dir))
        val first = Thread.getDefaultUncaughtExceptionHandler()
        CrashHandler.install(reporter(dir))

        assertTrue(first is CrashHandler)
        assertSame(first, Thread.getDefaultUncaughtExceptionHandler())
    }

    private companion object {
        /** 2026-11-13 12:00:00 UTC */
        const val FIXED_NOW = 1_794_571_200_000L
    }
}
