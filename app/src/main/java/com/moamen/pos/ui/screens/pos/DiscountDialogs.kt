package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.ui.components.ResponsiveDialog
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.UiSpacing
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money

// منقول حرفياً من PosScreen.kt (خطة التقسيم، الخطوة 2.3) بلا أي تغيير في الأجسام أو التواقيع.

@Composable
fun ItemDiscountDialog(
    item: CartItem,
    currencySymbol: String = "ج.م",
    onApplyDiscount: (String, Double) -> Unit,
    onRemoveDiscount: () -> Unit,
    onDismiss: () -> Unit,
) {
    var discountType by androidx.compose.runtime.saveable
        .rememberSaveable {
            mutableStateOf(
                if (item.itemDiscountType != DiscountType.NONE) item.itemDiscountType else DiscountType.PERCENTAGE,
            )
        }
    var discountValueInput by rememberSaveable {
        mutableStateOf(if (item.itemDiscountValue > 0) item.itemDiscountValue.toString() else "10")
    }

    ResponsiveDialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(UiSpacing.medium)
                        .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.pos_discount_dialogs_4, item.product.name.toString()),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(UiSpacing.small))
                Text(stringResource(R.string.pos_discount_dialogs_1), fontSize = 12.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(UiSpacing.small))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.small),
                ) {
                    FilterChip(
                        selected = discountType == DiscountType.PERCENTAGE,
                        onClick = { discountType = DiscountType.PERCENTAGE },
                        label = { Text(stringResource(R.string.pos_discount_dialogs_10)) },
                    )
                    FilterChip(
                        selected = discountType == DiscountType.FIXED,
                        onClick = { discountType = DiscountType.FIXED },
                        label = { Text(stringResource(R.string.pos_discount_dialogs_7, currencySymbol.toString())) },
                    )
                }
                Spacer(modifier = Modifier.height(UiSpacing.small))
                OutlinedTextField(
                    value = discountValueInput,
                    onValueChange = { discountValueInput = it },
                    label = {
                        Text(
                            if (discountType == DiscountType.PERCENTAGE) {
                                stringResource(
                                    R.string.pos_discount_dialogs_9,
                                )
                            } else {
                                stringResource(R.string.pos_discount_dialogs_5, currencySymbol.toString())
                            },
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(UiSpacing.medium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            val valNum = discountValueInput.toInputDouble() ?: 0.0
                            onApplyDiscount(discountType, valNum)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.pos_discount_dialogs_2))
                    }
                    if (item.itemDiscountType != DiscountType.NONE) {
                        TextButton(onClick = {
                            onRemoveDiscount()
                            onDismiss()
                        }) {
                            Text(stringResource(R.string.pos_cart_customer_sections_2), color = Red600)
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderDiscountDialog(
    subtotal: Long,
    currencySymbol: String = "ج.م",
    currentType: String,
    currentValue: Double,
    onApplyDiscount: (String, Double) -> Unit,
    onClearDiscount: () -> Unit,
    onDismiss: () -> Unit,
) {
    var discountType by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf(if (currentType != DiscountType.NONE) currentType else DiscountType.PERCENTAGE) }
    var discountValueInput by rememberSaveable { mutableStateOf(if (currentValue > 0) currentValue.toString() else "10") }

    ResponsiveDialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(UiSpacing.medium)
                        .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.pos_cart_customer_sections_1),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(UiSpacing.small))
                Text(
                    text = stringResource(R.string.pos_discount_dialogs_8, Money.format(subtotal).toString(), currencySymbol.toString()),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.height(UiSpacing.small))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.small),
                ) {
                    FilterChip(
                        selected = discountType == DiscountType.PERCENTAGE,
                        onClick = { discountType = DiscountType.PERCENTAGE },
                        label = { Text(stringResource(R.string.pos_discount_dialogs_10)) },
                    )
                    FilterChip(
                        selected = discountType == DiscountType.FIXED,
                        onClick = { discountType = DiscountType.FIXED },
                        label = { Text(stringResource(R.string.pos_discount_dialogs_7, currencySymbol.toString())) },
                    )
                }
                Spacer(modifier = Modifier.height(UiSpacing.small))
                OutlinedTextField(
                    value = discountValueInput,
                    onValueChange = { discountValueInput = it },
                    label = {
                        Text(
                            if (discountType == DiscountType.PERCENTAGE) {
                                stringResource(
                                    R.string.pos_discount_dialogs_9,
                                )
                            } else {
                                stringResource(R.string.pos_discount_dialogs_6, currencySymbol.toString())
                            },
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(UiSpacing.medium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            val valNum = discountValueInput.toInputDouble() ?: 0.0
                            onApplyDiscount(discountType, valNum)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.pos_discount_dialogs_3))
                    }
                    if (currentType != DiscountType.NONE) {
                        TextButton(onClick = {
                            onClearDiscount()
                            onDismiss()
                        }) {
                            Text(stringResource(R.string.pos_cart_customer_sections_2), color = Red600)
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                }
            }
        }
    }
}
