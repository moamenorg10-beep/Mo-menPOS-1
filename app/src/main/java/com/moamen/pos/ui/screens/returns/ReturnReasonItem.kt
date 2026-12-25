package com.moamen.pos.ui.screens.returns

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.Payment
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.theme.Sky600

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.ReturnReasonItem(
    selectedReason: String,
    customReason: String,
    refundMethod: String,
    allowCustomerCredit: Boolean,
    shouldRestockBOM: Boolean,
    onSelectedReasonChange: (String) -> Unit,
    onCustomReasonChange: (String) -> Unit,
    onRefundMethodChange: (String) -> Unit,
    onShouldRestockBOMChange: (Boolean) -> Unit,
) {
    // Step 3: Return Reason, Method & BOM Restock
    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Rose600.copy(alpha = 0.12f),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "3",
                                fontWeight = FontWeight.Bold,
                                color = Rose600,
                                fontSize = 15.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.returns_return_reason_item_8),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Reason Selector
                Text(
                    text = stringResource(R.string.returns_return_reason_item_10),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val reasons =
                        listOf(
                            stringResource(R.string.returns_return_reason_item_12),
                            stringResource(R.string.returns_return_reason_item_7),
                            stringResource(R.string.returns_return_reason_item_5),
                            stringResource(R.string.returns_return_reason_item_6),
                            stringResource(R.string.returns_return_confirm_dialog_1),
                        )
                    reasons.forEach { r ->
                        FilterChip(
                            selected = selectedReason == r,
                            onClick = { onSelectedReasonChange(r) },
                            label = { Text(r, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Rose600.copy(alpha = 0.15f),
                                    selectedLabelColor = Rose600,
                                ),
                        )
                    }
                }

                if (selectedReason == "أخرى") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customReason,
                        onValueChange = { onCustomReasonChange(it) },
                        placeholder = {
                            Text(
                                stringResource(R.string.returns_return_reason_item_3),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        maxLines = 1,
                        shape = RoundedCornerShape(10.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Refund Payment Method Selector
                Text(
                    text = stringResource(R.string.returns_return_reason_item_11),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val methods =
                        listOfNotNull(
                            stringResource(R.string.common_cash),
                            stringResource(R.string.returns_return_reason_item_4),
                            stringResource(R.string.returns_return_reason_item_9).takeIf { allowCustomerCredit },
                        )
                    methods.forEach { m ->
                        Card(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clickable { onRefundMethodChange(m) },
                            shape = RoundedCornerShape(10.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = if (refundMethod == m) Rose600.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            border =
                                BorderStroke(
                                    if (refundMethod == m) 1.5.dp else 1.dp,
                                    if (refundMethod == m) Rose600 else MaterialTheme.colorScheme.outlineVariant,
                                ),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    when (m) {
                                        "نقدي" -> Icons.Default.LocalAtm
                                        "بطاقة بنكية" -> Icons.Default.Payment
                                        else -> Icons.AutoMirrored.Filled.ReceiptLong
                                    },
                                    contentDescription = null,
                                    tint = if (refundMethod == m) Rose600 else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = m,
                                    fontSize = 11.sp,
                                    fontWeight = if (refundMethod == m) FontWeight.Bold else FontWeight.Normal,
                                    color = if (refundMethod == m) Rose600 else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (refundMethod == "نقدي") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.returns_return_reason_item_13),
                        fontSize = 11.sp,
                        color = Sky600,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))

                // BOM Restock Switch
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Default.Inventory,
                            contentDescription = null,
                            tint = PosSuccess,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.returns_return_reason_item_2),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.returns_return_reason_item_1),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = shouldRestockBOM,
                        onCheckedChange = { onShouldRestockBOMChange(it) },
                        colors =
                            SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PosSuccess,
                            ),
                    )
                }
            }
        }
    }
}
