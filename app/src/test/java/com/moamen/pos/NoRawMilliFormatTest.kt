package com.moamen.pos

import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * حارس P2-05: يمنع تنسيق قيمة مال أو كمية من نوع Long بصيغة "%.Nf" مباشرة، لأن
 * String.format("%.2f", <Long>) يرمي IllegalFormatConversionException وقت العرض.
 *
 * القاعدة (عامة، لا تعتمد على أسماء حقول): أي سطر في app/src/main/java يحوي format( و"%.N"
 * يجب أن يكون عدد مواصفات الفاصلة العشرية فيه <= عدد القيم المحوَّلة فيه، والقيمة المحوَّلة هي:
 *  - ناتج Qty.toDouble( أو Money.costToPounds( أو Money.toPounds(
 *  - أو معرّف Double صريح مسجّل في [doubleTyped] (نسب مئوية وحقول إدخال).
 * الاستثناء الوحيد: Money.kt لأنه المنسّق المركزي.
 * للمال والكميات استخدم Money.format و Money.formatCost و Qty.format.
 */
class NoRawMilliFormatTest {
    private val floatSpec = Regex("%[-+0 ,#(]*\\d*\\.\\d+[fFeEgG]")
    private val safeConverter = Regex("(?:Qty\\.toDouble|Money\\.costToPounds|Money\\.toPounds)\\(")

    // معرّفات من نوع Double فعلاً (ليست مبالغ Long). أي إضافة هنا تحتاج مبرراً في المراجعة.
    private val doubleTyped: Map<String, Set<String>> =
        mapOf(
            "ReportsScreen.kt" to setOf("grossMargin"),
            "RecipeEngineScreen.kt" to setOf("profitPercent"),
            // totalRefundCalculated: ناتج الدالة المحمَّلة بـ Map<Long, Int> فيرجع Double؛ تُنظَّف في P6-02.
            "ReturnsScreen.kt" to setOf("selectedQty", "totalRefundCalculated"),
        )

    private val centralFormatters = setOf("Money.kt")

    /** أرقام الأسطر (تبدأ من 1) التي تحوي تنسيقاً خاماً مخالفاً. */
    private fun rawFormatLines(
        fileName: String,
        lines: List<String>,
    ): List<Int> {
        if (fileName in centralFormatters) return emptyList()
        val allowed = doubleTyped[fileName].orEmpty()
        val hits = mutableListOf<Int>()
        lines.forEachIndexed { index, line ->
            if (!line.contains("format(")) return@forEachIndexed
            val specs = floatSpec.findAll(line).count()
            if (specs == 0) return@forEachIndexed
            val converted =
                safeConverter.findAll(line).count() +
                    allowed.sumOf { id -> Regex("\\b" + id + "\\b").findAll(line).count() }
            if (converted < specs) hits.add(index + 1)
        }
        return hits
    }

    @Test
    fun noRawFloatFormatOnMoneyOrQuantityFields() {
        val baseDir = if (File("src/main/java").exists()) File("src/main/java") else File("app/src/main/java")
        assertTrue("Source directory not found: ${baseDir.absolutePath}", baseDir.exists())
        val sources = baseDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("No Kotlin sources were scanned under ${baseDir.absolutePath}", sources.isNotEmpty())

        val hits =
            sources.flatMap { file ->
                rawFormatLines(file.name, file.readLines()).map { line -> file.name + ":" + line }
            }
        assertTrue(
            "Raw %.N formatting on a value that is not converted via Money/Qty " +
                "(use Money.format / Money.formatCost / Qty.format): $hits",
            hits.isEmpty(),
        )
    }

    /**
     * المرحلة 8: ملفات التصدير والطباعة الجديدة يجب أن تكون ضمن ما يفحصه الحارس (يفحص كل ملفات main تلقائيًا)،
     * وخالية من أي تنسيق خام للمبالغ: كل أرقامها تمر عبر Money.format أو تصل منسّقة من المُنشئات.
     */
    @Test
    fun phase8ExportFilesAreScannedAndClean() {
        val baseDir = if (File("src/main/java").exists()) File("src/main/java") else File("app/src/main/java")
        val sources = baseDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val names = sources.map { it.name }.toSet()
        val phase8Files =
            listOf(
                "ReportExporter.kt",
                "ReportRenderer.kt",
                "ReportExportDialog.kt",
                "ExportSourceReports.kt",
                "ReportBuilders.kt",
            )
        phase8Files.forEach { assertTrue("$it غير موجود ضمن المصادر المفحوصة", it in names) }
        val hits =
            sources.filter { it.name in phase8Files }.flatMap { file ->
                rawFormatLines(file.name, file.readLines()).map { line -> file.name + ":" + line }
            }
        assertTrue("تنسيق خام في ملفات المرحلة 8: $hits", hits.isEmpty())
    }

    @Test
    fun detectorFlagsRawLongFormats() {
        val bad =
            listOf(
                """text = String.format(Locale.US, "%.2f", inv.paidAmount)""",
                """text = String.format(Locale.US, "%.1f", tx.amount)""",
                """val s = "%.2f".format(addon.price)""",
                """String.format(Locale.US, "%.1f / %.1f", Qty.toDouble(a.qty), b.qty)""",
            )
        bad.forEach { sample ->
            assertEquals("should be flagged: $sample", listOf(1), rawFormatLines("AnyScreen.kt", listOf(sample)))
        }
    }

    @Test
    fun detectorAcceptsConvertedValuesAndNonDecimalSpecs() {
        val ok =
            listOf(
                """String.format(Locale.US, "%.1f", Qty.toDouble(it.stockQuantity))""",
                """String.format(Locale.US, "%.3f", Money.costToPounds(item.unitCost))""",
                """String.format(Locale.US, "%.2f", Money.toPounds(orderItem.unitPrice))""",
                """String.format(Locale.US, "%.3f / %.1f", Money.costToPounds(c), Qty.toDouble(q))""",
                """String.format(Locale.US, "%04d/%02d/%02d", year, month + 1, day)""",
                """Money.format(inv.paidAmount)""",
            )
        ok.forEach { sample ->
            assertEquals("should be accepted: $sample", emptyList<Int>(), rawFormatLines("AnyScreen.kt", listOf(sample)))
        }
    }

    @Test
    fun doubleAllowlistIsPerFileAndMoneyKtIsExempt() {
        val ratio = listOf("""String.format(Locale.US, "%.1f", grossMargin)""")
        assertEquals(emptyList<Int>(), rawFormatLines("ReportsScreen.kt", ratio))
        assertEquals(listOf(1), rawFormatLines("OtherScreen.kt", ratio))

        val central = listOf("""String.format(Locale.US, "%.2f", pounds)""")
        assertEquals(emptyList<Int>(), rawFormatLines("Money.kt", central))
        assertEquals(listOf(1), rawFormatLines("Qty.kt", central))
    }
}
