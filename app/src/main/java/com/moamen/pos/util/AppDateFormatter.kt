package com.moamen.pos.util

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * المنسّق الوحيد للتواريخ في التطبيق (المرحلة 4.2). يحلّ محل `SimpleDateFormat`:
 *  - آمن مع الخيوط: `DateTimeFormatter` غير قابل للتعديل، فيمكن مشاركة النسخة بين الخيوط.
 *  - اللغة إلزامية في الـ constructor (لا اعتماد ضمني على Locale الجهاز).
 *  - المنطقة الزمنية صريحة: الافتراضي منطقة الجهاز وقت الإنشاء، ويمكن تمرير منطقة أخرى (مثل UTC).
 *  - التواريخ تُخزَّن في القاعدة كـ epoch بالمللي ثانية، وهذا الصنف يحوّلها للعرض فقط.
 *
 * الأرقام تتبع لغة المنسّق (`DecimalStyle.of(locale)`) تماماً كما كان يفعل `SimpleDateFormat`.
 */
class AppDateFormatter(
    pattern: String,
    locale: Locale,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    constructor(pattern: String, locale: Locale, timeZone: TimeZone) : this(pattern, locale, timeZone.toZoneId())

    private val formatter: DateTimeFormatter =
        DateTimeFormatter
            .ofPattern(pattern, locale)
            .withDecimalStyle(DecimalStyle.of(locale))
            .withZone(zone)

    fun format(epochMillis: Long): String = formatter.format(Instant.ofEpochMilli(epochMillis))

    fun format(date: Date): String = format(date.time)

    /**
     * يقرأ نصاً يحمل التاريخ والوقت (ومعه المنطقة إن وُجدت في النص، وإلا منطقة المنسّق).
     * يرجع null إذا لم يطابق النص النمط أو لم يكن فيه وقت (نمط تاريخ فقط).
     */
    fun parseToEpochMillis(text: String): Long? =
        try {
            Instant.from(formatter.parse(text)).toEpochMilli()
        } catch (_: DateTimeException) {
            null
        }

    /** يقرأ تاريخاً بلا وقت (مثل `2026/11/12`) ويرجع بداية ذلك اليوم بمنطقة المنسّق، أو null إن لم يطابق النمط. */
    fun parseStartOfDayMillis(text: String): Long? =
        try {
            LocalDate
                .from(formatter.parse(text))
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeException) {
            null
        }

    companion object {
        /** منطقة UTC الصريحة للتواريخ المتبادلة مع الخوادم. */
        val UTC: ZoneId = ZoneId.of("UTC")
    }
}
