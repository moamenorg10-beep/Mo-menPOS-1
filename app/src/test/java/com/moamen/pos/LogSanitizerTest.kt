package com.moamen.pos

import com.moamen.pos.util.LogSanitizer
import org.junit.Assert.assertEquals
import org.junit.Test

/** خطة 5: السجل لا يحمل أرقام هواتف ولا بريدًا، وتبقى الأرقام القصيرة المفيدة للتشخيص. */
class LogSanitizerTest {
    @Test
    fun phoneNumbers_inCommonFormats_areRedacted() {
        val phones = listOf("01001234567", "010-0123-4567", "+20 100 123 4567", "٠١٠٠١٢٣٤٥٦٧")
        for (phone in phones) {
            assertEquals("call <num> now", LogSanitizer.sanitize("call $phone now"))
        }
    }

    @Test
    fun shortNumbers_areKept() {
        val text = "line 120 of file, 3 problem(s), code 404, v1.0, total 99999"
        assertEquals(text, LogSanitizer.sanitize(text))
    }

    @Test
    fun emails_areRedacted() {
        assertEquals("sent to <email> failed", LogSanitizer.sanitize("sent to ali.k+pos@example.com failed"))
    }

    @Test
    fun emailContainingDigits_isRedactedAsOneEmail() {
        assertEquals("<email>", LogSanitizer.sanitize("a01001234567@mail.example.org"))
    }

    @Test
    fun textWithoutPersonalData_isUnchanged() {
        val text = "Restore integrity check failed: 2 problem(s), rolling back"
        assertEquals(text, LogSanitizer.sanitize(text))
    }
}
