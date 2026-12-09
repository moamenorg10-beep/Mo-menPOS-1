package com.moamen.pos.util

/**
 * نموذج مستند الطباعة (نقي، بدون Android): قائمة أسطر وصفية بتتحوّل لصورة في [DocumentBitmapRenderer] وبعدين لأوامر
 * Raster في [ImagePrint].
 *
 * ده الأساس الوحيد لطباعة أي مستند غير الجداول: بون المطبخ، ملصق الباركود، فاتورة العميل بشكل النص، إشعار المرتجع،
 * تقارير الوردية. المستند بيتوصّف مرة واحدة هنا، والصورة هي اللي بتتطبع، فمفيش كود صفحة ولا تشكيل حروف ولا عكس كلمات
 * يختلف من طابعة لطابعة (58 أو 80، بلوتوث أو شبكة أو USB): الطابعة بتستقبل نقط بس.
 *
 * الاتجاه من اليمين لليسار دايماً. [DocAlign.RIGHT] = بداية السطر في العربي.
 */

private const val SMALL_DOTS = 18f
private const val NORMAL_DOTS = 22f
private const val LARGE_DOTS = 30f
private const val XLARGE_DOTS = 40f

/** فراغ رأسي صغير بين بلوك وآخر (بالنقطة لعرض 384). */
internal const val GAP_SMALL = 4

/** فراغ رأسي في ختام المستند أو بين أقسامه (بالنقطة لعرض 384). */
internal const val GAP_SECTION = 12

/** حجم الخط بالنقطة لعرض 384 نقطة (ورق 58mm). بيتكبّر بنسبة عرض الورق، فالحجم الفعلي على الورق ثابت. */
enum class DocSize(
    val dots: Float,
) {
    SMALL(SMALL_DOTS),
    NORMAL(NORMAL_DOTS),
    LARGE(LARGE_DOTS),
    XLARGE(XLARGE_DOTS),
}

/** محاذاة النص. RIGHT هي بداية السطر في الاتجاه من اليمين لليسار. */
enum class DocAlign { RIGHT, CENTER, LEFT }

/** شكل الخط الفاصل: رفيع، متقطع (بين البنود)، أو مزدوج (بداية ونهاية المستند). */
enum class RuleKind { THIN, DASHED, DOUBLE }

/** تنسيق سطر نص. [inset] إزاحة من جهة البداية (يمين) بالنقطة لعرض 384. */
data class DocStyle(
    val size: DocSize = DocSize.NORMAL,
    val bold: Boolean = false,
    val align: DocAlign = DocAlign.RIGHT,
    val inset: Int = 0,
)

/**
 * خلية في صف أعمدة. [weight] نسبة عرضها من الصف. الخلية الأولى في القائمة هي اليمنى. [size] لو null بتاخد حجم الصف.
 * [shrink] للأرقام القصيرة: الخط بيصغر لحد ما الرقم يكفي في سطر، وغير كده (اسم الصنف) النص بيلتف على أسطر.
 */
data class DocCell(
    val text: String,
    val weight: Float,
    val align: DocAlign = DocAlign.RIGHT,
    val bold: Boolean = false,
    val size: DocSize? = null,
    val shrink: Boolean = false,
)

sealed interface DocLine {
    /** نص بيلتف على أكتر من سطر لو طويل. */
    data class Text(
        val text: String,
        val style: DocStyle = DocStyle(),
    ) : DocLine

    /** شريط أسود بنص أبيض (عنوان المستند أو رقم الطاولة). */
    data class Banner(
        val text: String,
        val size: DocSize = DocSize.LARGE,
    ) : DocLine

    /**
     * [label] على اليمين و[value] على الشمال في نفس السطر، ولو مش داخلين مع بعض بينزلوا سطرين.
     * [inset] إزاحة من جهة اليمين بالنقطة لعرض 384 (بنود تحت عنوان قسم).
     */
    data class LabelValue(
        val label: String,
        val value: String,
        val size: DocSize = DocSize.NORMAL,
        val inset: Int = 0,
    ) : DocLine

    /** صف أعمدة (جدول الأصناف). */
    data class Columns(
        val cells: List<DocCell>,
        val size: DocSize = DocSize.NORMAL,
    ) : DocLine

    data class Rule(
        val kind: RuleKind,
    ) : DocLine

    /** مسافة فاضية بالنقطة لعرض 384. */
    data class Gap(
        val dots: Int = 8,
    ) : DocLine

    /** باركود Code128 ورقمه تحته. القيمة غير القابلة للترميز بتتطبع نص بس. */
    data class Barcode(
        val value: String,
    ) : DocLine

    /** شعار المحل من ملف ([path])، بيتخطى لو الملف مش موجود. */
    data class Logo(
        val path: String,
    ) : DocLine
}

class PrintDocument(
    val lines: List<DocLine>,
) {
    /** كل نصوص المستند سطراً سطراً (للاختبارات والمقارنة). الأعمدة بتتجمع بمسافات، والباركود برقمه. */
    fun plainLines(): List<String> =
        lines.mapNotNull { line ->
            when (line) {
                is DocLine.Text -> line.text
                is DocLine.Banner -> line.text
                is DocLine.LabelValue -> "${line.label}: ${line.value}"
                is DocLine.Columns -> line.cells.joinToString(" ") { it.text }
                is DocLine.Barcode -> line.value
                is DocLine.Rule, is DocLine.Gap, is DocLine.Logo -> null
            }
        }

    fun plainText(): String = plainLines().joinToString("\n")
}

/** بنّاء مختصر للمستندات. */
class DocBuilder {
    private val lines = mutableListOf<DocLine>()

    fun text(
        text: String,
        size: DocSize = DocSize.NORMAL,
        bold: Boolean = false,
        align: DocAlign = DocAlign.RIGHT,
        inset: Int = 0,
    ) = apply { lines += DocLine.Text(text, DocStyle(size, bold, align, inset)) }

    fun center(
        text: String,
        size: DocSize = DocSize.NORMAL,
        bold: Boolean = false,
    ) = text(text, size, bold, DocAlign.CENTER)

    fun banner(
        text: String,
        size: DocSize = DocSize.LARGE,
    ) = apply { lines += DocLine.Banner(text, size) }

    fun pair(
        label: String,
        value: String,
        size: DocSize = DocSize.NORMAL,
        inset: Int = 0,
    ) = apply { lines += DocLine.LabelValue(label, value, size, inset) }

    fun row(
        vararg cells: DocCell,
        size: DocSize = DocSize.NORMAL,
    ) = apply { lines += DocLine.Columns(cells.toList(), size) }

    fun rule(kind: RuleKind = RuleKind.THIN) = apply { lines += DocLine.Rule(kind) }

    fun gap(dots: Int = 8) = apply { lines += DocLine.Gap(dots) }

    fun barcode(value: String) = apply { lines += DocLine.Barcode(value) }

    fun logo(path: String) = apply { lines += DocLine.Logo(path) }

    fun build(): PrintDocument = PrintDocument(lines.toList())
}

/** يبني مستنداً بصيغة DSL: `printDocument { center("..."); rule() }`. */
inline fun printDocument(block: DocBuilder.() -> Unit): PrintDocument = DocBuilder().apply(block).build()
