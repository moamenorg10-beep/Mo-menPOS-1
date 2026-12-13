package com.moamen.pos.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * طابور لكل طابعة: أمر واحد بس يتبعت في المرة، والأمر اللي بعده يستنى لحد ما الطابعة تخلص طباعة اللي قبله.
 * من غير كده بيانات الصورة بتتداخل أو أولها بيضيع، فالطابعة بتقرا الصورة كحروف (رموز صينية).
 */
internal object PrinterGate {
    /** سرعة تقديرية متحفظة لاستهلاك الطابعة الحرارية لبيانات الصورة. */
    private const val PRINTER_BYTES_PER_SECOND = 20_000L
    private const val SETTLE_MILLIS = 400L
    private const val MAX_BUSY_MILLIS = 10_000L
    private const val NANOS_PER_MILLI = 1_000_000L
    private const val MILLIS_PER_SECOND = 1000L

    private class Lane {
        val mutex = Mutex()
        var readyAtNanos: Long? = null
    }

    private val lanes = ConcurrentHashMap<String, Lane>()

    /** الوقت التقديري من أول الإرسال لحد ما الطابعة تفضى. */
    fun busyMillis(byteCount: Int): Long {
        val transfer = byteCount * MILLIS_PER_SECOND / PRINTER_BYTES_PER_SECOND
        return (transfer + SETTLE_MILLIS).coerceAtMost(MAX_BUSY_MILLIS)
    }

    suspend fun <T> send(
        target: String,
        byteCount: Int,
        now: () -> Long = System::nanoTime,
        block: suspend () -> Result<T>,
    ): Result<T> {
        val lane = lanes.getOrPut(target) { Lane() }
        return lane.mutex.withLock {
            lane.readyAtNanos?.let { readyAt ->
                val wait = (readyAt - now()) / NANOS_PER_MILLI
                if (wait > 0) delay(wait)
            }
            val start = now()
            val result = block()
            // الانتظار بيتحسب على الأمر التالي بس، فالأمر الحالي ما بيتأخرش
            // لو الإرسال فشل مفيش طباعة نستناها، مهلة قصيرة بس
            val busyUntil = if (result.isSuccess) start + busyMillis(byteCount) * NANOS_PER_MILLI else start
            lane.readyAtNanos = maxOf(busyUntil, now() + SETTLE_MILLIS * NANOS_PER_MILLI)
            result
        }
    }
}
