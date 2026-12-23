package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.History
import com.moamen.pos.ui.icons.RemoveCircleOutline
import com.moamen.pos.ui.icons.SettingsSuggest
import com.moamen.pos.ui.icons.Straighten
import com.moamen.pos.ui.icons.Tune
import com.moamen.pos.ui.icons.Upgrade
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.screens.rememberCanViewCost
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

@Composable
fun ArabicIngredientCard(
    ingredient: Ingredient,
    isLowStock: Boolean,
    currencySymbol: String = "ج.م",
    onRestock: () -> Unit,
    onWaste: () -> Unit,
    onReconcile: () -> Unit,
    onViewHistory: () -> Unit,
    onEditThreshold: () -> Unit,
    onDelete: () -> Unit,
    onManageUnits: (() -> Unit)? = null,
    onEditCategory: (() -> Unit)? = null,
    onEditBarcode: (() -> Unit)? = null,
) {
    val canViewCost = rememberCanViewCost()
    // حساب النسبة المئوية للمخزون مقارنة بضعف حد الأمان لعرض مؤشر التقدم
    val maxReference = maxOf(ingredient.minStockAlert.toDouble() * 2.5, 1.0)
    val progressFraction = (ingredient.stockQuantity.toDouble() / maxReference).coerceIn(0.0, 1.0).toFloat()

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("ingredient_card_${ingredient.id}"),
        shape = RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = if (isLowStock) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLowStock) 2.dp else 1.dp),
        border =
            BorderStroke(
                width = if (isLowStock) 1.5.dp else 1.dp,
                color = if (isLowStock) PosDanger else MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
        ) {
            // 1. الصف العلوي: اسم المادة الخام + شارة الرصيد الحالي
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ingredient.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (isLowStock) PosDanger else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isLowStock) PosDanger.copy(alpha = 0.12f) else PosPrimary.copy(alpha = 0.10f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isLowStock) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = stringResource(R.string.inventory_arabic_ingredient_2),
                                tint = PosDanger,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = Qty.format(ingredient.stockQuantity, ingredient.unit),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = if (isLowStock) PosDanger else PosPrimary,
                        )
                    }
                }
            }

            // 2. شريط التنبيه عند انخفاض الرصيد عن حد الأمان
            if (isLowStock) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = PosDanger.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = PosDanger,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text =
                                stringResource(
                                    R.string.inventory_arabic_ingredient_3,
                                    (Qty.format(ingredient.minStockAlert, ingredient.unit)).toString(),
                                ),
                            color = PosDanger,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // شارتا التصنيف والباركود (نقر أي منهما يفتح تعديله)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier =
                        Modifier
                            .testTag("ingredient_category_${ingredient.id}")
                            .let { m -> if (onEditCategory != null) m.clickable { onEditCategory() } else m },
                ) {
                    Text(
                        text =
                            stringResource(
                                R.string.inventory_arabic_ingredient_1,
                                StockCategories.label(ingredient.category).toString(),
                            ),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier =
                        Modifier
                            .testTag("ingredient_barcode_${ingredient.id}")
                            .let { m -> if (onEditBarcode != null) m.clickable { onEditBarcode() } else m },
                ) {
                    Text(
                        text =
                            ingredient.barcode?.let { stringResource(R.string.inventory_barcode_chip, it) }
                                ?: stringResource(R.string.inventory_barcode_chip_empty),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. بيانات التكلفة وحد الأمان
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // تكلفة الوحدة لمن يملك «عرض التكلفة والربح»؛ لغيره يبقى مكانها فارغاً (لا قيمة مضلّلة)
                if (canViewCost) {
                    Text(
                        text =
                            stringResource(
                                R.string.inventory_arabic_ingredient_5,
                                (Money.formatCost(ingredient.costPerUnitMilli, false, currencySymbol)).toString(),
                                currencySymbol.toString(),
                                ingredient.unit.toString(),
                            ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Text(
                    text =
                        stringResource(
                            R.string.inventory_arabic_ingredient_4,
                            (Qty.format(ingredient.minStockAlert, ingredient.unit)).toString(),
                        ),
                    fontSize = 12.sp,
                    fontWeight = if (isLowStock) FontWeight.Bold else FontWeight.Normal,
                    color = if (isLowStock) PosDanger else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4. شريط مستوى الرصيد البصري
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                color = if (isLowStock) PosDanger else PosSuccess,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(8.dp))

            // 5. شريط أزرار الإجراءات السريعة (تزويد، هالك، جرد، سجل، وحدات، حد الأمان، حذف)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = onRestock,
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = PosSuccess.copy(alpha = 0.12f),
                            contentColor = PosSuccess,
                        ),
                ) {
                    Icon(Icons.Default.Upgrade, contentDescription = "تزويد", modifier = Modifier.size(18.dp))
                }

                FilledTonalIconButton(
                    onClick = onWaste,
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = PosDanger.copy(alpha = 0.12f),
                            contentColor = PosDanger,
                        ),
                ) {
                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = "تسجيل هالك", modifier = Modifier.size(18.dp))
                }

                FilledTonalIconButton(
                    onClick = onReconcile,
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = PosPrimary.copy(alpha = 0.12f),
                            contentColor = PosPrimary,
                        ),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "جرد وتسوية", modifier = Modifier.size(18.dp))
                }

                FilledTonalIconButton(
                    onClick = onViewHistory,
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                ) {
                    Icon(Icons.Default.History, contentDescription = "سجل الحركات", modifier = Modifier.size(18.dp))
                }

                if (onManageUnits != null) {
                    FilledTonalIconButton(
                        onClick = onManageUnits,
                        modifier = Modifier.size(36.dp),
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = PosPrimary.copy(alpha = 0.12f),
                                contentColor = PosPrimary,
                            ),
                    ) {
                        Icon(Icons.Default.Straighten, contentDescription = "وحدات القياس", modifier = Modifier.size(18.dp))
                    }
                }

                FilledTonalIconButton(
                    onClick = onEditThreshold,
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = PosPrimary.copy(alpha = 0.12f),
                            contentColor = PosPrimary,
                        ),
                ) {
                    Icon(Icons.Default.SettingsSuggest, contentDescription = "تعديل حد الأمان", modifier = Modifier.size(18.dp))
                }

                FilledTonalIconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "حذف", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
