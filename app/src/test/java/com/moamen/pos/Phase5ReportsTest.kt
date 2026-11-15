package com.moamen.pos

import com.moamen.pos.ui.screens.reports.InventoryReports
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.util.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** خطة صفحة الاستعلامات — المرحلة 5 (المخازن): الجرد والانتهاء (البيانات المزروعة وصفها في [Phase5ReportsFixture]). */
class Phase5ReportsTest : Phase5ReportsFixture() {
    // ------------------------------------------------------------------ كتالوج المرحلة

    @Test
    fun phase5BuildsSixRowsAllAsTables() {
        assertEquals(6, InventoryReports.BUILT_IDS.size)
        val phase5 = ReportCatalog.all.filter { it.phase == 5 }
        assertEquals(6, phase5.size)
        assertEquals(phase5.map { it.id }.toSet(), InventoryReports.BUILT_IDS)
        phase5.forEach { def ->
            assertTrue(InventoryReports.isBuilt(def))
            assertNull("${def.id} must not be a legacy view", def.legacyView)
        }
        assertEquals(listOf(ReportParam.CATEGORY), ReportCatalog.byId("inventory_for_category")!!.params)
        assertEquals(listOf(ReportParam.PRODUCT), ReportCatalog.byId("product_movement")!!.params)
    }

    @Test
    fun everyBuiltReportIsWellFormedOnAnEmptyDatabase() =
        runBlocking {
            InventoryReports.BUILT_IDS.forEach { id ->
                val params = ReportCatalog.byId(id)!!.params
                val t =
                    table(
                        id,
                        category = if (ReportParam.CATEGORY in params) "" else null,
                        productId = if (ReportParam.PRODUCT in params) 999L else null,
                    )
                assertTrue("$id not well formed", t.isWellFormed)
                assertEquals(ReportCatalog.byId(id)!!.titleAr, t.title)
            }
        }

    @Test
    fun parameterizedReportsAskForTheirParameter() =
        runBlocking {
            assertEquals("لم يُختر تصنيف", table("inventory_for_category").emptyMessage)
            assertEquals("لم يُختر منتج", table("product_movement").emptyMessage)
            assertEquals("المنتج غير موجود", table("product_movement", productId = 999L).emptyMessage)
        }

    // ------------------------------------------------------------------ جرد مخزني

    @Test
    fun stocktakeTotalEqualsTheInventoryValuationOfTheSummary() =
        runBlocking {
            seed()
            val expected = liveItems().sumOf { valueOf(it) }
            assertTrue(expected > 0L)

            val shown = table("inventory_stocktake")
            assertTrue(shown.isWellFormed)
            // المفتاح مطفأ: المتوفرة فقط (بلا الملح المنتهي والمادة المحذوفة)، والملخص على كل المواد
            assertEquals(listOf("حليب", "سكر", "فلفل"), shown.rows.map { it.cells[0] })
            assertEquals(5, shown.columns.size)
            assertEquals(money(expected), summary(shown, "إجمالي قيمة الجرد"))
            assertEquals(money(expected), shown.totals!!.cells[4])
            assertEquals("4", summary(shown, "عدد المواد"))
            assertEquals("1", summary(shown, "مواد منتهية"))
            assertEquals("1", summary(shown, "مواد منخفضة (دون حد التنبيه)"))
            assertTrue(shown.notes.any { it.contains("مخفي 1") })

            val all = table("inventory_stocktake", options = mapOf(InventoryReports.OPTION_SHOW_ALL to true))
            assertEquals(listOf("حليب", "سكر", "فلفل", "ملح"), all.rows.map { it.cells[0] })
            assertEquals(6, all.columns.size)
            assertEquals(listOf("متوفر", "متوفر", "منخفض", "منتهي"), all.rows.map { it.cells[5] })
            assertEquals(money(expected), all.totals!!.cells[4])
            assertEquals(money(expected), summary(all, "إجمالي قيمة الجرد"))
            // الصف: الكمية بوحدتها والتصنيف المعروض
            val sugar = all.rows.first { it.cells[0] == "سكر" }
            assertEquals("مواد جافة", sugar.cells[1])
            assertEquals("100 كجم", sugar.cells[2])
            assertEquals(Money.formatCost(c(10.0)), sugar.cells[3])
            assertEquals("بدون تصنيف", all.rows.first { it.cells[0] == "ملح" }.cells[1])
        }

