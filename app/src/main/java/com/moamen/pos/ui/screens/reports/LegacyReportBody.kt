package com.moamen.pos.ui.screens.reports

import androidx.compose.runtime.Composable
import com.moamen.pos.data.FinancialSummary
import com.moamen.pos.data.PurchaseReturnEntry
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.viewmodel.PosViewModel

/**
 * محتوى الصفوف القديمة المنقولة من التبويبات (ملخص الأرباح، فواتير المبيعات والمشتريات، مرتجعاتهما).
 * خرج من ReportsScreen لتقليص حجمه؛ يعرض نفس العرض التفاعلي القديم بنفس المدخلات.
 * كثرة المعاملات مقصودة: كل معامل قيمة مشتقة من فترة التقرير في ReportsScreen، ودمجها في كائن وسيط لا يضيف وضوحًا.
 */
@Suppress("LongParameterList")
@Composable
internal fun LegacyReportBody(
    view: LegacyReportView,
    summary: FinancialSummary,
    orders: List<Order>,
    expenses: List<Expense>,
    purchases: List<PurchaseInvoice>,
    returns: List<ReturnTransaction>,
    purchaseReturns: List<PurchaseReturnEntry>,
    customers: List<Customer>,
    inventoryValuation: Long,
    totalSupplierDebt: Long,
    currencySymbol: String,
    orderSearchQuery: String,
    onOrderSearchQueryChange: (String) -> Unit,
    onOpenPrint: () -> Unit,
    viewModel: PosViewModel,
) {
    when (view) {
        LegacyReportView.PROFIT_SUMMARY -> {
            FinancialSummaryTabContent(
                netProfit = summary.netProfit,
                grossProfit = summary.grossProfit,
                grossMargin = summary.grossMargin,
                totalGrossSales = summary.grossSales,
                totalRevenueWithoutTax = summary.revenueWithoutTax,
                totalTax = summary.tax,
                totalDiscounts = summary.discounts,
                totalDeliveryFees = summary.deliveryFees,
                totalFoodCost = summary.foodCost,
                totalExpenses = summary.expensesTotal,
                totalPurchases = summary.purchasesTotal,
                totalRefunds = summary.totalRefunds,
                refundedRevenueWithoutTax = summary.refundedRevenueWithoutTax,
                restockedCost = summary.restockedCost,
                salesReturnsCount = summary.salesReturnsCount,
                cancelledSalesValue = summary.cancelledSalesValue,
                cancelledSalesCount = summary.cancelledSalesCount,
                purchaseReturnsTotal = summary.purchaseReturnsTotal,
                purchaseReturnsCount = summary.purchaseReturnsCount,
                cancelledPurchasesValue = summary.cancelledPurchasesValue,
                cancelledPurchasesCount = summary.cancelledPurchasesCount,
                purchasesCount = summary.purchasesCount,
                ordersCount = summary.ordersCount,
                cashSales = summary.cashSales,
                cardSales = summary.cardSales,
                qrSales = summary.qrSales,
                creditSales = summary.creditSales,
                dineInCount = summary.dineInCount,
                takeawayCount = summary.takeawayCount,
                deliveryCount = summary.deliveryCount,
                inventoryValuation = inventoryValuation,
                totalSupplierDebt = totalSupplierDebt,
                currencySymbol = currencySymbol,
                onOpenPrint = onOpenPrint,
            )
        }

        LegacyReportView.SALES_INVOICES -> {
            OrdersQueryTabContent(
                orders = orders,
                currencySymbol = currencySymbol,
                searchQuery = orderSearchQuery,
                onSearchQueryChange = onOrderSearchQueryChange,
                viewModel = viewModel,
            )
        }

        LegacyReportView.PURCHASE_INVOICES -> {
            PurchasesAndExpensesTabContent(
                expenses = expenses,
                purchases = purchases,
                currencySymbol = currencySymbol,
                viewModel = viewModel,
                showPurchases = true,
                showExpenses = false,
            )
        }

        LegacyReportView.SALES_RETURNS -> {
            ReturnsAndCustomersTabContent(
                returns = returns,
                purchaseReturns = purchaseReturns,
                customers = customers,
                orders = orders,
                currencySymbol = currencySymbol,
                viewModel = viewModel,
                showSalesReturns = true,
                showPurchaseReturns = false,
                showCustomerStats = false,
            )
        }

        LegacyReportView.PURCHASE_RETURNS -> {
            ReturnsAndCustomersTabContent(
                returns = returns,
                purchaseReturns = purchaseReturns,
                customers = customers,
                orders = orders,
                currencySymbol = currencySymbol,
                viewModel = viewModel,
                showSalesReturns = false,
                showPurchaseReturns = true,
                showCustomerStats = false,
            )
        }
    }
}
