package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.ui.components.ResponsiveDialog
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.UiSpacing
import com.moamen.pos.util.Money
import com.moamen.pos.util.formatQty

// منقول حرفياً من PosScreen.kt (خطة التقسيم، الخطوة 2.6) بلا أي تغيير في الأجسام أو التواقيع.

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemCustomizationDialog(
    item: CartItem,
    allAddons: List<ProductAddon>,
    currencySymbol: String,
    onSaveCustomization: (String, List<ProductAddon>) -> Unit,
    onClearCustomization: () -> Unit,
    onDismiss: () -> Unit,
) {
    var noteInput by rememberSaveable { mutableStateOf(item.itemNote) }
    // الإضافات المختارة هي المحفوظة على السطر فقط: ذكر اسم إضافة في الملاحظة («بدون جبنة») ما بيختارهاش
    var selectedAddonsList by remember { mutableStateOf(item.selectedAddons.toSet()) }

    // نفس سعر السلة: سعر الحجم أو قائمة الأسعار أو السعر المعدّل، مش سعر المنتج الأساسي
    val basePrice = item.unitEffectivePrice - item.addonsPrice
    val addonsExtraUnit = selectedAddonsList.sumOf { it.price }
    val unitEffectivePrice = basePrice + addonsExtraUnit
    // الإجمالي بنفس حساب السلة (بعد الخصم الآلي واليدوي)، على نسخة من السطر بالإضافات المختارة
    val lineSubtotal = item.copy(selectedAddons = selectedAddonsList.toList()).subtotal

    ResponsiveDialog(onDismissRequest = onDismiss) {
        Card(
            modifier =
                Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 520.dp)
                    .fillMaxHeight(0.85f),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Restaurant, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(UiSpacing.small))
                    Text(stringResource(R.string.pos_item_customization_dialog_2), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                Spacer(modifier = Modifier.height(UiSpacing.small))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = PosPrimary.copy(alpha = 0.08f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, PosPrimary.copy(alpha = 0.2f)),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.product.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = PosPrimary,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = stringResource(R.string.pos_item_customization_dialog_7, item.quantity.formatQty().toString()),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = PosPrimary.copy(alpha = 0.15f))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.pos_item_customization_dialog_6,
                                        Money.format(basePrice).toString(),
                                        currencySymbol.toString(),
                                    ),
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text =
                                    if (addonsExtraUnit > 0) {
                                        stringResource(
                                            R.string.pos_item_customization_dialog_1,
                                            Money.format(addonsExtraUnit).toString(),
                                            currencySymbol.toString(),
                                        )
                                    } else {
                                        stringResource(R.string.pos_item_customization_dialog_8)
                                    },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (addonsExtraUnit > 0) PosSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.pos_item_customization_dialog_5),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = "${Money.format(lineSubtotal)} $currencySymbol",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PosPrimary,
                            )
                        }
                    }
                }

                if (allAddons.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.pos_item_customization_dialog_3),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        allAddons.forEach { addon ->
                            val isSelected = selectedAddonsList.any { it.id == addon.id }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedAddonsList =
                                        if (isSelected) {
                                            selectedAddonsList.filterNot { it.id == addon.id }.toSet()
                                        } else {
                                            selectedAddonsList + addon
                                        }
                                },
                                label = {
                                    Text(
                                        text = "${addon.name} (+${Money.format(addon.price)} $currencySymbol)",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                leadingIcon =
                                    if (isSelected) {
                                        {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                colors =
                                    FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PosSuccess,
                                        selectedLabelColor = Color.White,
                                    ),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.pos_item_customization_dialog_14),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text(stringResource(R.string.pos_item_customization_dialog_21)) },
                    placeholder = { Text(stringResource(R.string.pos_item_customization_dialog_18)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    singleLine = false,
                    shape = RoundedCornerShape(10.dp),
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    stringResource(R.string.pos_item_customization_dialog_4),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        stringResource(R.string.pos_item_customization_dialog_9),
                        stringResource(R.string.pos_item_customization_dialog_17),
                        stringResource(R.string.pos_item_customization_dialog_13),
                        stringResource(R.string.pos_item_customization_dialog_16),
                        stringResource(R.string.pos_item_customization_dialog_19),
                        stringResource(R.string.pos_item_customization_dialog_10),
                        stringResource(R.string.pos_item_customization_dialog_12),
                        stringResource(R.string.pos_item_customization_dialog_11),
                    ).forEach { preset ->
                        val isPresetSelected = noteInput.contains(preset)
                        FilterChip(
                            selected = isPresetSelected,
                            onClick = {
                                noteInput =
                                    if (noteInput.isBlank()) {
                                        preset
                                    } else if (isPresetSelected) {
                                        noteInput.replace(preset, "").replace(" -  - ", " - ").trim(' ', '-')
                                    } else {
                                        "$noteInput - $preset"
                                    }
                            },
                            label = { Text(preset, fontSize = 11.sp) },
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PosPrimary,
                                    selectedLabelColor = Color.White,
                                ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(UiSpacing.medium))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            onSaveCustomization(noteInput, selectedAddonsList.toList())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text =
                                if (addonsExtraUnit > 0) {
                                    stringResource(
                                        R.string.pos_item_customization_dialog_15,
                                        Money.format(lineSubtotal).toString(),
                                        currencySymbol.toString(),
                                    )
                                } else {
                                    stringResource(R.string.common_save_changes)
                                },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (item.itemNote.isNotBlank() || item.selectedAddons.isNotEmpty() || selectedAddonsList.isNotEmpty() || noteInput.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    onClearCustomization()
                                    onDismiss()
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = PosDanger),
                            ) {
                                Text(stringResource(R.string.pos_item_customization_dialog_20))
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                }
            }
        }
    }
}
