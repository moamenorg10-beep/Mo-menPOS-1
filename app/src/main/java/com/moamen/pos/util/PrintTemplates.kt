package com.moamen.pos.util

/**
 * قالب المستند حسب حجم الورق (خطة محطات الطباعة، المرحلة 7):
 * - [COMPACT]: مضغوط للحراري 58 و80 مم (صورة Raster بأعمدة قليلة أو بطاقات مكدّسة).
 * - [FULL]: كامل لـ A4 (صفحات PDF بكل الأعمدة وترويسة الجدول متكررة وترقيم الصفحات).
 */
enum class PrintTemplate { COMPACT, FULL }

/** اختيار القالب وقاعدة العرض الآمن للمستندات العريضة (دوال نقية بدون Android). */
object PrintTemplates {
    /** A4 ياخد القالب الكامل، وأي عرض تاني (58 و80 مم) المضغوط. */
    fun forPaperWidth(paperWidth: Int): PrintTemplate = if (paperWidth == PrintStation.PAPER_A4) PrintTemplate.FULL else PrintTemplate.COMPACT

    /**
     * هل جدول بـ[columnCount] عمود عريض على الورق الحراري بعرض [widthPx] نقطة؟
     * نفس قاعدة `ReportExporter.thermalLayout`: 58 مم (384 نقطة) بيتسع لـ3 أعمدة، و80 مم لـ4.
     * العريض بيتطبع بطاقات مكدّسة بكل أعمدته من غير قطع، ومعاه تنبيه إن A4 أفضل.
     */
    fun isWideForThermal(
        columnCount: Int,
        widthPx: Int,
    ): Boolean = columnCount > thermalColumnCapacity(widthPx)

    /** أقصى عدد أعمدة بيتسع في جدول حراري بعرض [widthPx] نقطة. */
    fun thermalColumnCapacity(widthPx: Int): Int = if (widthPx >= WIDE_THERMAL_MIN_PX) WIDE_THERMAL_COLUMNS else NARROW_THERMAL_COLUMNS

    private const val WIDE_THERMAL_MIN_PX = 500
    private const val WIDE_THERMAL_COLUMNS = 4
    private const val NARROW_THERMAL_COLUMNS = 3
}
