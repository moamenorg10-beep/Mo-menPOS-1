package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.isInvalidNumber
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.ShiftsViewModel

private const val DIALOG_WIDTH_FRACTION = 0.95f

@Composable
internal fun CashAdjustmentDialog(
    visible: Boolean,
    currencySymbol: String,
    overrideGate: OverrideGate,
    shiftsViewModel: ShiftsViewModel,
    onDismiss: () -> Unit,
) {
    // الحالة تُعلن قبل فحص الظهور حتى تبقى المدخلات إن أُغلقت النافذة وفُتحت من جديد
    var adjustmentType by rememberSaveable { mutableStateOf(CashTxType.IN) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var reasonInput by rememberSaveable { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    if (!visible) return

    val context = LocalContext.current
    val defaultReason =
        stringResource(
            if (adjustmentType == CashTxType.IN) R.string.cash_drawer_default_reason_in else R.string.cash_drawer_default_reason_out,
        )
    val submit: () -> Unit = {
        val amount = amountInput.toInputDouble() ?: 0.0
        if (amountInput.isInvalidNumber()) {
            Toast.makeText(context, R.string.input_invalid_number, Toast.LENGTH_LONG).show()
        } else if (amount.isFinite() && amount > 0 && !isSaving) {
            overrideGate.run(setOf(ActionPermission.CASH_MOVEMENT)) {
                isSaving = true
                shiftsViewModel.addCashAdjustment(
                    type = adjustmentType,
                    amount = amount,
                    reason = reasonInput.ifBlank { defaultReason },
                ) { success, message ->
                    isSaving = false
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    if (success) {
                        onDismiss()
                        amountInput = ""
                        reasonInput = ""
                    }
                }
            }
        }
    }

    AdjustmentWindow(onDismiss) {
        Text(
            text = stringResource(R.string.cash_drawer_screen_8),
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = PosPrimary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        DirectionSelector(adjustmentType) { adjustmentType = it }
        Spacer(modifier = Modifier.height(10.dp))
        AdjustmentField(amountInput, stringResource(R.string.cash_drawer_screen_1, currencySymbol)) { amountInput = it }
        Spacer(modifier = Modifier.height(8.dp))
        AdjustmentField(reasonInput, stringResource(R.string.cash_drawer_screen_5)) { reasonInput = it }
        Spacer(modifier = Modifier.height(16.dp))
        DialogActions(onDismiss, submit)
    }
}

/** إطار النافذة: بطاقة قابلة للتمرير بعرض محدود. */
@Composable
private fun AdjustmentWindow(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    FullScreenWindow(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier =
                    Modifier
                        .fillMaxWidth(DIALOG_WIDTH_FRACTION)
                        .widthIn(max = 500.dp)
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .imePadding(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun DirectionSelector(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DirectionButton(
            label = stringResource(R.string.cash_drawer_screen_12),
            selected = selected == CashTxType.IN,
            activeColor = PosSuccess,
            onClick = { onSelect(CashTxType.IN) },
            modifier = Modifier.weight(1f),
        )
        DirectionButton(
            label = stringResource(R.string.cash_drawer_screen_11),
            selected = selected == CashTxType.OUT,
            activeColor = PosDanger,
            onClick = { onSelect(CashTxType.OUT) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DirectionButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = if (selected) activeColor else scheme.surfaceVariant),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Text(
            label,
            color = if (selected) Color.White else scheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
    }
}

@Composable
private fun AdjustmentField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PosPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            ),
    )
}

@Composable
private fun DialogActions(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = onDismiss) {
            Text(
                stringResource(R.string.common_cancel),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
            onClick = onConfirm,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
        ) {
            Text(
                stringResource(R.string.cash_drawer_screen_2),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }
    }
}
