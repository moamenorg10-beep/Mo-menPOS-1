package com.moamen.pos

import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.LogLevel
import com.moamen.pos.util.RollingFileLogSink
import com.moamen.pos.util.RollingPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Executor

/** خطة 5: ملف السجل المحلي محدود الحجم، يدور، ولا يُسقط التطبيق إن تعذّرت الكتابة. */
class RollingFileLogSinkTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val direct = Executor { it.run() }

    private fun sink(
        dir: File,
        maxBytes: Long = 10_000,
        maxFiles: Int = 3,
        minLevel: LogLevel = LogLevel.WARN,
    ) = RollingFileLogSink(dir, minLevel, RollingPolicy(maxBytes, maxFiles), { FIXED_NOW }, direct, AppDateFormatter.UTC)

    @Test
    fun writesOneFormattedLinePerEntry() {
        val dir = folder.newFolder("logs")
        sink(dir).write(LogLevel.WARN, "Tag", "hello")
        assertEquals("2026-11-13 12:00:00.000 W/Tag: hello\n", File(dir, "app.log").readText())
    }

    @Test
    fun entriesBelowTheMinimumLevel_areDropped() {
        val dir = folder.newFolder("logs")
        val logSink = sink(dir)
        logSink.write(LogLevel.DEBUG, "Tag", "noise")
        logSink.write(LogLevel.INFO, "Tag", "noise")
        assertTrue(logSink.logFiles().isEmpty())
    }

    @Test
    fun multilineMessage_isIndentedUnderItsFirstLine() {
        val dir = folder.newFolder("logs")
        sink(dir).write(LogLevel.ERROR, "Tag", "failed\njava.lang.Exception\n\tat A.b(A.kt:1)")
        val lines = File(dir, "app.log").readLines()
        assertEquals("2026-11-13 12:00:00.000 E/Tag: failed", lines[0])
        assertEquals("    java.lang.Exception", lines[1])
        assertEquals("    \tat A.b(A.kt:1)", lines[2])
    }

    @Test
    fun rotation_keepsSizeBoundedAndDropsTheOldest() {
        val dir = folder.newFolder("logs")
        val logSink = sink(dir, maxBytes = 200, maxFiles = 3)
        for (index in 0 until 30) {
            logSink.write(LogLevel.WARN, "T", "entry $index")
        }
        val files = logSink.logFiles()
        assertEquals(3, files.size)
        assertEquals("app.log", files.first().name)
        assertTrue(files.all { it.length() <= 200 })
        val all = files.joinToString("\n") { it.readText() }
        assertTrue(all.contains("entry 29"))
        assertFalse(all.contains("entry 0\n"))
        assertTrue(File(dir, "app.log").readText().contains("entry 29"))
    }

    @Test
    fun unusableDirectory_neverThrows() {
        val blocker = folder.newFile("blocker")
        val logSink = sink(File(blocker, "logs"))
        logSink.write(LogLevel.ERROR, "T", "cannot be written")
        assertTrue(logSink.logFiles().isEmpty())
    }

    private companion object {
        /** 2026-11-13 12:00:00 UTC */
        const val FIXED_NOW = 1_794_571_200_000L
    }
}
