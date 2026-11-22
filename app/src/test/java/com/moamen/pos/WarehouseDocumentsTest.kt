package com.moamen.pos

import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.ui.screens.reports.StockDocuments
import com.moamen.pos.ui.screens.reports.VoucherKind
import com.moamen.pos.ui.screens.reports.WarehouseDocText
import com.moamen.pos.ui.screens.reports.WarehouseDocuments
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * مستندات المخزن (المرحلة 8): بُناة الجداول النقية. النصوص بديل بسيط (معرّف المورد + العوامل) فنقارن بنفس الدالة
 * بدل ما نثبّت نصاً عربياً، والتاريخ بدالة ثابتة.
 */
class WarehouseDocumentsTest {
    private val text = WarehouseDocText { id, args -> "s$id" + if (args.isEmpty()) "" else args.joinToString("|", "[", "]") }
    private val date: (Long) -> String = { "D$it" }

    private fun s(
        id: Int,
        vararg args: Any,
    ) = text.t(id, *args)

    private fun invoice(
        total: Long = 2000L,
        paid: Long = 500L,
        status: String = PurchasePaymentStatus.PARTIAL,
        cancelReason: String? = null,
        notes: String = "",
    ) = PurchaseInvoice(
        invoiceNumber = "A-7",
        supplierId = 1,
        supplierName = "sup",
        totalAmount = total,
        paidAmount = paid,
        paymentType = PurchasePaymentType.CREDIT,
        paymentStatus = status,
        notes = notes,
        createdAt = 5L,
        cancelReason = cancelReason,
    )

    private fun item(
        batch: String = "",
        expiry: String = "",
    ) = PurchaseItem(
        purchaseInvoiceId = 1,
        stockItemId = 1,
        itemName = "flour",
        unit = "kg",
        quantity = 2500L,
        unitCostMilli = 500_000L,
        totalCost = 1250L,
        batchNumber = batch,
        expiryDate = expiry,
    )

    private fun labels(table: com.moamen.pos.ui.screens.reports.ReportTable) = table.summary.map { it.label }

    // ---------------------------------------------------------------- 8.1 فاتورة شراء

    @Test
    fun purchaseInvoice_withoutBatch_hasFourColumns_rowAndTotals() {
        val table = WarehouseDocuments.purchaseInvoice(invoice(), listOf(item()), text, "EGP", date)

        assertTrue(table.isWellFormed)
        assertEquals(s(R.string.wh_doc_purchase_invoice, "A-7"), table.title)
        assertEquals(4, table.columns.size)
        assertEquals(listOf("flour", Qty.format(2500L, "kg"), Money.formatCost(500_000L), Money.format(1250L)), table.rows.single().cells)
        val totals = requireNotNull(table.totals)
        assertTrue(totals.isEmphasized)
        assertEquals(listOf(s(R.string.wh_col_total), "", "", Money.format(2000L)), totals.cells)
    }

    @Test
    fun purchaseInvoice_withBatchOrExpiry_addsTwoColumns_andDashForBlank() {
        val table = WarehouseDocuments.purchaseInvoice(invoice(), listOf(item(batch = "B1"), item()), text, "EGP", date)

        assertTrue(table.isWellFormed)
        assertEquals(6, table.columns.size)
        assertEquals(listOf("B1", "-"), listOf(table.rows[0].cells[4], table.rows[1].cells[4]))
        assertEquals("-", table.rows[0].cells[5])
        assertEquals(6, table.totals?.cells?.size)
    }

    @Test
    fun purchaseInvoice_remainingLine_onlyWhenSomethingIsUnpaid() {
        val partial = WarehouseDocuments.purchaseInvoice(invoice(2000L, 500L), listOf(item()), text, "EGP", date)
        val paid = WarehouseDocuments.purchaseInvoice(invoice(2000L, 2000L, PurchasePaymentStatus.PAID), listOf(item()), text, "EGP", date)

        assertTrue(s(R.string.wh_lbl_remaining) in labels(partial))
        assertFalse(s(R.string.wh_lbl_remaining) in labels(paid))
        assertEquals(Money.format(1500L, true, "EGP"), partial.summary.first { it.label == s(R.string.wh_lbl_remaining) }.value)
    }

