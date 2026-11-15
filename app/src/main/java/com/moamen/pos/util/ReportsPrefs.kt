package com.moamen.pos.util

import android.content.Context

/** الفترة التي حفظها المستخدم كافتراضية لصفحة الاستعلامات. [presetName] اسم عنصر ReportDateFilterPreset. */
data class SavedReportPeriod(
    val presetName: String,
    val startMillis: Long,
    val endMillis: Long,
)

/**
 * تفضيلات صفحة الاستعلامات (الفترة الافتراضية، حالة المفاتيح داخل الصفوف، طريقة الدفع في الصندوق).
 * ملف تفضيلات مستقل عن إعدادات التطبيق: لا يغيّر مخطط قاعدة البيانات ولا يدخل النسخ الاحتياطي،
 * ويُمسح مع إعادة ضبط المصنع عبر [AppSettingsManager.clearAll].
 */
object ReportsPrefs {
    const val PREFS_NAME = "momen_pos_reports_prefs"

    private const val KEY_PERIOD_PRESET = "period_preset"
    private const val KEY_PERIOD_START = "period_start"
    private const val KEY_PERIOD_END = "period_end"
    private const val KEY_CASH_METHOD = "cash_method"
    private const val OPTION_PREFIX = "option."

    fun loadPeriod(context: Context): SavedReportPeriod? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val preset = prefs.getString(KEY_PERIOD_PRESET, null) ?: return null
        return SavedReportPeriod(
            presetName = preset,
            startMillis = prefs.getLong(KEY_PERIOD_START, 0L),
            endMillis = prefs.getLong(KEY_PERIOD_END, 0L),
        )
    }

    fun savePeriod(
        context: Context,
        period: SavedReportPeriod,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PERIOD_PRESET, period.presetName)
            .putLong(KEY_PERIOD_START, period.startMillis)
            .putLong(KEY_PERIOD_END, period.endMillis)
            .apply()
    }

    /** [stateKey] بصيغة "<reportId>.<optionKey>" (انظر reportOptionStateKey). */
    fun getOption(
        context: Context,
        stateKey: String,
        default: Boolean,
    ): Boolean = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(OPTION_PREFIX + stateKey, default)

    fun setOption(
        context: Context,
        stateKey: String,
        value: Boolean,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(OPTION_PREFIX + stateKey, value)
            .apply()
    }

    fun getCashMethodName(context: Context): String? = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_CASH_METHOD, null)

    fun setCashMethodName(
        context: Context,
        name: String,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CASH_METHOD, name)
            .apply()
    }

    fun clear(context: Context) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
