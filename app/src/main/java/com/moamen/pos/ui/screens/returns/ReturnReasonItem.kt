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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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

/** قيم خطوة "سبب المرتجع وطريقة الرد". */
data class ReturnReasonState(
    val selectedReason: String,
    val customReason: String,
    val refundMethod: String,
    val allowCustomerCredit: Boolean,
    val shouldRestockBOM: Boolean,
)

class ReturnReasonActions(
    val onSelectedReasonChange: (String) -> Unit,
    val onCustomReasonChange: (String) -> Unit,
    val onRefundMethodChange: (String) -> Unit,
    val onShouldRestockBOMChange: (Boolean) -> Unit,
)

fun LazyListScope.returnReasonItem(
    state: ReturnReasonState,
    actions: ReturnReasonActions,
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
                ReturnReasonHeader()
                Spacer(modifier = Modifier.height(14.dp))
                ReasonSelector(state, actions)
                Spacer(modifier = Modifier.height(16.dp))
                RefundMethodSelector(state, actions.onRefundMethodChange)
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))
                RestockSwitchRow(state.shouldRestockBOM, actions.onShouldRestockBOMChange)
            }
        }
    }
}

@Composable
private fun ReturnReasonHeader() {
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
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(6.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReasonSelector(
    state: ReturnReasonState,
    actions: ReturnReasonActions,
) {
    val otherReason = stringResource(R.string.returns_return_confirm_dialog_1)
    val reasons =
        listOf(
            stringResource(R.string.returns_return_reason_item_12),
            stringResource(R.string.returns_return_reason_item_7),
            stringResource(R.string.returns_return_reason_item_5),
            stringResource(R.string.returns_return_reason_item_6),
            otherReason,
        )
    SectionLabel(stringResource(R.string.returns_return_reason_item_10))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        reasons.forEach { r ->
            FilterChip(
                selected = state.selectedReason == r,
                onClick = { actions.onSelectedReasonChange(r) },
                label = { Text(r, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Rose600.copy(alpha = 0.15f),
                        selectedLabelColor = Rose600,
                    ),
            )
        }
    }
    if (state.selectedReason == otherReason) {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = state.customReason,
            onValueChange = actions.onCustomReasonChange,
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
}

@Composable
private fun RefundMethodSelector(
    state: ReturnReasonState,
    onRefundMethodChange: (String) -> Unit,
) {
    val cash = stringResource(R.string.common_cash)
    val bankCard = stringResource(R.string.returns_return_reason_item_4)
    val methods =
        listOfNotNull(
            cash,
            bankCard,
            stringResource(R.string.returns_return_reason_item_9).takeIf { state.allowCustomerCredit },
        )
    SectionLabel(stringResource(R.string.returns_return_reason_item_11))
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        methods.forEach { m ->
            val icon =
                when (m) {
                    cash -> Icons.Default.LocalAtm
                    bankCard -> Icons.Default.Payment
                    else -> Icons.AutoMirrored.Filled.ReceiptLong
                }
            RefundMethodCard(
                label = m,
                icon = icon,
                selected = state.refundMethod == m,
                onClick = { onRefundMethodChange(m) },
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (state.refundMethod == cash) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.returns_return_reason_item_13),
            fontSize = 11.sp,
            color = Sky600,
        )
    }
}

@Composable
private fun RefundMethodCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = if (selected) Rose600.copy(alpha = 0.12f) else scheme.surfaceVariant),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) Rose600 else scheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) Rose600 else scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) Rose600 else scheme.onSurface,
            )
        }
    }
}

@Composable
private fun RestockSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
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
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = PosSuccess,
                ),
        )
    }
}
