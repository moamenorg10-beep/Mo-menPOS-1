package com.moamen.pos.util

import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.util.Locale

/**
 * يجمع ملف التشخيص (خطة 5.3): نص واحد فيه معلومات الإصدار والجهاز، ثم تقارير الانهيار (الأحدث أولًا)،
 * ثم ملفات سجل التطبيق (الأقدم أولًا ليُقرأ بترتيبه الزمني). يرسله المستخدم بنفسه للدعم الفني؛ التطبيق لا يرسل شيئًا.
 *
 * محتوى الملفات محجوب أصلًا وقت كتابتها ([LogSanitizer])، ولا يُمرَّر هنا عليه ثانيةً لأن الحاجب يعتبر التاريخ
 * الكامل (`2026-11-13`) رقمًا طويلًا فيُفسد أوقات الأسطر. فقط طراز الجهاز واسم الملف يمرّان منه.
 * الحجم الأقصى نظريًا نحو 1 ميغابايت (3 ملفات سجل بـ 256 كيلوبايت وخمسة تقارير انهيار).
 */
class DiagnosticsExporter(
    private val logDir: File,
    private val crashDir: File,
    private val context: CrashContext,
    private val clock: () -> Long = System::currentTimeMillis,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    private val lineStamp = AppDateFormatter(LINE_STAMP_PATTERN, Locale.US, zone)
    private val nameStamp = AppDateFormatter(NAME_STAMP_PATTERN, Locale.US, zone)

    /** اسم الملف المقترح عند الحفظ، مثل `momenpos-diagnostics-20261113-120000.txt`. */
    fun suggestedFileName(): String = FILE_PREFIX + nameStamp.format(clock()) + FILE_SUFFIX

    /** نص ملف التشخيص كاملًا. لا يرمي استثناءً: الملف الذي تتعذر قراءته يُكتب مكانه سطر يوضح ذلك. */
    fun build(): String {
        val crashes = CrashReporter.reportFilesIn(crashDir)
        val logs = RollingFileLogSink.logFilesIn(logDir).reversed()
        return buildString {
            appendHeader()
            appendSection("crash reports (newest first)", crashes)
            appendSection("app log (oldest first)", logs)
        }
    }

    private fun StringBuilder.appendHeader() {
        appendLine("Mo'men POS diagnostics")
        appendLine("generated: ${lineStamp.format(clock())}")
        appendLine("app: ${context.appVersion}")
        appendLine("android: API ${context.androidSdk}")
        appendLine("device: ${LogSanitizer.sanitize(context.deviceModel)}")
        appendLine()
    }

    private fun StringBuilder.appendSection(
        title: String,
        files: List<File>,
    ) {
        appendLine("== $title: ${files.size} file(s) ==")
        appendLine()
        for (file in files) {
            appendLine("--- ${file.name} ---")
            appendLine(readText(file).trimEnd())
            appendLine()
        }
    }

    private fun readText(file: File): String =
        try {
            file.readText(Charsets.UTF_8)
        } catch (_: IOException) {
            // الملف قد يُدوَّر أو يُحذف أثناء القراءة؛ يكفي أن يظهر في التقرير أنه تعذّرت قراءته.
            UNREADABLE
        }

    private companion object {
        const val FILE_PREFIX = "momenpos-diagnostics-"
        const val FILE_SUFFIX = ".txt"
        const val NAME_STAMP_PATTERN = "yyyyMMdd-HHmmss"
        const val LINE_STAMP_PATTERN = "yyyy-MM-dd HH:mm:ss"
        const val UNREADABLE = "(unreadable)"
    }
}