    @Test
    fun purchaseInvoice_cancelledAndNotes_goToNotes() {
        val cancelled = invoice(status = PurchasePaymentStatus.CANCELLED, cancelReason = null, notes = "n1")
        val table = WarehouseDocuments.purchaseInvoice(cancelled, emptyList(), text, "EGP", date)

        assertEquals(listOf(s(R.string.wh_note_cancelled, "-"), s(R.string.wh_note_text, "n1")), table.notes)
        assertTrue(table.rows.isEmpty())
        assertEquals(s(R.string.wh_empty_items), table.emptyMessage)
        assertTrue(table.isWellFormed)
    }

    // ---------------------------------------------------------------- 8.2 مرتجع شراء

    private fun returnHeader(method: String) =
        PurchaseReturnTransaction(
            returnNumber = "R-2",
            purchaseInvoiceId = 1,
            invoiceNumber = "A-7",
            supplierId = 1,
            supplierName = "sup",
            totalAmount = 600L,
            reason = "bad",
            refundMethod = method,
            createdAt = 9L,
        )

    private fun returnItem(batch: String = "") = PurchaseReturnItem(purchaseReturnId = 1, purchaseItemId = 1, stockItemId = 1, itemName = "flour", unit = "kg", quantity = 1000L, unitCostMilli = 600_000L, totalCost = 600L, batchNumber = batch)

    @Test
    fun purchaseReturn_refundMethodAndReason() {
        val cash = WarehouseDocuments.purchaseReturn(returnHeader("CASH"), listOf(returnItem()), text, "EGP", date)
        val credit = WarehouseDocuments.purchaseReturn(returnHeader("BALANCE"), listOf(returnItem()), text, "EGP", date)

        assertEquals(s(R.string.wh_doc_purchase_return, "R-2"), cash.title)

        fun refund(table: com.moamen.pos.ui.screens.reports.ReportTable) = table.summary.first { it.label == s(R.string.wh_lbl_refund_method) }.value
        assertEquals(s(R.string.wh_refund_cash), refund(cash))
        assertEquals(s(R.string.wh_refund_supplier), refund(credit))
        assertEquals("bad", cash.summary.first { it.label == s(R.string.wh_lbl_reason) }.value)
        assertEquals(Money.format(600L), cash.totals?.cells?.get(3))
        assertTrue(cash.isWellFormed)
    }

    @Test
    fun purchaseReturn_batchColumn_onlyWhenAnyBatch() {
        val plain = WarehouseDocuments.purchaseReturn(returnHeader("CASH"), listOf(returnItem()), text, "EGP", date)
        val batched = WarehouseDocuments.purchaseReturn(returnHeader("CASH"), listOf(returnItem("B9"), returnItem()), text, "EGP", date)

        assertEquals(4, plain.columns.size)
        assertEquals(5, batched.columns.size)
        assertEquals(listOf("B9", "-"), batched.rows.map { it.cells[4] })
        assertTrue(batched.isWellFormed)
    }

    // ---------------------------------------------------------------- 8.3 إذن حركة وهالك

    private fun movement(
        type: String,
        delta: Long,
        note: String = "",
    ) = StockMovement(itemId = 1, type = type, qtyDelta = delta, unitCostMilli = 500_000L, balanceAfter = 7000L, refType = "MANUAL", refId = 0, note = note, createdAt = 3L)

    @Test
    fun voucherKind_followsTypeThenSign() {
        assertEquals(VoucherKind.WASTE, StockDocuments.voucherKind("WASTE", -1000L))
        assertEquals(VoucherKind.ADJUSTMENT, StockDocuments.voucherKind("ADJUSTMENT", 500L))
        assertEquals(VoucherKind.ADJUSTMENT, StockDocuments.voucherKind("ADJUSTMENT", -500L))
        assertEquals(VoucherKind.RECEIPT, StockDocuments.voucherKind("PURCHASE", 1000L))
        assertEquals(VoucherKind.ISSUE, StockDocuments.voucherKind("SALE", -1000L))
    }

