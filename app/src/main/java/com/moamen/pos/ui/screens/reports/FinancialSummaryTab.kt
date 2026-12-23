package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.theme.Green300
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSecondary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Red300
import com.moamen.pos.ui.theme.Violet500
import com.moamen.pos.util.Money

// -------------------------------------------------------------
// مكونات شاشات التبويب والتقارير
// -------------------------------------------------------------

@Composable
fun FinancialSummaryTabContent(
    netProfit: Long,
    grossProfit: Long,
    grossMargin: Double,
    totalGrossSales: Long,
    totalRevenueWithoutTax: Long,
    totalTax: Long,
    totalDiscounts: Long,
    totalDeliveryFees: Long,
    totalFoodCost: Long,
    totalExpenses: Long,
    totalPurchases: Long,
    totalRefunds: Long,
    refundedRevenueWithoutTax: Long = 0L,
    restockedCost: Long = 0L,
    salesReturnsCount: Int = 0,
    cancelledSalesValue: Long = 0L,
    cancelledSalesCount: Int = 0,
    purchaseReturnsTotal: Long = 0L,
    purchaseReturnsCount: Int = 0,
    cancelledPurchasesValue: Long = 0L,
    cancelledPurchasesCount: Int = 0,
    purchasesCount: Int = 0,
    ordersCount: Int,
    cashSales: Long,
    cardSales: Long,
    qrSales: Long,
    creditSales: Long = 0L,
    dineInCount: Int,
    takeawayCount: Int,
    deliveryCount: Int,
    inventoryValuation: Long,
    totalSupplierDebt: Long,
    currencySymbol: String,
    onOpenPrint: () -> Unit,
) {
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // كارت صافي الأرباح التشغيلية الرئيسي
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PosPrimary),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.reports_financial_summary_tab_15),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        IconButton(
                            onClick = onOpenPrint,
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        ) {
                            Icon(
                                Icons.Default.Print,
                                contentDescription = stringResource(R.string.reports_financial_summary_tab_20),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${Money.format(netProfit)} $currencySymbol",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        color = if (netProfit >= 0L) Green300 else Red300,
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = stringResource(R.string.reports_financial_summary_tab_28, formatGrossMargin(grossMargin).toString()),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = stringResource(R.string.reports_financial_summary_tab_2, ordersCount.toString()),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        val avgOrder = if (ordersCount > 0) totalGrossSales / ordersCount else 0L
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.reports_financial_summary_tab_25,
                                        Money.format(avgOrder).toString(),
                                        currencySymbol.toString(),
                                    ),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        // تفصيل قائمة الدخل والأرباح (P&L Breakdown)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.reports_financial_summary_tab_11),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_4),
                        value = "${Money.format(totalGrossSales)} $currencySymbol",
                        color = PosPrimary,
                        isBold = true,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_23, salesReturnsCount.toString()),
                        value = "${Money.format(totalRefunds)} $currencySymbol",
                        color = PosDanger,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_22, cancelledSalesCount.toString()),
                        value = "${Money.format(cancelledSalesValue)} $currencySymbol",
                        color = PosDanger,
                    )
                    if (totalDiscounts > 0L) {
                        ArabicReportStatRow(
                            label = stringResource(R.string.reports_financial_summary_tab_7),
                            value = "-${Money.format(totalDiscounts)} $currencySymbol",
                            color = PosDanger,
                        )
                    }
                    if (totalDeliveryFees > 0L) {
                        ArabicReportStatRow(
                            label = stringResource(R.string.reports_financial_summary_tab_14),
                            value = "+${Money.format(totalDeliveryFees)} $currencySymbol",
                            color = PosSuccess,
                        )
                    }
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_19),
                        value = "${Money.format(totalTax)} $currencySymbol",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_17),
                        value = "${Money.format(totalRevenueWithoutTax)} $currencySymbol",
                        color = PosPrimary,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_12),
                        value = "-${Money.format(totalFoodCost)} $currencySymbol",
                        color = PosDanger,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_3),
                        value = "${Money.format(grossProfit)} $currencySymbol",
                        color = PosSuccess,
                        isBold = true,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_10),
                        value = "-${Money.format(totalExpenses)} $currencySymbol",
                        color = PosDanger,
                    )
                    if (refundedRevenueWithoutTax > 0L) {
                        ArabicReportStatRow(
                            label = stringResource(R.string.reports_financial_summary_tab_26),
                            value = "-${Money.format(refundedRevenueWithoutTax)} $currencySymbol",
                            color = PosDanger,
                        )
                    }
                    if (restockedCost > 0L) {
                        ArabicReportStatRow(
                            label = stringResource(R.string.reports_financial_summary_tab_13),
                            value = "+${Money.format(restockedCost)} $currencySymbol",
                            color = PosSuccess,
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_16),
                        value = "${Money.format(netProfit)} $currencySymbol",
                        color = if (netProfit >= 0L) PosSuccess else PosDanger,
                        isBold = true,
                    )
                }
            }
        }

        // تفصيل طرق الدفع وتوزيع المبيعات
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.reports_financial_summary_tab_21),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_31),
                        value = "${Money.format(cashSales)} $currencySymbol",
                        color = PosSuccess,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_30),
                        value = "${Money.format(cardSales)} $currencySymbol",
                        color = PosPrimary,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_33),
                        value = "${Money.format(qrSales)} $currencySymbol",
                        color = Violet500,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_32),
                        value = "${Money.format(creditSales)} $currencySymbol",
                        color = PosDanger,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_29),
                        value = stringResource(R.string.reports_financial_summary_tab_1, dineInCount.toString()),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_34),
                        value = stringResource(R.string.reports_financial_summary_tab_1, takeawayCount.toString()),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_35),
                        value = stringResource(R.string.reports_financial_summary_tab_1, deliveryCount.toString()),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // بطاقة المشتريات والمخزون والموردين
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.reports_financial_summary_tab_9),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_5, purchasesCount.toString()),
                        value = "${Money.format(totalPurchases)} $currencySymbol",
                        color = PosPrimary,
                        isBold = true,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_27, purchaseReturnsCount.toString()),
                        value = "-${Money.format(purchaseReturnsTotal)} $currencySymbol",
                        color = PosDanger,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_24, cancelledPurchasesCount.toString()),
                        value = "${Money.format(cancelledPurchasesValue)} $currencySymbol",
                        color = PosDanger,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_18),
                        value = "${Money.format(totalPurchases - purchaseReturnsTotal)} $currencySymbol",
                        color = PosPrimary,
                        isBold = true,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_8),
                        value = "${Money.format(inventoryValuation)} $currencySymbol",
                        color = PosSecondary,
                    )
                    ArabicReportStatRow(
                        label = stringResource(R.string.reports_financial_summary_tab_6),
                        value = "${Money.format(totalSupplierDebt)} $currencySymbol",
                        color = if (totalSupplierDebt > 0L) PosDanger else PosSuccess,
                    )
                }
            }
        }
    }
}
