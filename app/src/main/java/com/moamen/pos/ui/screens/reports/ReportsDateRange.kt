package com.moamen.pos.ui.screens.reports

import java.util.Calendar

enum class ReportDateFilterPreset(
    val labelAr: String,
) {
    TODAY("اليوم"),
    YESTERDAY("أمس"),
    LAST_7_DAYS("آخر 7 أيام"),
    THIS_MONTH("هذا الشهر"),
    LAST_MONTH("الشهر السابق"),
    ALL_TIME("جميع الأوقات"),
    CUSTOM("تخصيص تاريخ ووقت"),
}

// حساب بداية ونهاية الفترة لكل فلتر زمني (دالة خالصة بلا حالة واجهة)
fun reportFilterRange(
    preset: ReportDateFilterPreset,
    customStart: Long,
    customEnd: Long,
): Pair<Long, Long> {
    val now = Calendar.getInstance()
    return when (preset) {
        ReportDateFilterPreset.TODAY -> {
            val start =
                Calendar
                    .getInstance()
                    .apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
            val end =
                Calendar
                    .getInstance()
                    .apply {
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }.timeInMillis
            start to end
        }

        ReportDateFilterPreset.YESTERDAY -> {
            val start =
                Calendar
                    .getInstance()
                    .apply {
                        add(Calendar.DAY_OF_YEAR, -1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
            val end =
                Calendar
                    .getInstance()
                    .apply {
                        add(Calendar.DAY_OF_YEAR, -1)
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }.timeInMillis
            start to end
        }

        ReportDateFilterPreset.LAST_7_DAYS -> {
            val start =
                Calendar
                    .getInstance()
                    .apply {
                        add(Calendar.DAY_OF_YEAR, -6)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
            val end =
                Calendar
                    .getInstance()
                    .apply {
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }.timeInMillis
            start to end
        }

        ReportDateFilterPreset.THIS_MONTH -> {
            val start =
                Calendar
                    .getInstance()
                    .apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
            val end =
                Calendar
                    .getInstance()
                    .apply {
                        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }.timeInMillis
            start to end
        }

        ReportDateFilterPreset.LAST_MONTH -> {
            val start =
                Calendar
                    .getInstance()
                    .apply {
                        add(Calendar.MONTH, -1)
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
            val end =
                Calendar
                    .getInstance()
                    .apply {
                        add(Calendar.MONTH, -1)
                        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }.timeInMillis
            start to end
        }

        ReportDateFilterPreset.ALL_TIME -> {
            0L to Long.MAX_VALUE
        }

        ReportDateFilterPreset.CUSTOM -> {
            customStart to customEnd
        }
    }
}

// بداية ونهاية اليوم الحالي (القيم الابتدائية للمدى المخصص)
internal fun reportTodayBounds(): Pair<Long, Long> {
    val calStart =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    val calEnd =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
    return calStart.timeInMillis to calEnd.timeInMillis
}

// بداية اليوم (00:00:00.000) الذي يقع فيه الوقت المعطى
internal fun reportStartOfDay(millis: Long): Long =
    Calendar
        .getInstance()
        .apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

// نهاية اليوم (23:59:59.999) الذي يقع فيه الوقت المعطى
internal fun reportEndOfDay(millis: Long): Long =
    Calendar
        .getInstance()
        .apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

// منتقي التاريخ يعطي سنة وشهرًا (0-11) ويومًا؛ نحوّلها إلى وقت داخل ذلك اليوم
internal fun reportMillisOfDate(
    year: Int,
    month: Int,
    day: Int,
): Long =
    Calendar
        .getInstance()
        .apply {
            set(year, month, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

/**
 * يطبّق يومًا اختاره المستخدم من منتقي «من» أو «إلى» على الفترة الحالية.
 * «من» يبدأ من بداية اليوم، و«إلى» ينتهي بنهايته؛ وإن عكس الاختيار الترتيب يُضبط الطرف الآخر على اليوم نفسه.
 * البداية 0 (من البداية) والنهاية Long.MAX_VALUE (حتى الآن) تبقيان كما هما ما لم يتعارضا مع الاختيار.
 */
internal fun reportRangeAfterPicking(
    isStart: Boolean,
    pickedDayMillis: Long,
    currentStart: Long,
    currentEnd: Long,
): Pair<Long, Long> =
    if (isStart) {
        val newStart = reportStartOfDay(pickedDayMillis)
        val newEnd = if (currentEnd < newStart) reportEndOfDay(pickedDayMillis) else currentEnd
        newStart to newEnd
    } else {
        val newEnd = reportEndOfDay(pickedDayMillis)
        val newStart = if (currentStart > newEnd) reportStartOfDay(pickedDayMillis) else currentStart
        newStart to newEnd
    }
