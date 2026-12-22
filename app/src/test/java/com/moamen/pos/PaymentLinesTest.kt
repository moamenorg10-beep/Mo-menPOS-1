package com.moamen.pos

import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.domain.payments.PaymentLines
import com.moamen.pos.domain.payments.PaymentTypeInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentLinesTest {
    private val types =
        listOf(
            PaymentTypeInfo(1, "cash", "CASH", "CASH", true),
            PaymentTypeInfo(2, "card", "CARD", "CARD", true),
            PaymentTypeInfo(3, "qr", "WALLET", "QR", true),
            PaymentTypeInfo(10, "insta", "WALLET", null, true),
            PaymentTypeInfo(11, "off", "WALLET", null, false),
        )

    @Test
    fun systemPartsBecomeOneLineEach() {
        val lines = checkNotNull(PaymentLines.build(types, 100, 200, 0, emptyList()))
        assertEquals(listOf(1L to 100L, 2L to 200L), lines.map { it.typeId to it.amount })
    }

    @Test
    fun customAmountIsPartOfItsBucketNotAddedToIt() {
        val lines = checkNotNull(PaymentLines.build(types, 0, 0, 500, listOf(CustomPayment(10, 300))))
        assertEquals(listOf(10L to 300L, 3L to 200L), lines.map { it.typeId to it.amount })
        assertEquals(500L, lines.sumOf { it.amount })
    }

    @Test
    fun inconsistentInputIsRefused() {
        assertNull(PaymentLines.build(types, 0, 0, 100, listOf(CustomPayment(10, 101))))
        assertNull(PaymentLines.build(types, 0, 0, 100, listOf(CustomPayment(11, 100))))
        assertNull(PaymentLines.build(types, 0, 0, 100, listOf(CustomPayment(99, 100))))
        assertNull(PaymentLines.build(types, 0, 0, 100, listOf(CustomPayment(3, 100))))
        assertNull(PaymentLines.build(types, 0, 0, 100, listOf(CustomPayment(10, 0))))
        assertNull(PaymentLines.build(types, 0, 0, 100, listOf(CustomPayment(10, 50), CustomPayment(10, 50))))
    }
}
