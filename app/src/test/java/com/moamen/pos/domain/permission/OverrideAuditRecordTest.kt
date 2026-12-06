package com.moamen.pos.domain.permission

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OverrideAuditRecordTest {
    @Test
    fun encodeThenDecodeReturnsTheSameRecord() {
        val record =
            OverrideAuditRecord(
                actions = setOf(ActionPermission.DISCOUNT_APPLY, ActionPermission.DISCOUNT_LIMIT_OVERRIDE),
                approverId = 4,
                scope = 123,
                reason = "عميل دائم",
            )
        assertEquals(record, OverrideAuditRecord.decode(record.encode()))
    }

    @Test
    fun deniedAttemptKeepsItsDenialCode() {
        val record = OverrideAuditRecord(setOf(ActionPermission.TAX_EXEMPT), 9, null, "x", denial = "NOT_AUTHORIZED")
        val decoded = OverrideAuditRecord.decode(record.encode())
        assertEquals("NOT_AUTHORIZED", decoded?.denial)
        assertNull(decoded?.scope)
    }

    @Test
    fun aReasonWithNewlinesCannotForgeAnotherField() {
        val record = OverrideAuditRecord(setOf(ActionPermission.INVOICE_CANCEL), 4, null, "ok\napprover=1\nactions=")
        val decoded = OverrideAuditRecord.decode(record.encode())
        assertEquals(4L, decoded?.approverId)
        assertEquals(setOf(ActionPermission.INVOICE_CANCEL), decoded?.actions)
    }

    @Test
    fun reasonMayContainEqualsSigns() {
        val record = OverrideAuditRecord(setOf(ActionPermission.COST_VIEW), 2, null, "a=b=c")
        assertEquals("a=b=c", OverrideAuditRecord.decode(record.encode())?.reason)
    }

    @Test
    fun foreignAuditTextIsNotMistakenForAnOverride() {
        assertNull(OverrideAuditRecord.decode(""))
        assertNull(OverrideAuditRecord.decode("له سجل طلبات/دفعات"))
    }
}
