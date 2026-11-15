package com.moamen.pos.util

import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/** حدود التدوير: أقصى حجم للملف الواحد، وعدد الملفات المحفوظة (الحالي + الأقدم). */
data class RollingPolicy(
    val maxBytes: Long = DEFAULT_MAX_BYTES,
    val maxFiles: Int = DEFAULT_MAX_FILES,
) {
    init {
        require(maxFiles >= 1) { "maxFiles must be at least 1" }
        require(maxBytes > 0) { "maxBytes must be positive" }
    }

    companion object {
        const val DEFAULT_MAX_BYTES = 256L * 1024
        const val DEFAULT_MAX_FILES = 3
    }
}

/**
 * ملف سجل محلي محدود الحجم ويدور (خطة 5): `app.log` هو الحالي، و`app.1.log` ثم `app.2.log` أقدم منه.
 * عند تجاوز `policy.maxBytes` يُحذف الأقدم وتُزاح الملفات خطوة. أقصى حجم كلي تقريبًا `maxBytes * maxFiles` من [RollingPolicy].
 *
 * الكتابة تجري على خيط خلفي واحد ([executor]) حتى لا يلمس تسجيل خطأ القرص من الخيط الرئيسي، وتبقى مرتّبة.
 * أي فشل في الكتابة يُهمل بصمت: لا يوجد مكان آمن لتسجيل فشل التسجيل، ولا يجوز أن يُسقط السجل التطبيق.
 */
class RollingFileLogSink(
    private val dir: File,
    private val minLevel: LogLevel,
    private val policy: RollingPolicy = RollingPolicy(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val executor: Executor = backgroundExecutor(),
    zone: ZoneId = ZoneId.systemDefault(),
) : LogSink {
    private val timestamp = AppDateFormatter(TIMESTAMP_PATTERN, Locale.US, zone)
    private val lock = Any()

    override fun write(
        level: LogLevel,
        tag: String,
        message: String,
    ) {
        if (level.ordinal >= minLevel.ordinal) {
            val line = "${timestamp.format(clock())} ${level.letter}/$tag: ${message.replace("\n", "\n    ")}\n"
            try {
                executor.execute { append(line) }
            } catch (_: RejectedExecutionException) {
                // المنفّذ أُغلق؛ لا مكان لتسجيل هذا الفشل.
            }
        }
    }

    /** ملفات السجل الموجودة فعلًا من الأحدث إلى الأقدم (للتصدير في ملف التشخيص). */
    fun logFiles(): List<File> = logFilesIn(dir, policy.maxFiles)

    private fun append(line: String) {
        synchronized(lock) { appendLocked(line) }
    }

    private fun appendLocked(line: String) {
        try {
            if (dir.isDirectory || dir.mkdirs()) {
                val bytes = line.toByteArray(Charsets.UTF_8)
                val current = File(dir, fileName(0))
                val size = current.length()
                if (size > 0 && size + bytes.size > policy.maxBytes) rotate()
                current.appendBytes(bytes)
            }
        } catch (_: IOException) {
            // انظر وصف الصنف: فشل الكتابة يُهمل.
        } catch (_: SecurityException) {
            // انظر وصف الصنف: فشل الكتابة يُهمل.
        }
    }

    private fun rotate() {
        File(dir, fileName(policy.maxFiles - 1)).delete()
        for (index in policy.maxFiles - 2 downTo 0) {
            val source = File(dir, fileName(index))
            if (source.exists()) source.renameTo(File(dir, fileName(index + 1)))
        }
    }

    private fun fileName(index: Int): String = logFileName(index)

    companion object {
        private const val TIMESTAMP_PATTERN = "yyyy-MM-dd HH:mm:ss.SSS"

        private fun logFileName(index: Int): String = if (index == 0) "app.log" else "app.$index.log"

        /** ملفات السجل الموجودة في [dir] من الأحدث إلى الأقدم، دون الحاجة إلى نسخة من الصنف (للتصدير). */
        fun logFilesIn(
            dir: File,
            maxFiles: Int = RollingPolicy.DEFAULT_MAX_FILES,
        ): List<File> = (0 until maxFiles).map { File(dir, logFileName(it)) }.filter { it.isFile }

        /** خيط خلفي واحد (daemon) فلا يمنع إغلاق العملية. */
        fun backgroundExecutor(): Executor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "app-log").apply { isDaemon = true }
            }
    }
}
