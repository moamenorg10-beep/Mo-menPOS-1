package com.moamen.pos.util

import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.util.Locale

/** معلومات التطبيق والجهاز التي تُكتب في رأس تقرير الانهيار. لا تحمل أي بيانات مستخدم. */
data class CrashContext(
    val appVersion: String,
    val androidSdk: Int,
    val deviceModel: String,
)

/**
 * يكتب تقرير انهيار محلي (خطة 5.2) في `filesDir/crashes`: ملف نصي لكل انهيار باسم `crash-yyyyMMdd-HHmmss-SSS.txt`،
 * ويُبقي أحدث [maxReports] ملفات ويحذف الأقدم. التطبيق يعمل بلا إنترنت، فلا يُرسل شيء إلى أي مكان؛ يصدّره المستخدم
 * بنفسه من الإعدادات (البند 5.3).
 *
 * الكتابة متزامنة وعلى الخيط الذي انهار عمدًا: العملية على وشك الإغلاق، فخيط السجل الخلفي قد لا يلحق الكتابة.
 * الاستثناء يمرّ من [LogSanitizer.describe] فلا يدخل التقرير رقم هاتف ولا بريد، ويُكتب اسم الصنف والرسالة المحجوبة
 * والمسار فقط. أي فشل في الكتابة يُهمل ويرجع null: لا يجوز أن يُخفي فشلُ التقرير الانهيارَ الأصلي.
 */
class CrashReporter(
    private val dir: File,
    private val context: CrashContext,
    private val maxReports: Int = DEFAULT_MAX_REPORTS,
    private val clock: () -> Long = System::currentTimeMillis,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    private val fileStamp = AppDateFormatter(FILE_STAMP_PATTERN, Locale.US, zone)
    private val lineStamp = AppDateFormatter(LINE_STAMP_PATTERN, Locale.US, zone)
    private val lock = Any()

    init {
        require(maxReports >= 1) { "maxReports must be at least 1" }
    }

    /** يكتب تقريرًا عن [throwable] الذي أسقط [thread] ويرجع ملفه، أو null إن تعذّرت الكتابة. */
    fun report(
        thread: Thread,
        throwable: Throwable,
    ): File? {
        val now = clock()
        val text = buildReport(now, thread, throwable)
        return synchronized(lock) { writeLocked(now, text) }
    }

    /** تقارير الانهيار الموجودة من الأحدث إلى الأقدم (للتصدير في ملف التشخيص). */
    fun reportFiles(): List<File> = reportFilesIn(dir)

    private fun writeLocked(
        now: Long,
        text: String,
    ): File? =
        try {
            if (dir.isDirectory || dir.mkdirs()) {
                val file = File(dir, FILE_PREFIX + fileStamp.format(now) + FILE_SUFFIX)
                file.writeText(text, Charsets.UTF_8)
                prune()
                file
            } else {
                null
            }
        } catch (_: IOException) {
            // انظر وصف الصنف: فشل الكتابة يُهمل.
            null
        } catch (_: SecurityException) {
            // انظر وصف الصنف: فشل الكتابة يُهمل.
            null
        }

    private fun prune() {
        for (old in reportFiles().drop(maxReports)) {
            old.delete()
        }
    }

    private fun buildReport(
        now: Long,
        thread: Thread,
        throwable: Throwable,
    ): String =
        buildString {
            appendLine("Mo'men POS crash report")
            appendLine("time: ${lineStamp.format(now)}")
            appendLine("app: ${context.appVersion}")
            appendLine("android: API ${context.androidSdk}")
            appendLine("device: ${LogSanitizer.sanitize(context.deviceModel)}")
            appendLine("thread: ${LogSanitizer.sanitize(thread.name)}")
            appendLine()
            appendLine(LogSanitizer.describe(throwable))
        }

    companion object {
        /** مجلد تقارير الانهيار داخل `filesDir`. */
        const val CRASH_DIR_NAME = "crashes"

        const val DEFAULT_MAX_REPORTS = 5
        private const val FILE_PREFIX = "crash-"
        private const val FILE_SUFFIX = ".txt"
        private const val FILE_STAMP_PATTERN = "yyyyMMdd-HHmmss-SSS"
        private const val LINE_STAMP_PATTERN = "yyyy-MM-dd HH:mm:ss.SSS"

        /** تقارير الانهيار في [dir] من الأحدث إلى الأقدم، دون الحاجة إلى نسخة من الصنف (للتصدير). */
        fun reportFilesIn(dir: File): List<File> {
            val files = dir.listFiles { file -> isReportFile(file) }.orEmpty()
            return files.sortedByDescending { it.name }
        }

        private fun isReportFile(file: File): Boolean = file.isFile && file.name.startsWith(FILE_PREFIX) && file.name.endsWith(FILE_SUFFIX)
    }
}

/**
 * معالج الاستثناءات غير الملتقطة (خطة 5.2): يكتب تقرير [reporter] ثم يسلّم دائمًا للمعالج السابق [previous]
 * (معالج أندرويد الافتراضي)، فيبقى سلوك الانهيار كما هو: العملية تُغلق وتظهر رسالة النظام المعتادة.
 * التسليم داخل `finally` فلا يمنعه أي خطأ يقع أثناء كتابة التقرير.
 */
class CrashHandler(
    private val reporter: CrashReporter,
    private val previous: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(
        thread: Thread,
        throwable: Throwable,
    ) {
        try {
            reporter.report(thread, throwable)
        } finally {
            previous?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        /** يثبّت المعالج كمعالج افتراضي للعملية. استدعاؤه ثانيةً لا يلفّه مرتين. */
        fun install(reporter: CrashReporter) {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current !is CrashHandler) {
                Thread.setDefaultUncaughtExceptionHandler(CrashHandler(reporter, current))
            }
        }
    }
}
