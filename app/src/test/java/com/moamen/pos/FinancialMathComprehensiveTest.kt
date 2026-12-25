package com.moamen.pos

import com.moamen.pos.data.FinancialReportCalculator
import com.moamen.pos.data.InventoryCostCalculator
import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.ShiftCashCalculator
import com.moamen.pos.data.StockAvailability
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductCostAnalysis
import com.moamen.pos.data.model.RecipeDetail
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FinancialMathComprehensiveTest {
    private fun m(v: Double): Long = Money.fromPounds(v)

    private fun q(v: Double): Long = Qty.fromDouble(v)

    private fun c(v: Double): Long = Money.costFromPounds(v)

    private companion object {
        private const val BURGER_NAME = "برجر دجاج"
        private const val DISCOUNT_TYPE_FIXED = "FIXED"
        private const val CATEGORY_MEALS_AND_BURGERS = "الوجبات والبرجر"
    }

    @Test
    fun `test cart item simple subtotal without discount`() {
        val product = Product(id = 1, name = BURGER_NAME, price = m(45.0))
        val cartItem = CartItem(product = product, quantity = q(3.0))

        assertEquals(m(135.0), cartItem.subtotal)
        assertEquals(0L, cartItem.itemDiscountAmount)
    }

    @Test
    fun `test cart item with percentage discount`() {
        val product = Product(id = 1, name = "بيتزا مارجريتا", price = m(50.0))
        val cartItem =
            CartItem(
                product = product,
                quantity = q(2.0),
                itemDiscountType = "PERCENTAGE",
                itemDiscountValue = 10.0,
            )

        assertEquals(m(10.0), cartItem.itemDiscountAmount)
        assertEquals(m(90.0), cartItem.subtotal)
    }

    @Test
    fun `test cart item with fixed amount discount`() {
        val product = Product(id = 2, name = "باستا ألفريدو", price = m(60.0))
        val cartItem =
            CartItem(
                product = product,
                quantity = q(2.0),
                itemDiscountType = DISCOUNT_TYPE_FIXED,
                itemDiscountValue = 15.0,
            )

        assertEquals(m(15.0), cartItem.itemDiscountAmount)
        assertEquals(m(105.0), cartItem.subtotal)
    }

    @Test
    fun `test cart item fixed discount capped at item total`() {
        val product = Product(id = 3, name = "مشروب غازي", price = m(20.0))
        val cartItem =
            CartItem(
                product = product,
                quantity = q(1.0),
                itemDiscountType = "FIXED",
                itemDiscountValue = 50.0,
            )

        assertEquals(m(20.0), cartItem.itemDiscountAmount)
        assertEquals(0L, cartItem.subtotal)
    }

    @Test
    fun `test invoice total with items discount, order discount, VAT tax and delivery fee`() {
        val item1 =
            CartItem(
                product = Product(id = 1, name = "وجبة عائلية", price = m(100.0)),
                quantity = q(2.0),
                itemDiscountType = "FIXED",
                itemDiscountValue = 20.0,
            )
        val item2 =
            CartItem(
                product = Product(id = 2, name = "سلطة كول سلو", price = m(50.0)),
                quantity = q(1.0),
            )
        val cart = listOf(item1, item2)

        val itemsSubtotal = cart.sumOf { it.subtotal }
        assertEquals(m(230.0), itemsSubtotal)

        val orderDiscountValue = 10.0
        val orderDiscountAmt = Money.percentageDiscount(itemsSubtotal, orderDiscountValue)
        assertEquals(m(23.0), orderDiscountAmt)

        val taxable = (itemsSubtotal - orderDiscountAmt).coerceAtLeast(0L)
        assertEquals(m(207.0), taxable)

        val tax = Money.calculateTax(taxable, 15.0)
        assertEquals(m(31.05), tax)

        val deliveryFee = m(15.0)
        val finalTotal = taxable + tax + deliveryFee
        assertEquals(m(253.05), finalTotal)
    }

    @Test
    fun `test product cost analysis and profit margin calculation`() {
        val details =
            listOf(
                RecipeDetail(
                    recipeId = 1,
                    productId = 10,
                    stockItemId = 1,
                    itemName = "خبز برجر",
                    unit = "قطعة",
                    costPerUnitMilli = c(2.0),
                    quantityRequired = q(1.0),
                    currentStock = q(100.0),
                ),
                RecipeDetail(
                    recipeId = 2,
                    productId = 10,
                    stockItemId = 2,
                    itemName = "لحم بقري مفروم",
                    unit = "جرام",
                    costPerUnitMilli = c(0.08),
                    quantityRequired = q(150.0),
                    currentStock = q(15000.0),
                ),
                RecipeDetail(
                    recipeId = 3,
                    productId = 10,
                    stockItemId = 3,
                    itemName = "جبن شيدر",
                    unit = "جرام",
                    costPerUnitMilli = c(0.10),
                    quantityRequired = q(30.0),
                    currentStock = q(3000.0),
                ),
                RecipeDetail(
                    recipeId = 4,
                    productId = 10,
                    stockItemId = 4,
                    itemName = "صوص وخضار",
                    unit = "حصة",
                    costPerUnitMilli = c(1.5),
                    quantityRequired = q(1.0),
                    currentStock = q(50.0),
                ),
            )

        val foodCost = details.sumOf { it.calculatedCost }
        assertEquals(m(18.5), foodCost)

        val sellingPrice = m(65.0)
        val grossProfit = sellingPrice - foodCost
        val margin = (grossProfit.toDouble() / sellingPrice.toDouble()) * 100.0

        assertEquals(m(46.5), grossProfit)
        assertEquals(71.538, margin, 0.01)

        val maxPortions = details.minOf { (it.currentStock / it.quantityRequired).toInt() }
        assertEquals(50, maxPortions)
    }

    @Test
    fun `test weighted average unit cost on purchase stock reception`() {
        val newUnitCost =
            InventoryCostCalculator.weightedAverageUnitCost(
                currentStockMilli = q(10.0),
                currentUnitCostMilliQirsh = c(50.0),
                receivedStockMilli = q(20.0),
                totalCostQirsh = m(1300.0),
            )

        assertEquals(c(60.0), newUnitCost ?: 0L)
    }

    @Test
    fun `test weighted average unit cost when current stock is zero`() {
        val newUnitCost =
            InventoryCostCalculator.weightedAverageUnitCost(
                currentStockMilli = 0L,
                currentUnitCostMilliQirsh = 0L,
                receivedStockMilli = q(5.0),
                totalCostQirsh = m(100.0),
            )

        assertEquals(c(20.0), newUnitCost ?: 0L)
    }

    @Test
    fun `test weighted average unit cost rejects non-positive quantities`() {
        val result =
            InventoryCostCalculator.weightedAverageUnitCost(
                currentStockMilli = q(10.0),
                currentUnitCostMilliQirsh = c(50.0),
                receivedStockMilli = 0L,
                totalCostQirsh = m(100.0),
            )
        assertNull(result)
    }

    @Test
    fun `test partial return calculates proportional discount and tax refund correctly`() {
        val order =
            Order(
                id = 101,
                orderNumber = "ORD-101",
                totalAmount = m(253.05),
                taxAmount = m(31.05),
                deliveryFee = m(15.0),
                discountAmount = m(23.0),
            )
        val itemA =
            OrderItem(
                id = 1,
                orderId = 101,
                productId = 1,
                productName = "صنف A",
                quantity = q(2.0),
                unitPrice = m(100.0),
                discountAmount = m(20.0),
            )
        val itemB =
            OrderItem(
                id = 2,
                orderId = 101,
                productId = 2,
                productName = "صنف B",
                quantity = q(1.0),
                unitPrice = m(50.0),
                discountAmount = 0L,
            )

        val refundForOneA = RefundCalculator.calculate(order, listOf(itemA, itemB), mapOf(itemA.id to q(1.0)))
        assertEquals(m(93.15), refundForOneA)

        val refundForBothA = RefundCalculator.calculate(order, listOf(itemA, itemB), mapOf(itemA.id to q(2.0)))
        assertEquals(m(186.30), refundForBothA)
    }

    @Test
    fun `test refund amount excluding tax helper for financial reports`() {
        val order =
            Order(
                id = 202,
                orderNumber = "ORD-202",
                totalAmount = m(115.0),
                taxAmount = m(15.0),
                deliveryFee = 0L,
            )

        val netRefund = RefundCalculator.calculateRefundAmountExcludingTax(order, m(115.0))
        assertEquals(m(100.0), netRefund)

        val partialNetRefund = RefundCalculator.calculateRefundAmountExcludingTax(order, m(57.5))
        assertEquals(m(50.0), partialNetRefund)
    }

    @Test
    fun `test expected cash in drawer formula accounts for all cash flows without double counting`() {
        val cashTransactions =
            listOf(
                CashTransaction(id = 1, type = "IN", amount = m(500.0), reason = "رصيد عهدة افتتاحي للوردية", category = "OPENING_FLOAT"),
                CashTransaction(id = 2, type = "SALE", amount = m(1200.0), reason = "مبيعات نقدية"),
                CashTransaction(id = 3, type = "IN", amount = m(200.0), reason = "إيداع نقدي إضافي"),
                CashTransaction(id = 4, type = "OUT", amount = m(150.0), reason = "سحب مصروف: شراء منظفات ومطبوعات", category = "EXPENSE"),
                CashTransaction(id = 5, type = "OUT", amount = m(80.0), reason = "استرداد مرتجع مبيعات نقدي", category = "RETURN"),
                CashTransaction(id = 6, type = "OUT", amount = m(300.0), reason = "سداد مستحقات للمورد: شركة الألبان"),
            )

        val expectedCash =
            ShiftCashCalculator.calculateExpectedCash(
                openingCash = m(500.0),
                cashSales = m(1200.0),
                cashReturns = m(80.0),
                expenses = m(150.0),
                cashTransactions = cashTransactions,
            )

        assertEquals(m(1370.0), expectedCash)

        val actualCashCounted = m(1350.0)
        val difference = actualCashCounted - expectedCash
        assertEquals(m(-20.0), difference)
    }

    @Test
    fun `test comprehensive financial report gross profit and net profit calculation`() {
        val orders =
            listOf(
                Order(
                    id = 1,
                    orderNumber = "ORD-1",
                    totalAmount = m(230.0),
                    taxAmount = m(30.0),
                    totalFoodCost = m(80.0),
                    status = "COMPLETED",
                ),
                Order(
                    id = 2,
                    orderNumber = "ORD-2",
                    totalAmount = m(115.0),
                    taxAmount = m(15.0),
                    totalFoodCost = m(40.0),
                    status = "REFUNDED",
                ),
                Order(
                    id = 3,
                    orderNumber = "ORD-3",
                    totalAmount = m(100.0),
                    taxAmount = m(10.0),
                    totalFoodCost = m(30.0),
                    status = "CANCELLED",
                ),
            )
        val activeOrders = orders.filter { it.status != "CANCELLED" }

        val totalGrossSales = activeOrders.sumOf { it.totalAmount }
        assertEquals(m(345.0), totalGrossSales)

        val totalTax = activeOrders.sumOf { it.taxAmount }
        assertEquals(m(45.0), totalTax)

        val netRevenueExTax = activeOrders.sumOf { it.totalAmount - it.taxAmount }
        assertEquals(m(300.0), netRevenueExTax)

        val totalFoodCost = activeOrders.sumOf { it.totalFoodCost }
        assertEquals(m(120.0), totalFoodCost)

        val grossProfit = netRevenueExTax - totalFoodCost
        assertEquals(m(180.0), grossProfit)

        val grossMargin = (grossProfit.toDouble() / netRevenueExTax.toDouble()) * 100.0
        assertEquals(60.0, grossMargin, 0.001)

        val totalExpenses = m(50.0)
        val refundedRevenueWithoutTax = m(100.0)
        val restockedCost = m(40.0)

        val netProfit = grossProfit - totalExpenses - refundedRevenueWithoutTax + restockedCost
        assertEquals(m(70.0), netProfit)
    }

    @Test
    fun `test inventory valuation calculation`() {
        val ingredients =
            listOf(
                Ingredient(
                    id = 1,
                    name = "بن قهوة",
                    unit = "كجم",
                    costPerUnitMilli = c(150.0),
                    stockQuantity = q(20.0),
                    minStockAlert = q(5.0),
                ),
                Ingredient(
                    id = 2,
                    name = "حليب كامل الدسم",
                    unit = "لتر",
                    costPerUnitMilli = c(25.0),
                    stockQuantity = q(50.0),
                    minStockAlert = q(10.0),
                ),
                Ingredient(
                    id = 3,
                    name = "سيرب فانيليا",
                    unit = "زجاجة",
                    costPerUnitMilli = c(80.0),
                    stockQuantity = q(10.0),
                    minStockAlert = q(2.0),
                ),
            )

        val inventoryValuation = ingredients.sumOf { Money.costForQty(it.stockQuantity, it.costPerUnitMilli) }
        assertEquals(m(5050.0), inventoryValuation)
    }

    @Test
    fun `test supplier debt aggregation`() {
        val suppliers =
            listOf(
                Supplier(id = 1, name = "مورد اللحوم", balance = m(1500.0)),
                Supplier(id = 2, name = "مورد الخضار", balance = m(450.0)),
                Supplier(id = 3, name = "مورد المشروبات", balance = 0L),
            )

        val totalDebt = suppliers.sumOf { it.balance }
        assertEquals(m(1950.0), totalDebt)
    }
}
