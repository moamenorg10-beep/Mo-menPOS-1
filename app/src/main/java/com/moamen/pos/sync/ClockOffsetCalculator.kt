package com.moamen.pos.sync

import java.util.LinkedList

/**
 * حساب إزاحة ساعة الجهاز عن وقت الخادم (HLC clockOffsetMs).
 * يأخذ وسيط آخر 5 قياسات ناجحة متى ما استغرق الطلب أقل من 3 ثوانٍ.
 */
class ClockOffsetCalculator {
    private val samples = LinkedList<Long>()

    @Synchronized
    fun recordSample(
        requestDurationMs: Long,
        serverTimeMs: Long,
        localTimeMs: Long,
    ): Long? {
        // تجاهل أي قياس استغرق أكثر من 3000 مللي ثانية
        if (requestDurationMs > 3000L) return getMedianOffset()

        // تقدير وقت الخادم عند وصول الرد = وقت الخادم المبلَّغ عنه + نصف زمن الرحلة
        val estimatedServerTime = serverTimeMs + (requestDurationMs / 2)
        val offset = estimatedServerTime - localTimeMs

        samples.add(offset)
        if (samples.size > 5) {
            samples.removeFirst()
        }
        return getMedianOffset()
    }

    @Synchronized
    fun getMedianOffset(): Long? {
        if (samples.isEmpty()) return null
        val sorted = samples.sorted()
        return sorted[sorted.size / 2]
    }
}
