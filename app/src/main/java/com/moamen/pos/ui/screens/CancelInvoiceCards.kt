package com.moamen.pos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.ui.icons.DeleteForever
import com.moamen.pos.ui.icons.Receipt
import com.moamen.pos.ui.icons.Visibility
import com.moamen.pos.ui.theme.Orange600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.invoiceNumberLtr
import com.moamen.pos.util.orderTypeLabelAr

/** سطر مبسّط من أصناف الفاتورة يُعرض داخل نافذة تأكيد الإلغاء. */
internal data class CancelPreviewLine(
    val name: String,
    val qty: String,
    val value: String,
)

@Composable
internal fun CancelItemsPreview(
    lines: List<CancelPreviewLine>?,
    currency: String,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = stringResource(R.string.cancel_invoice_cards_3),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = PosPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            when {
                lines == null -> {
                    Text(
                        stringResource(R.string.cancel_invoice_cards_4),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                lines.isEmpty() -> {
                    Text(
                        stringResource(R.string.cancel_invoice_cards_5),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> {
                    Column(
                        modifier =
                            Modifier
                                .heightIn(max = 150.dp)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        lines.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = line.name,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "× ${line.qty}",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${line.value} $currency",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Invoice cards
//
// Layout (RTL, top to bottom):
//   1. title (takes all remaining width, may wrap to 2 lines)  |  status chip (never wraps)
//   2. customer/supplier • date
//   3. payment / type details
//   4. amount (never wraps)                                    |  cancel button (never wraps)
//
// The previous layout put the title, chip, amount and button in two competing columns, so the long
// invoice number squeezed the chip and the amount to a few dp and their text wrapped letter by letter.
// ---------------------------------------------------------------------------------------------

@Composable
internal fun CancelEmptyState(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Receipt,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(54.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                color = Color.Gray,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun CancelStatusChip(
    label: String,
    color: Color,
) {
    Surface(shape = RoundedCornerShape(6.dp), color = color) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
internal fun CancelInvoiceCardFrame(
    isCancelled: Boolean,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = if (isCancelled) PosDanger.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface,
            ),
        border =
            BorderStroke(
                1.dp,
                if (isCancelled) PosDanger.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            content = content,
        )
    }
}

/** Bottom row of a card: amount on the start side, cancel button (or a state label) on the end side. */
@Composable
internal fun CancelCardFooter(
    amountText: String,
    isCancelled: Boolean,
    canCancel: Boolean,
    stateLabel: String,
    buttonTag: String?,
    onPreviewClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = amountText,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            maxLines = 1,
            softWrap = false,
            color = if (isCancelled) PosDanger else MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onPreviewClick,
                modifier =
                    Modifier
                        .size(38.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .then(if (buttonTag != null) Modifier.testTag(buttonTag.replace("cancel_btn_", "preview_btn_")) else Modifier),
            ) {
                Icon(
                    Icons.Default.Visibility,
                    contentDescription = stringResource(R.string.common_15),
                    tint = PosPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (canCancel) {
                Button(
                    onClick = onCancelClick,
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier =
                        Modifier
                            .height(38.dp)
                            .then(if (buttonTag != null) Modifier.testTag(buttonTag) else Modifier),
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.common_cancel),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = stateLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CancelSalesInvoiceCard(
    order: Order,
    currency: String,
    dateText: String,
    onPreviewClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val isCancelled = order.status == OrderStatus.CANCELLED
    val isRefunded = order.status == OrderStatus.REFUNDED || order.status == OrderStatus.PARTIALLY_REFUNDED

    CancelInvoiceCardFrame(isCancelled = isCancelled, onClick = onPreviewClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.common_1, invoiceNumberLtr(order.orderNumber).toString()),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (isCancelled) PosDanger else PosPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            CancelStatusChip(
                label =
                    when {
                        isCancelled -> stringResource(R.string.common_2)
                        isRefunded -> stringResource(R.string.common_5)
                        else -> stringResource(R.string.common_6)
                    },
                color =
                    when {
                        isCancelled -> PosDanger
                        isRefunded -> Orange600
                        else -> PosSuccess
                    },
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "${order.customerName} • ${dateText.asLtr()}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text =
                stringResource(
                    R.string.cancel_invoice_cards_1,
                    order.paymentMethod.toString(),
                    orderTypeLabelAr(order.orderType).toString(),
                ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(10.dp))

        CancelCardFooter(
            amountText = "${Money.format(order.totalAmount)} $currency",
            isCancelled = isCancelled,
            canCancel = !isCancelled && !isRefunded,
            stateLabel = if (isCancelled) stringResource(R.string.common_2) else stringResource(R.string.common_5),
            buttonTag = "cancel_btn_${order.id}",
            onPreviewClick = onPreviewClick,
            onCancelClick = onCancelClick,
        )
    }
}

@Composable
internal fun CancelPurchaseInvoiceCard(
    invoice: PurchaseInvoice,
    currency: String,
    dateText: String,
    onPreviewClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val isCancelled = invoice.paymentStatus == PurchasePaymentStatus.CANCELLED
    val paymentTypeLabel =
        when (invoice.paymentType) {
            PurchasePaymentType.CREDIT -> stringResource(R.string.common_credit)
            PurchasePaymentType.BANK -> stringResource(R.string.common_25)
            else -> stringResource(R.string.common_cash)
        }

    CancelInvoiceCardFrame(isCancelled = isCancelled, onClick = onPreviewClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.common_13, invoiceNumberLtr(invoice.invoiceNumber).toString()),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (isCancelled) PosDanger else PosPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            CancelStatusChip(
                label = if (isCancelled) stringResource(R.string.common_2) else stringResource(R.string.common_33),
                color = if (isCancelled) PosDanger else PosSuccess,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.common_10, invoice.supplierName.toString(), dateText.asLtr().toString()),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text =
                stringResource(
                    R.string.cancel_invoice_cards_2,
                    paymentTypeLabel.toString(),
                    Money.format(invoice.paidAmount).toString(),
                    currency.toString(),
                ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (invoice.notes.isNotBlank()) {
            Text(
                text = stringResource(R.string.common_16, invoice.notes.toString()),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        CancelCardFooter(
            amountText = "${Money.format(invoice.totalAmount)} $currency",
            isCancelled = isCancelled,
            canCancel = !isCancelled,
            stateLabel = stringResource(R.string.common_2),
            buttonTag = null,
            onPreviewClick = onPreviewClick,
            onCancelClick = onCancelClick,
        )
    }
}