    @Test
    fun stocktakeOfAnEmptyInventoryHasAClearMessage() =
        runBlocking {
            assertEquals("لا توجد مواد في المخزون", table("inventory_stocktake").emptyMessage)
            assertEquals("لا توجد مواد في المخزون", table("inventory_by_category").emptyMessage)
        }

    // ------------------------------------------------------------------ قيمة المخزون في ملخص الأرباح

    @Test
    fun profitSummaryInventoryValueIgnoresSoftDeletedItemsThatStillHaveStock() =
        runBlocking {
            seed()
            // مادة محذوفة منطقيًا (كما تفعل المزامنة) ورصيدها ما زال قائمًا: لا يجوز أن تدخل قيمة المخزون
            val ghost = newItem("شعير", "كجم", 4.0, 25.0, "مواد جافة")
            sqlExec("UPDATE stock_items SET deletedAt = 1 WHERE id = $ghost")
            val ghostValue = Money.costForQty(q(25.0), c(4.0))
            assertTrue(ghostValue > 0L)

            // القائمة كما تصل إلى الشاشة من التدفق نفسه (بمن فيها المحذوف)
            val all = dao.getAllIngredients().first()
            assertTrue(all.any { it.id == ghost && it.stockQuantity > 0L })

            val valuation = InventoryReports.stockValuation(all)
            assertEquals(liveItems().sumOf { valueOf(it) }, valuation)
            assertEquals(valuation + ghostValue, all.sumOf { valueOf(it) }) // الحساب القديم كان سيضيفه

            // وتطابق «إجمالي قيمة الجرد» في تقرير المخزون، فلا يختلف الرقمان
            val shown = table("inventory_stocktake", options = mapOf(InventoryReports.OPTION_SHOW_ALL to true))
            assertEquals(money(valuation), summary(shown, "إجمالي قيمة الجرد"))
            assertEquals(money(valuation), shown.totals!!.cells[4])
        }

    // ------------------------------------------------------------------ حسب التصنيف / لتصنيف

