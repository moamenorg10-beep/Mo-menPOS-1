package com.moamen.pos.ui.screens.returns

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.Remove
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import com.moamen.pos.util.ReceiptLayout
import com.moamen.pos.util.formatQty

/** خطوة الزيادة/النقصان بالألف: قطعة كاملة. */
private const val RETURN_STEP = 1000L

/** يقبل أرقاماً بفاصلة عشرية واحدة وحتى 3 منازل (نفس دقة الكميات المخزنة بالألف). */
private val DECIMAL_QTY_INPUT = Regex("^\\d{0,7}([.,]\\d{0,3})?$")

/**
 * اختيار كمية الإرجاع لكل بند في الفاتورة.
 *
 * كل الكميات بالألف (Long): 2 قطعة = 2000 و 0.5 كجم = 500.
 * - [maxQuantities]: أقصى كمية قابلة للإرجاع لكل بند = المباع − المرتجع سابقاً.
 * - البند الذي يسمح تصنيفه بالكميات الكسرية ([decimalItemIds])، أو بيع بكمية كسرية فعلاً،
 *   يظهر له حقل إدخال رقمي لإرجاع جزء منه بدقة (مثل 0.5 كجم من 2 كجم)،
 *   وغيره يبقى بأزرار + / − فقط.
 */
@Composable
fun OrderItemsReturnSelector(
    order: Order,
    orderItems: List<OrderItem>,
    returnedQuantities: MutableMap<Long, Long>,
    maxQuantities: Map<Long, Long>,
    /** بنود الفاتورة التي يسمح تصنيفها بالكميات الكسرية؛ يظهر لها حقل إدخال رقمي. */
    decimalItemIds: Set<Long>,
    currency: String,
    onQuantityChanged: (Long, Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (orderItems.isEmpty()) {
            Text(
                stringResource(R.string.returns_order_items_return_7),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
        orderItems.forEach { orderItem ->
            // لو لم يُحمَّل الحد بعد نستخدم المباع كاملاً كاحتياط
            val maxQty = (maxQuantities[orderItem.id] ?: orderItem.quantity).coerceAtLeast(0L)
            val currentQty = (returnedQuantities[orderItem.id] ?: 0L).coerceIn(0L, maxQty)
            val alreadyReturnedQty = (orderItem.quantity - maxQty).coerceAtLeast(0L)
            // حقل الإدخال الدقيق لو التصنيف يسمح بالكسور، أو لو الكمية المباعة نفسها كسرية
            val isFractionalItem = orderItem.id in decimalItemIds || orderItem.quantity % Qty.FACTOR != 0L
            val canIncrease = currentQty < maxQty
            val canDecrease = currentQty > 0L

            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ReceiptLayout.itemTitle(orderItem.productName, orderItem.variantName),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.returns_order_items_return_3,
                                    Money.format(orderItem.unitPrice).toString(),
                                    currency.toString(),
                                    orderItem.quantity.formatQty().toString(),
                                ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                when {
                                    maxQty == 0L -> {
                                        stringResource(R.string.returns_order_items_return_6)
                                    }

                                    alreadyReturnedQty > 0L -> {
                                        stringResource(
                                            R.string.returns_order_items_return_5,
                                            maxQty.formatQty().toString(),
                                            alreadyReturnedQty.formatQty().toString(),
                                        )
                                    }

                                    else -> {
                                        stringResource(R.string.returns_order_items_return_4, maxQty.formatQty().toString())
                                    }
                                },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (maxQty == 0L) Rose600 else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (orderItem.addonsText.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.returns_order_items_return_2, orderItem.addonsText.toString()),
                                fontSize = 11.sp,
                                color = PosPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Stepper: - [Qty] +
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (canDecrease) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.surface,
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .clickable(enabled = canDecrease) {
                                        onQuantityChanged(orderItem.id, (currentQty - RETURN_STEP).coerceAtLeast(0L))
                                    },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Remove,
                                    contentDescription = stringResource(R.string.returns_order_items_return_1),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        if (isFractionalItem) {
                            FractionalQtyField(
                                itemId = orderItem.id,
                                currentQty = currentQty,
                                maxQty = maxQty,
                                onQuantityChanged = onQuantityChanged,
                            )
                        } else {
                            Text(
                                text = currentQty.formatQty(),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (canIncrease) Rose600.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .clickable(enabled = canIncrease) {
                                        onQuantityChanged(orderItem.id, (currentQty + RETURN_STEP).coerceAtMost(maxQty))
                                    },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = stringResource(R.string.returns_order_items_return_8),
                                    tint = if (canIncrease) Rose600 else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * حقل إدخال كمية كسرية (مثل 0.75 كجم). النص محلي للكتابة السلسة (يسمح بـ "1." أثناء الكتابة)،
 * والكمية المخزنة تُقصّ دائماً على [maxQty]، وتُزامَن مع أزرار + / − عند تغيّرها من الخارج.
 */
@Composable
private fun FractionalQtyField(
    itemId: Long,
    currentQty: Long,
    maxQty: Long,
    onQuantityChanged: (Long, Long) -> Unit,
) {
    var text by remember(itemId) { mutableStateOf(Qty.format(currentQty)) }

    // لو تغيّرت الكمية من الأزرار أو بالقص على الحد الأقصى نحدّث النص ليطابقها
    LaunchedEffect(currentQty) {
        if (Qty.fromString(text) != currentQty) text = Qty.format(currentQty)
    }

    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            if (DECIMAL_QTY_INPUT.matches(input)) {
                text = input
                onQuantityChanged(itemId, Qty.fromString(input).coerceIn(0L, maxQty))
            }
        },
        singleLine = true,
        textStyle = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier =
            Modifier
                .width(84.dp)
                .testTag("return_qty_$itemId"),
    )
}
