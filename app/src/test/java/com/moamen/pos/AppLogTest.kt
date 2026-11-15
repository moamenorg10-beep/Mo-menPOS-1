package com.moamen.pos

import com.moamen.pos.util.AppLog
import com.moamen.pos.util.LogLevel
import com.moamen.pos.util.LogSanitizer
import com.moamen.pos.util.LogSink
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** خطة 5: `AppLog` يوزّع على الوجهات بعد حجب البيانات الشخصية، ويكتب الاستثناء بلا بياناته الخام. */
class AppLogTest {
    private class RecordingSink : LogSink {
        val levels = mutableListOf<LogLevel>()
        val tags = mutableListOf<String>()
        val messages = mutableListOf<String>()

        override fun write(
            level: LogLevel,
            tag: String,
            message: String,
        ) {
            levels += level
            tags += tag
            messages += message
        }
    }

    private val sink = RecordingSink()

    @Before
    fun installSink() {
        AppLog.install(listOf(sink))
    }

    @After
    fun restoreDefaults() {
        AppLog.reset()
    }

    @Test
    fun everyLevel_reachesTheSinkWithItsTag() {
        AppLog.d("T", "a")
        AppLog.i("T", "b")
        AppLog.w("T", "c")
        AppLog.e("T", "d")
        assertEquals(listOf(LogLevel.DEBUG, LogLevel.INFO, LogLevel.WARN, LogLevel.ERROR), sink.levels)
        assertEquals(listOf("T", "T", "T", "T"), sink.tags)
        assertEquals(listOf("a", "b", "c", "d"), sink.messages)
    }

    @Test
    fun phoneNumberInMessage_isRedactedBeforeTheSink() {
        AppLog.w("T", "customer 01001234567 not found")
        assertEquals("customer <num> not found", sink.messages.single())
    }

    @Test
    fun throwable_isDescribedWithClassStackAndRedactedMessage() {
        AppLog.e("T", "failed", IllegalStateException("customer 01001234567 not found"))
        val text = sink.messages.single()
        assertTrue(text.startsWith("failed\njava.lang.IllegalStateException: customer <num> not found"))
        assertFalse(text.contains("01001234567"))
        assertTrue(text.contains("\tat "))
    }

    @Test
    fun causes_areIncluded() {
        AppLog.e("T", "failed", RuntimeException("outer", IllegalArgumentException("inner")))
        assertTrue(sink.messages.single().contains("Caused by: java.lang.IllegalArgumentException: inner"))
    }

    @Test
    fun stackTrace_isBounded() {
        val deep =
            RuntimeException("deep").apply {
                stackTrace = Array(100) { StackTraceElement("C", "m", "F.kt", it) }
            }
        AppLog.e("T", "failed", deep)
        val text = sink.messages.single()
        assertEquals(LogSanitizer.MAX_FRAMES, text.lines().count { it.startsWith("\tat ") })
    }

    @Test
    fun noSinks_isHarmless() {
        AppLog.install(emptyList())
        AppLog.e("T", "nobody listens", RuntimeException("x"))
        assertTrue(sink.messages.isEmpty())
    }
}
