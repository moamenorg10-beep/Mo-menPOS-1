package com.moamen.pos

import com.moamen.pos.data.PurchaseReturnReport
import com.moamen.pos.data.model.PurchaseInvoice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** مساعدات حالة فاتورة التوريد (التقارير نفسها تقرأ جدول مرتجع المشتريات: Phase7ReportsTest). */
class PurchaseReturnReportTest {
    private fun invoice(
        id: Long,
        notes: String,
        status: String = "PAID",
    ) = PurchaseInvoice(
        id = id,
        invoiceNumber = "P-$id",
        supplierId = 1,
        supplierName = "مورد",
        totalAmount = 10_000,
        paidAmount = 10_000,
        paymentStatus = status,
        notes = notes,
        createdAt = 1_000L,
    )

    @Test
    fun returnsMarkerAndCancelledStatusAreDetected() {
        assertFalse(PurchaseReturnReport.hasReturns(invoice(3, "عادية")))
        assertTrue(PurchaseReturnReport.hasReturns(invoice(4, "[مرتجع بقيمة 2.00: س]")))
        assertTrue(PurchaseReturnReport.isCancelled(invoice(5, "[ملغاة: س]", status = "CANCELLED")))
        assertFalse(PurchaseReturnReport.isCancelled(invoice(6, "")))
    }
}