    @Test
    fun byCategoryGroupsItemsAndPutsUncategorizedLast() =
        runBlocking {
            seed()
            val items = liveItems()
            val total = items.sumOf { valueOf(it) }
            val t = table("inventory_by_category")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("ألبان", "مواد جافة", "بدون تصنيف"), t.rows.map { it.cells[0] })
            val dry = t.rows.first { it.cells[0] == "مواد جافة" }
            val dryValue = items.filter { it.category == "مواد جافة" }.sumOf { valueOf(it) }
            assertEquals("2", dry.cells[1])
            assertEquals("0", dry.cells[2])
            assertEquals("1", dry.cells[3]) // الفلفل منخفض
            assertEquals(money(dryValue), dry.cells[4])
            assertEquals(
                java.math.BigDecimal
                    .valueOf(dryValue)
                    .multiply(java.math.BigDecimal(100))
                    .divide(java.math.BigDecimal.valueOf(total), 1, java.math.RoundingMode.HALF_UP)
                    .toPlainString() + "%",
                dry.cells[5],
            )
            val none = t.rows.last()
            assertEquals("1", none.cells[1])
            assertEquals("1", none.cells[2]) // الملح منتهٍ
            assertEquals(money(total), t.totals!!.cells[4])
            assertEquals("4", t.totals!!.cells[1])
            assertEquals("2", summary(t, "عدد التصنيفات"))
            assertEquals(money(total), summary(t, "إجمالي قيمة الجرد"))
        }

    @Test
    fun forCategoryListsOnlyThatCategoryWithStatus() =
        runBlocking {
            seed()
            val items = liveItems()
            val dry = table("inventory_for_category", category = "مواد جافة")
            assertTrue(dry.isWellFormed)
            assertEquals(listOf("سكر", "فلفل"), dry.rows.map { it.cells[0] })
            assertEquals(listOf("متوفر", "منخفض"), dry.rows.map { it.cells[5] })
            assertEquals(money(items.filter { it.category == "مواد جافة" }.sumOf { valueOf(it) }), dry.totals!!.cells[4])
            assertEquals("مواد جافة", summary(dry, "التصنيف"))

            // بلا حساسية للحالة وبمسافات زائدة
            assertEquals(2, table("inventory_for_category", category = " مواد جافة ").rows.size)

            val none = table("inventory_for_category", category = "")
            assertEquals(listOf("ملح"), none.rows.map { it.cells[0] })
            assertEquals("بدون تصنيف", summary(none, "التصنيف"))
            assertEquals("منتهي", none.rows.single().cells[5])

            val missing = table("inventory_for_category", category = "لا وجود له")
            assertTrue(missing.rows.isEmpty())
            assertTrue(missing.emptyMessage.contains("لا وجود له"))
        }

    // ------------------------------------------------------------------ حسب تاريخ الانتهاء

    @Test
    fun expiryListsBatchItemsNearestFirstWithStates() =
        runBlocking {
            seed()
            val t = table("products_by_expiry")
            assertTrue(t.isWellFormed)
            // المنتهية أولًا ثم اليوم ثم القريبة ثم السارية؛ بلا دفعة بلا تاريخ ولا مادة غير BATCH
            assertEquals(listOf("B1", "B5", "B2", "B3"), t.rows.map { it.cells[1] })
            assertEquals(listOf("2026-10-08", "2026-10-11", "2026-10-20", "2027-03-01"), t.rows.map { it.cells[2] })
            val farDays = ChronoUnit.DAYS.between(LocalDate.of(2026, 10, 11), LocalDate.of(2027, 3, 1))
            assertEquals(listOf("منذ 3 يوم", "اليوم", "9 يوم", "$farDays يوم"), t.rows.map { it.cells[3] })
            assertEquals(
                listOf("منتهية الصلاحية", "تنتهي اليوم", "قريبة الانتهاء", "سارية"),
                t.rows.map { it.cells[6] },
            )
            assertEquals("5 لتر", t.rows[0].cells[4])
            assertEquals("حليب", t.rows[0].cells[0])

            val batches = dao.getAllStockBatchesSync().filter { it.expiryDate.isNotEmpty() }
            assertEquals(4, batches.size)
            val expectedTotal = batches.sumOf { Money.costForQty(it.qtyRemaining, it.unitCostMilli) }
            assertEquals(money(expectedTotal), t.totals!!.cells[5])
            assertEquals(4, t.summary.size)
            assertTrue(t.summary[0].label.startsWith("منتهية الصلاحية (1)"))
            assertTrue(t.notes.any { it.contains("1 دفعة بلا تاريخ انتهاء") })
            assertTrue(t.notes.any { it.contains("2026/10/11") })
        }

    @Test
    fun expiryOfNothingHasAClearMessage() =
        runBlocking {
            assertEquals("لا توجد دفعات بتاريخ انتهاء", table("products_by_expiry").emptyMessage)
        }

    @Test
    fun expiryDateParsingRejectsInvalidDates() {
        assertNull(InventoryReports.expiryDayStart("2026-13-40", zone))
        assertNull(InventoryReports.expiryDayStart("", zone))
        assertNull(InventoryReports.expiryDayStart("غدا", zone))
        assertEquals(at(8, 0), InventoryReports.expiryDayStart("2026-10-08", zone))
    }
}