    @Test
    fun stockVoucher_receipt_hasPlusSign_value_andBalance() {
        val table = StockDocuments.stockVoucher(movement("PURCHASE", 2000L, "note"), "flour", "kg", text, "EGP", date)

        assertEquals(s(R.string.wh_doc_voucher_receipt), table.title)
        assertTrue(table.isWellFormed)
        assertEquals(
            listOf("flour", "+" + Qty.format(2000L, "kg"), Money.formatCost(500_000L), Money.format(1000L), Qty.format(7000L, "kg")),
            table.rows.single().cells,
        )
        assertEquals("note", table.summary.first { it.label == s(R.string.wh_lbl_note) }.value)
        assertEquals(StockDocuments.movementTypeLabel("PURCHASE", text), table.summary.first().value)
    }

    @Test
    fun stockVoucher_issueAndWaste_haveNoPlus_andPositiveValue() {
        val issue = StockDocuments.stockVoucher(movement("SALE", -2000L), "flour", "kg", text, "EGP", date)
        val waste = StockDocuments.stockVoucher(movement("WASTE", -2000L), "flour", "kg", text, "EGP", date)

        assertEquals(s(R.string.wh_doc_voucher_issue), issue.title)
        assertEquals(s(R.string.wh_doc_voucher_waste), waste.title)
        assertEquals(Qty.format(-2000L, "kg"), issue.rows.single().cells[1])
        assertEquals(Money.format(1000L), waste.rows.single().cells[3])
        assertFalse(s(R.string.wh_lbl_note) in labels(waste))
    }

    @Test
    fun movementTypeLabel_unknownTypeShowsItsValue() {
        assertEquals("CUSTOM", StockDocuments.movementTypeLabel("CUSTOM", text))
        assertEquals(s(R.string.wh_move_waste), StockDocuments.movementTypeLabel("WASTE", text))
    }

    @Test
    fun wasteLog_sumsCost_andHandlesEmpty() {
        fun row(
            id: Long,
            qty: Long,
        ) = WasteRow(id, 1, "flour", "kg", -qty, 500_000L, "", null, id)
        val table = StockDocuments.wasteLog(listOf(row(1, 2000L), row(2, 1000L)), text, "EGP", date)

        assertTrue(table.isWellFormed)
        assertEquals(listOf("D1", "flour", Qty.format(2000L, "kg"), Money.format(1000L)), table.rows[0].cells)
        assertEquals(Money.format(1500L), table.totals?.cells?.get(3))
        assertEquals("2", table.summary.first().value)

        val empty = StockDocuments.wasteLog(emptyList(), text, "EGP", date)
        assertTrue(empty.rows.isEmpty())
        assertTrue(empty.isWellFormed)
        assertEquals(s(R.string.wh_empty_waste), empty.emptyMessage)
    }

    // ---------------------------------------------------------------- 8.4 أرصدة ونواقص

    private fun stock(
        name: String,
        qty: Long,
        min: Long = 0L,
        cost: Long = 500_000L,
    ) = StockItem(name = name, unit = "kg", costPerUnitMilli = cost, stockQuantity = qty, minStockAlert = min)

    @Test
    fun stockBalances_sortedByName_totalsValue_andIgnoresNegativeStock() {
        val table = StockDocuments.stockBalances(listOf(stock("b", 2000L), stock("a", 1000L), stock("c", -3000L)), text, "EGP")

        assertTrue(table.isWellFormed)
        assertEquals(listOf("a", "b", "c"), table.rows.map { it.cells[0] })
        assertEquals(Money.format(1500L), table.totals?.cells?.get(3)) // 500 + 1000 + 0
        assertEquals("3", table.summary.first().value)
    }

    @Test
    fun shortages_sortedByLargestShortfall_andNeededNeverNegative() {
        val items = listOf(stock("x", 1000L, min = 3000L), stock("y", 0L, min = 5000L), stock("z", 4000L, min = 4000L), stock("w", 1000L, min = 3000L))
        val table = StockDocuments.shortages(items, text)

        assertTrue(table.isWellFormed)
        assertEquals(listOf("y", "w", "x", "z"), table.rows.map { it.cells[0] })
        assertEquals(Qty.format(5000L, "kg"), table.rows[0].cells[3])
        assertEquals(Qty.format(0L, "kg"), table.rows[3].cells[3])
        assertEquals(s(R.string.wh_empty_shortages), StockDocuments.shortages(emptyList(), text).emptyMessage)
    }
}
