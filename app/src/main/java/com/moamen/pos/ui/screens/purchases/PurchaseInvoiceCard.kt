package com.moamen.pos.ui.screens.purchases

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr
import java.util.Date

private const val UNPAID_TEXT = "آجل"

@Composable
fun PurchaseInvoiceCard(
    invoice: PurchaseInvoice,
    currencySymbol: String,
    onClick: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val dateStr = AppDateFormatter("yyyy/MM/dd - hh:mm a", locale).format(Date(invoice.createdAt))
    val unpaid = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0L)

    val statusColor =
        when (invoice.paymentStatus) {
            PurchasePaymentStatus.PAID -> PosSuccess
            PurchasePaymentStatus.PARTIAL -> Amber600
            else -> PosDanger
        }

    val statusBg =
        when (invoice.paymentStatus) {
            PurchasePaymentStatus.PAID -> PosSuccess.copy(alpha = 0.12f)
            PurchasePaymentStatus.PARTIAL -> Amber600.copy(alpha = 0.15f)
            else -> PosDanger.copy(alpha = 0.12f)
        }

    val statusText =
        when (invoice.paymentStatus) {
            PurchasePaymentStatus.PAID -> stringResource(R.string.purchases_purchase_invoice_10)
            PurchasePaymentStatus.PARTIAL -> stringResource(R.string.purchases_purchase_invoice_7)
            else -> UNPAID_TEXT
        }

    val payMethodText =
        when (invoice.paymentType) {
            PurchasePaymentType.CREDIT -> UNPAID_TEXT
            PurchasePaymentType.BANK -> stringResource(R.string.purchases_purchase_invoice_5)
            else -> stringResource(R.string.common_cash)
        }

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier =
                    Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(statusColor),
            )

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.common_1, invoiceNumberLtr(invoice.invoiceNumber).toString()),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = PosPrimary,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = statusBg,
                        ) {
                            Text(
                                text = statusText,
                                color = statusColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.common_4, invoice.supplierName.toString()),
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "•",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = payMethodText,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Text(
                        text = dateStr,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (invoice.notes.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.common_32, invoice.notes.toString()),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "${Money.format(invoice.totalAmount)} $currencySymbol",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (unpaid > 0) {
                        Text(
                            text =
                                stringResource(
                                    R.string.purchases_purchase_invoice_9,
                                    Money.format(unpaid).toString(),
                                    currencySymbol.toString(),
                                ),
                            fontSize = 10.sp,
                            color = PosDanger,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
