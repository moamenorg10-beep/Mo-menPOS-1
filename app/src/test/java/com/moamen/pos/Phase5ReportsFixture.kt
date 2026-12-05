package com.moamen.pos

import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.screens.reports.InventoryReports
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportFormats
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.ui.screens.reports.ReportParamValue
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.util.Money
import org.junit.Assert.assertTrue
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * خطة صفحة الاستعلامات — المرحلة 5 (المخازن): اختبار كل تقرير على بيانات مزروعة بحركات مخزون حقيقية (stockIn/stockOut/recordWaste)
 * ثم تثبيت أوقات الحركات يدويًا ليكون اختبار حدود الفترة حتميًا. المنطقة الزمنية ثابتة (GMT+3). الفترة: 10 و11 أكتوبر 2026،
 * و«اليوم» لتقرير الانتهاء = 11 أكتوبر 2026 12:00.
 *
 * سكر (A، «مواد جافة»، كجم، تكلفة 10): افتتاحي 100 يوم 5 · بيع 10 يوم 6 (الرصيد قبل الفترة 90) · شراء 50 يوم 10 09:00 ·
 *   تالف 5 يوم 10 10:00 ("كسر"، المستخدم أحمد) · بيع 20 يوم 11 09:00 (رصيد نهاية الفترة 115) · بيع 15 يوم 12 → الرصيد الحالي 100.
 * حليب (B، «ألبان»، BATCH): خمس دفعات: منتهية 2026-10-08 (5)، تنتهي اليوم 2026-10-11 (1)، قريبة 2026-10-20 (10)،
 *   سارية 2027-03-01 (8)، بلا تاريخ (2).
 * ملح (C): بلا تصنيف، الكمية 0. فلفل (D، «مواد جافة»، تكلفة 40، حد التنبيه 5): افتتاحي 3 · تالف 1 يوم 11 · تالف 1 يوم 12 → 1.
 * مادة محذوفة منطقيًا (E): لا تظهر في أي تقرير.
 */
abstract class Phase5ReportsFixture : StockTestBase() {
    protected val zone = TimeZone.getTimeZone("GMT+03:00")
    protected val formats = ReportFormats(zone)

    protected fun at(
        day: Int,
        hour: Int,
        minute: Int = 0,
    ): Long {
        val cal = GregorianCalendar(zone)
        cal.clear()
        cal.set(2026, java.util.Calendar.OCTOBER, day, hour, minute, 0)
        return cal.timeInMillis
    }

    protected val from get() = at(10, 0)
    protected val to get() = at(11, 23, 59) + 59_999
    protected val now get() = at(11, 12)

    protected var a = 0L
    protected var b = 0L
    protected var salt = 0L
    protected var pepper = 0L
    protected var removed = 0L
    protected var userId = 0L
    protected var marker = 0L

    protected fun sqlExec(sql: String) = db.openHelper.writableDatabase.execSQL(sql)

    protected fun maxMovementId(): Long =
        db.openHelper.readableDatabase.query("SELECT COALESCE(MAX(id),0) FROM stock_movements").use {
            it.moveToFirst()
            it.getLong(0)
        }

    /** يثبّت وقت كل الحركات المضافة منذ آخر تثبيت. */
    protected fun stamp(at: Long) {
        sqlExec("UPDATE stock_movements SET createdAt = $at WHERE id > $marker")
        marker = maxMovementId()
    }

    protected suspend fun newItem(
        name: String,
        unit: String,
        cost: Double,
        qty: Double,
        category: String = "",
        tracking: String = "SIMPLE",
        minAlert: Double = 0.0,
        batch: String = "",
        expiry: String = "",
    ): Long =
        dao.createStockItemWithOpening(
            StockItem(
                name = name,
                unit = unit,
                costPerUnitMilli = Money.costFromPounds(cost),
                stockQuantity = 0L,
                minStockAlert = q(minAlert),
                trackingMode = tracking,
                category = category,
            ),
            q(qty),
            batch,
            expiry,
        )

    protected suspend fun seed() {
        userId = dao.insertUser(User(username = "u1", displayName = "أحمد", passwordHash = "x"))
        marker = maxMovementId()

        a = newItem("سكر", "كجم", 10.0, 100.0, "مواد جافة")
        stamp(at(5, 12))
        assertTrue(dao.stockOut(a, q(10.0), "SALE", "ORDER", 1L, false))
        stamp(at(6, 12))
        assertTrue(dao.stockIn(a, q(50.0), c(10.0), "PURCHASE", "MANUAL", 0L))
        stamp(at(10, 9))
        assertTrue(dao.recordWaste(a, q(5.0), "كسر", userId))
        stamp(at(10, 10))
        assertTrue(dao.stockOut(a, q(20.0), "SALE", "ORDER", 2L, false))
        stamp(at(11, 9))
        assertTrue(dao.stockOut(a, q(15.0), "SALE", "ORDER", 3L, false))
        stamp(at(12, 9))

        b = newItem("حليب", "لتر", 8.0, 5.0, "ألبان", "BATCH", batch = "B1", expiry = "2026-10-08")
        stamp(at(5, 13))
        assertTrue(dao.stockIn(b, q(1.0), c(8.0), "PURCHASE", "MANUAL", 0L, "B5", "2026-10-11"))
        stamp(at(5, 14))
        assertTrue(dao.stockIn(b, q(10.0), c(8.0), "PURCHASE", "MANUAL", 0L, "B2", "2026-10-20"))
        stamp(at(5, 15))
        assertTrue(dao.stockIn(b, q(8.0), c(8.0), "PURCHASE", "MANUAL", 0L, "B3", "2027-03-01"))
        stamp(at(5, 16))
        assertTrue(dao.stockIn(b, q(2.0), c(8.0), "PURCHASE", "MANUAL", 0L, "B4", ""))
        stamp(at(5, 17))

        salt = newItem("ملح", "كجم", 2.0, 0.0)
        stamp(at(5, 18))

        pepper = newItem("فلفل", "كجم", 40.0, 3.0, "مواد جافة", minAlert = 5.0)
        stamp(at(5, 19))
        assertTrue(dao.recordWaste(pepper, q(1.0), "", null))
        stamp(at(11, 10))
        assertTrue(dao.recordWaste(pepper, q(1.0), "انتهى", null))
        stamp(at(12, 10))

        removed = newItem("محذوف", "كجم", 1.0, 0.0, "x")
        stamp(at(5, 20))
        sqlExec("UPDATE stock_items SET deletedAt = 1 WHERE id = $removed")
    }

    protected suspend fun table(
        id: String,
        category: String? = null,
        productId: Long? = null,
        options: Map<String, Boolean> = emptyMap(),
        f: Long = from,
        t: Long = to,
    ): ReportTable {
        val params = mutableMapOf<ReportParam, ReportParamValue>()
        if (category != null) params[ReportParam.CATEGORY] = ReportParamValue(category, category)
        if (productId != null) params[ReportParam.PRODUCT] = ReportParamValue(productId.toString(), "منتج")
        return InventoryReports.build(ReportRequest(ReportCatalog.byId(id)!!, f, t, params, options), reportRepository, formats, now)
    }

    protected fun money(qirsh: Long) = Money.format(qirsh)

    protected fun summary(
        t: ReportTable,
        label: String,
    ) = t.summary.first { it.label == label }.value

    protected suspend fun liveItems() = dao.getAllIngredientsSync().filter { it.deletedAt == null }

    protected fun valueOf(i: StockItem) = Money.costForQty(i.stockQuantity, i.costPerUnitMilli)
}
