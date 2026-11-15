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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                            text = "صافي الأرباح التشغيلية في الفترة المحددة",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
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
                                contentDescription = "طباعة التقرير",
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
                                text = "هامش الربح: ${formatGrossMargin(grossMargin)}%",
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
                                text = "$ordersCount فاتورة مبيعات",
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
                                text = "متوسط الفاتورة: ${Money.format(avgOrder)} $currencySymbol",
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
                        text = "تفصيل قائمة الدخل والتكاليف (Food Costing & P&L):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ArabicReportStatRow(label = "إجمالي المبيعات الشاملة", value = "${Money.format(totalGrossSales)} $currencySymbol", color = PosPrimary, isBold = true)
                    ArabicReportStatRow(label = "قيمة المرتجعات ($salesReturnsCount إشعار)", value = "${Money.format(totalRefunds)} $currencySymbol", color = PosDanger)
                    ArabicReportStatRow(label = "قيمة الطلبات الملغية ($cancelledSalesCount فاتورة)", value = "${Money.format(cancelledSalesValue)} $currencySymbol", color = PosDanger)
                    if (totalDiscounts > 0L) {
                        ArabicReportStatRow(label = "الخصومات والتخفيضات الممنوحة", value = "-${Money.format(totalDiscounts)} $currencySymbol", color = PosDanger)
                    }
                    if (totalDeliveryFees > 0L) {
                        ArabicReportStatRow(label = "رسوم التوصيل المحصلة", value = "+${Money.format(totalDeliveryFees)} $currencySymbol", color = PosSuccess)
                    }
                    ArabicReportStatRow(label = "ضريبة القيمة المضافة المحصلة", value = "${Money.format(totalTax)} $currencySymbol", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ArabicReportStatRow(label = "صافي المبيعات (بدون الضريبة)", value = "${Money.format(totalRevenueWithoutTax)} $currencySymbol", color = PosPrimary)
                    ArabicReportStatRow(label = "تكلفة المكونات والمواد المباعة (COGS)", value = "-${Money.format(totalFoodCost)} $currencySymbol", color = PosDanger)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(label = "إجمالي الربح التشغيلي (Gross Profit)", value = "${Money.format(grossProfit)} $currencySymbol", color = PosSuccess, isBold = true)
                    ArabicReportStatRow(label = "المصروفات والنثريات التشغيلية", value = "-${Money.format(totalExpenses)} $currencySymbol", color = PosDanger)
                    if (refundedRevenueWithoutTax > 0L) {
                        ArabicReportStatRow(label = "مرتجعات المبيعات (بدون الضريبة)", value = "-${Money.format(refundedRevenueWithoutTax)} $currencySymbol", color = PosDanger)
                    }
                    if (restockedCost > 0L) {
                        ArabicReportStatRow(label = "تكلفة المواد المرتجعة للمخزون", value = "+${Money.format(restockedCost)} $currencySymbol", color = PosSuccess)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(label = "صافي الربح الصافي النهائي", value = "${Money.format(netProfit)} $currencySymbol", color = if (netProfit >= 0L) PosSuccess else PosDanger, isBold = true)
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
                        text = "طرق الدفع وتوزيع قنوات البيع:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ArabicReportStatRow(label = "💵 مبيعات نقدية (كاش)", value = "${Money.format(cashSales)} $currencySymbol", color = PosSuccess)
                    ArabicReportStatRow(label = "💳 مبيعات بطاقات بنكية وشبكة", value = "${Money.format(cardSales)} $currencySymbol", color = PosPrimary)
                    ArabicReportStatRow(label = "📱 مبيعات محفظة إلكترونية وQR", value = "${Money.format(qrSales)} $currencySymbol", color = Violet500)
                    ArabicReportStatRow(label = "📒 مبيعات آجلة (على العملاء)", value = "${Money.format(creditSales)} $currencySymbol", color = PosDanger)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(label = "🍽️ طلبات الصالة (محلي)", value = "$dineInCount طلب", color = MaterialTheme.colorScheme.onSurface)
                    ArabicReportStatRow(label = "🛍️ طلبات السفري (تيك أواي)", value = "$takeawayCount طلب", color = MaterialTheme.colorScheme.onSurface)
                    ArabicReportStatRow(label = "🛵 طلبات الدليفري (توصيل)", value = "$deliveryCount طلب", color = MaterialTheme.colorScheme.onSurface)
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
                        text = "المشتريات والتوريدات (مرتجعاتها وملغاتها) وتقييم المخزون:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ArabicReportStatRow(label = "إجمالي فواتير المشتريات الفعلية ($purchasesCount فاتورة، بدون الملغاة)", value = "${Money.format(totalPurchases)} $currencySymbol", color = PosPrimary, isBold = true)
                    ArabicReportStatRow(label = "مرتجعات المشتريات للموردين ($purchaseReturnsCount مرتجع)", value = "-${Money.format(purchaseReturnsTotal)} $currencySymbol", color = PosDanger)
                    ArabicReportStatRow(label = "قيمة فواتير المشتريات الملغاة ($cancelledPurchasesCount فاتورة)", value = "${Money.format(cancelledPurchasesValue)} $currencySymbol", color = PosDanger)
                    ArabicReportStatRow(label = "صافي المشتريات بعد المرتجعات", value = "${Money.format(totalPurchases - purchaseReturnsTotal)} $currencySymbol", color = PosPrimary, isBold = true)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ArabicReportStatRow(label = "القيمة الإجمالية للمخزون الحالي بالمستودع", value = "${Money.format(inventoryValuation)} $currencySymbol", color = PosSecondary)
                    ArabicReportStatRow(label = "إجمالي مديونيات ومستحقات الموردين الحالية", value = "${Money.format(totalSupplierDebt)} $currencySymbol", color = if (totalSupplierDebt > 0L) PosDanger else PosSuccess)
                }
            }
        }
    }
}
