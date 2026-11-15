package com.moamen.pos

import com.moamen.pos.util.asLtr
import com.moamen.pos.util.invoiceNumberLtr
import com.moamen.pos.util.orderTypeLabelAr
import org.junit.Assert.assertEquals
import org.junit.Test

/** يضمن بقاء رقم الفاتورة والتاريخ كوحدة LTR واحدة داخل النص العربي (RTL). */
class BidiTextTest {
    @Test
    fun invoiceNumber_isWrappedAsSingleLtrUnit_withHash() {
        val result = invoiceNumberLtr("ORD-261026-032153-779")
        assertEquals("‪#ORD-261026-032153-779‬", result)
    }

    @Test
    fun asLtr_leavesEmptyTextUntouched() {
        assertEquals("", "".asLtr())
    }

    @Test
    fun orderTypeLabel_translatesKnownCodes_andKeepsUnknown() {
        assertEquals("توصيل", orderTypeLabelAr("DELIVERY"))
        assertEquals("صالة", orderTypeLabelAr("DINE_IN"))
        assertEquals("سفري", orderTypeLabelAr("TAKEAWAY"))
        assertEquals("OTHER", orderTypeLabelAr("OTHER"))
    }
}
