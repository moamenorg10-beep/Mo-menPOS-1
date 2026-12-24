package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.DeleteOutline
import com.moamen.pos.ui.icons.Discount
import com.moamen.pos.ui.icons.Extension
import com.moamen.pos.ui.icons.Remove
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Red100
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.util.Money
import com.moamen.pos.util.formatQty

// منقول حرفياً من PosScreen.kt (خطة التقسيم، الخطوة 2.2) بلا أي تغيير في الأجسام أو التواقيع.

@Composable
fun ArabicCartItemRow(
    item: CartItem,
    currencySymbol: String = "ج.م",
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit,
    /** الضغط على رقم الكمية: كتابتها مباشرة بدل الأسهم. */
    onQuantityClick: () -> Unit = {},
    onDiscountClick: () -> Unit = {},
    onNoteClick: () -> Unit = {},
    /** null = سعر هذا البند لا يُعدَّل. */
    onPriceClick: (() -> Unit)? = null,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
    ) {
        // --- 1. الصف الأول: اسم الصنف والخصم وسعره الإجمالي ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = listOf(item.product.name, item.variant?.name).filterNotNull().joinToString(" / "),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.itemDiscountAmount > 0L) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Red100,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.pos_cart_item_row_5,
                                        Money.format(item.itemDiscountAmount).toString(),
                                        currencySymbol.toString(),
                                    ),
                                fontSize = 10.sp,
                                color = Red600,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text =
                        stringResource(
                            R.string.pos_cart_item_row_3,
                            Money.format(item.unitEffectivePrice).toString(),
                            currencySymbol.toString(),
                        ),
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onPriceClick != null) {
                    Text(
                        text = stringResource(R.string.price_override_button),
                        fontSize = 11.5.sp,
                        color = PosPrimary,
                        modifier = Modifier.clickable(onClick = onPriceClick).padding(vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // إجمالي سعر الصنف في السلة
            Text(
                text = "${Money.format(item.subtotal)} $currencySymbol",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = PosPrimary,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // --- 2. الصف الثاني: أدوات الصنف (ملاحظات، خصم، حذف) + عداد الكمية (+ / -) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // أدوات الصنف السريعة
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // زر ملاحظات المطبخ والإضافات
                FilledTonalIconButton(
                    onClick = onNoteClick,
                    modifier = Modifier.size(32.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (item.itemNote.isNotBlank() || item.selectedAddons.isNotEmpty()) PosPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (item.itemNote.isNotBlank() || item.selectedAddons.isNotEmpty()) PosPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Restaurant,
                        contentDescription = "ملاحظات المطبخ والإضافات",
                        modifier = Modifier.size(16.dp),
                    )
                }

                // زر خصم المنتج
                FilledTonalIconButton(
                    onClick = onDiscountClick,
                    modifier = Modifier.size(32.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (item.itemDiscountType != DiscountType.NONE) Red100 else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (item.itemDiscountType != DiscountType.NONE) Red600 else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                ) {
                    Icon(
                        Icons.Default.Discount,
                        contentDescription = "خصم على المنتج",
                        modifier = Modifier.size(16.dp),
                    )
                }

                // زر حذف المنتج من السلة
                FilledTonalIconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(32.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "حذف من السلة",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // عداد الكمية (+ / -) بمساحة لمس مريحة
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clickable(onClick = onDecrement),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Remove,
                            contentDescription = stringResource(R.string.pos_cart_item_row_4),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier =
                        Modifier.clickable(
                            onClickLabel = stringResource(R.string.cart_quantity_edit),
                            onClick = onQuantityClick,
                        ),
                ) {
                    Text(
                        text = item.quantity.formatQty(),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = PosPrimary.copy(alpha = 0.15f),
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clickable(onClick = onIncrement),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.pos_cart_item_row_6),
                            tint = PosPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // --- Full Width Add-ons & Kitchen Notes Bar ---
        if (item.selectedAddons.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = PosSuccess.copy(alpha = 0.08f),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNoteClick),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Icon(
                        Icons.Default.Extension,
                        contentDescription = stringResource(R.string.pos_cart_item_row_2),
                        tint = PosSuccess,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val addonsFormatted =
                        item.selectedAddons.joinToString(stringResource(R.string.pos_cart_item_row_1)) { addon ->
                            if (addon.price > 0) {
                                "${addon.name} (${Money.format(addon.price)} $currencySymbol)"
                            } else {
                                addon.name
                            }
                        }
                    Text(
                        text = addonsFormatted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = PosSuccess.copy(alpha = 0.9f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (item.itemNote.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = PosPrimary.copy(alpha = 0.08f),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNoteClick),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.Restaurant, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.pos_cart_item_row_7, item.itemNote.toString()),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = PosPrimary.copy(alpha = 0.9f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}
