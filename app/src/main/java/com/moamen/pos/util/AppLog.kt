package com.moamen.pos.util

import android.util.Log
import java.io.File

/** مستويات السجل بالترتيب التصاعدي؛ `priority` يطابق ثوابت `android.util.Log`. */
enum class LogLevel(
    val priority: Int,
    val letter: Char,
) {
    DEBUG(Log.DEBUG, 'D'),
    INFO(Log.INFO, 'I'),
    WARN(Log.WARN, 'W'),
    ERROR(Log.ERROR, 'E'),
}

/** وجهة تستقبل أسطر السجل. التنفيذ لا يجوز أن يرمي استثناءً: فشل التسجيل يجب ألا يُسقط التطبيق. */
interface LogSink {
    fun write(
        level: LogLevel,
        tag: String,
        message: String,
    )
}

/** يكتب في logcat الأسطر التي بمستوى `minLevel` فما فوق. */
class LogcatSink(
    private val minLevel: LogLevel,
) : LogSink {
    override fun write(
        level: LogLevel,
        tag: String,
        message: String,
    ) {
        if (level.ordinal >= minLevel.ordinal) {
            Log.println(level.priority, tag.take(MAX_TAG_LENGTH), message)
        }
    }

    private companion object {
        const val MAX_TAG_LENGTH = 23
    }
}

/**
 * نقطة التسجيل الوحيدة في التطبيق (خطة 5): ممنوع استعمال `android.util.Log` مباشرة خارج هذا الملف
 * (تفرضه `scripts/check_architecture.py`).
 *
 * قبل وصول أي سطر إلى وجهة يمرّ من [LogSanitizer]: تُحجب أرقام الهواتف الطويلة والبريد الإلكتروني من الرسالة
 * ومن نص الاستثناء، ويُسجَّل من الاستثناء اسم صنفه ورسالته المحجوبة ومساره فقط. ومع ذلك لا تضع في الرسالة
 * اسم عميل أو مبلغًا خاصًا بعميل، فالإخفاء شبكة أمان وليس بديلًا عن الانتباه.
 *
 * قبل [initialize] تعمل وجهة logcat وحدها بمستوى WARN، فلا يضيع شيء مبكرًا.
 */
object AppLog {
    /** مجلد السجلات داخل `filesDir`. */
    const val LOG_DIR_NAME = "logs"

    @Volatile
    private var sinks: List<LogSink> = defaultSinks()

    /**
     * يفعّل الوجهات الفعلية: logcat وملف دوّار محلي. في نسخة debug كل المستويات، وفي الإصدار تحذيرات وأخطاء فقط.
     */
    fun initialize(
        logDir: File,
        isDebug: Boolean,
    ) {
        val minLevel = if (isDebug) LogLevel.DEBUG else LogLevel.WARN
        install(listOf(LogcatSink(minLevel), RollingFileLogSink(logDir, minLevel)))
    }

    /** يستبدل الوجهات (للاختبارات ولـ [initialize]). */
    fun install(newSinks: List<LogSink>) {
        sinks = newSinks.toList()
    }

    /** يعيد الوجهات الافتراضية (للاختبارات). */
    fun reset() {
        sinks = defaultSinks()
    }

    fun d(
        tag: String,
        message: String,
        throwable: Throwable? = null,
    ) = log(LogLevel.DEBUG, tag, message, throwable)

    fun i(
        tag: String,
        message: String,
        throwable: Throwable? = null,
    ) = log(LogLevel.INFO, tag, message, throwable)

    fun w(
        tag: String,
        message: String,
        throwable: Throwable? = null,
    ) = log(LogLevel.WARN, tag, message, throwable)

    fun e(
        tag: String,
        message: String,
        throwable: Throwable? = null,
    ) = log(LogLevel.ERROR, tag, message, throwable)

    private fun log(
        level: LogLevel,
        tag: String,
        message: String,
        throwable: Throwable?,
    ) {
        val current = sinks
        if (current.isNotEmpty()) {
            val clean = LogSanitizer.sanitize(message)
            val text = if (throwable == null) clean else clean + "\n" + LogSanitizer.describe(throwable)
            for (sink in current) {
                sink.write(level, tag, text)
            }
        }
    }

    private fun defaultSinks(): List<LogSink> = listOf(LogcatSink(LogLevel.WARN))
}
