package com.moamen.pos

import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.ui.screens.reports.ReportBuilders
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.ui.screens.reports.ReportParamValue
import com.moamen.pos.ui.screens.reports.ReportRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * خطة صفحة الاستعلامات — المرحلة 8 (الأداء): خمسة آلاف فاتورة، وكل صف مبنيّ يجب أن يكتمل بلا خطأ وفي زمن معقول.
 * الحد هنا واسع عمدًا (30 ثانية للصف على Robolectric داخل JVM) كي لا يُفشل الاختبار جهازًا بطيئًا؛ غرضه كشف
 * الانفجار (حلقة N+1 أو تحميل الجداول كاملة)، والقياس الفعلي على الجهاز في README. أبطأ خمسة صفوف تُطبع في المخرجات.
 */
class QueriesPhase8PerformanceTest : StockTestBase() {
    @Test
    fun everyBuiltRow_finishesOn5000Invoices_withinGenerousBudget() =
        runBlocking {
            val customerId = dao.insertCustomer(Customer(name = "عميل ضخم"))
            val now = System.currentTimeMillis()
            val orders =
                (0 until 5_000).map { index ->
                    Order(
                        orderNumber = "PERF-$index",
                        customerId = if (index % 4 == 0) customerId else null,
                        totalAmount = 10_000L + index,
                        taxAmount = 1_000L,
                        status = if (index % 25 == 0) "CANCELLED" else "COMPLETED",
                        createdAt = now - index * 60_000L,
                    )
                }
            orders.forEach { dao.insertOrder(it) }

            val timings = mutableListOf<Pair<String, Long>>()
            for (def in ReportCatalog.all.filter { it.legacyView == null && ReportBuilders.isBuilt(it) }) {
                val request =
                    ReportRequest(
                        def = def,
                        fromMillis = 0L,
                        toMillis = Long.MAX_VALUE,
                        params =
                            def.params.associateWith { param ->
                                when (param) {
                                    ReportParam.CUSTOMER -> ReportParamValue(customerId.toString(), "عميل ضخم")
                                    ReportParam.SUPPLIER -> ReportParamValue("1", "مورد")
                                    ReportParam.PRODUCT -> ReportParamValue("1", "منتج")
                                    ReportParam.CATEGORY -> ReportParamValue("", "بدون تصنيف")
                                    ReportParam.ACCOUNT -> ReportParamValue("إيجار", "إيجار")
                                    ReportParam.USER -> ReportParamValue("1", "كاشير")
                                }
                            },
                    )
                val startNanos = System.nanoTime()
                val table = ReportBuilders.build(request, ReportRepository(dao, dao))
                val millis = (System.nanoTime() - startNanos) / 1_000_000L
                timings.add(def.id to millis)
                assertTrue("${def.id}: لم يكتمل (انتظار/خطأ)", !table.isPlaceholder)
                assertTrue("${def.id}: استغرق $millis مللي ثانية", millis < 30_000L)
            }
            println("أبطأ الصفوف على 5000 فاتورة: " + timings.sortedByDescending { it.second }.take(5))
        }
}
