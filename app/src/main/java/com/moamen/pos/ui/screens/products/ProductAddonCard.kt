package com.moamen.pos.ui.screens.products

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Extension
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSecondary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.Money

@Composable
fun ProductAddonCard(
    addon: ProductAddon,
    categoryHasAddons: Boolean,
    linkedStockItemName: String?,
    currencySymbol: String,
    onToggleAvailable: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onEdit() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PosPrimary.copy(alpha = 0.12f),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Extension, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = addon.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (addon.categoryName.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = addon.categoryName,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (categoryHasAddons) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = PosSuccess.copy(alpha = 0.12f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.products_product_addon_card_4),
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        color = PosSuccess,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = addon.isAvailable,
                        onCheckedChange = { onToggleAvailable() },
                        modifier = Modifier.scale(0.8f),
                    )
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = stringResource(R.string.common_edit),
                            tint = PosPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.common_delete),
                            tint = PosDanger,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text =
                            stringResource(
                                R.string.recipe_engine_screen_3,
                                Money.format(addon.price).toString(),
                                currencySymbol.toString(),
                            ),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (addon.costPrice > 0) {
                        Text(
                            text =
                                stringResource(
                                    R.string.products_product_addon_card_1,
                                    Money.format(addon.costPrice).toString(),
                                    currencySymbol.toString(),
                                ),
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (addon.linkedStockItemId != null && linkedStockItemName != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PosSecondary.copy(alpha = 0.1f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        ) {
                            Icon(Icons.Default.Inventory, contentDescription = null, tint = PosSecondary, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text =
                                    stringResource(
                                        R.string.products_product_addon_card_5,
                                        linkedStockItemName.toString(),
                                        addon.linkedStockItemQty.toString(),
                                    ),
                                fontSize = 10.sp,
                                color = PosSecondary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                } else {
                    Text(
                        text =
                            if (addon.isAvailable) {
                                stringResource(
                                    R.string.products_product_addon_card_2,
                                )
                            } else {
                                stringResource(R.string.products_product_addon_card_3)
                            },
                        fontSize = 11.sp,
                        color = if (addon.isAvailable) PosSuccess else PosDanger,
                    )
                }
            }
        }
    }
}
