package com.moamen.pos

import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.supportsCashierFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ترويسة التقرير لا تذكر كاشيراً إلا إذا كانت أرقامه مصفّاة به فعلاً. */
class CashierFilterSupportTest {
    @Test
    fun onlyReportsThatFilterByCashierAcceptIt() {
        assertTrue(supportsCashierFilter(ReportCatalog.byId("sales_by_cashier")))
        assertFalse(supportsCashierFilter(ReportCatalog.byId("shift_handover")))
        assertFalse(supportsCashierFilter(ReportCatalog.byId("sales_profit")))
    }
}
