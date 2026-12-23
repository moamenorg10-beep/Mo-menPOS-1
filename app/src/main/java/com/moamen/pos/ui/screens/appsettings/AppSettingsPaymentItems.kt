@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.appsettings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.domain.pricing.engine.RoundingDirection
import com.moamen.pos.ui.screens.PaymentTypesDialog
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money

private const val NO_ROUNDING = 0L
private const val STEP_FIVE = 5L
private const val STEP_QUARTER = 25L
private const val STEP_HALF = 50L
private const val STEP_WHOLE = 100L
private val ROUNDING_STEPS = listOf(NO_ROUNDING, STEP_FIVE, STEP_QUARTER, STEP_HALF, STEP_WHOLE)

/** طرق الدفع الإضافية وتقريب المبلغ النهائي (المرحلة 4). */
@Composable
internal fun PaymentSettingsItems(
    settings: AppSettings,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var showTypes by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        TextButton(onClick = { showTypes = true }) { Text(stringResource(R.string.payment_types_title)) }
        Text(stringResource(R.string.rounding_title), fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ROUNDING_STEPS.forEach { step ->
                FilterChip(
                    selected = settings.cashRoundingStep == step,
                    onClick = { applyAndSave(settings.copy(cashRoundingStep = step)) },
                    label = { Text(if (step == 0L) stringResource(R.string.rounding_off) else Money.format(step)) },
                )
            }
        }
        if (settings.cashRoundingStep > 0L) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoundingDirection.entries.forEach { direction ->
                    val label =
                        when (direction) {
                            RoundingDirection.NEAREST -> R.string.rounding_nearest
                            RoundingDirection.UP -> R.string.rounding_up
                            RoundingDirection.DOWN -> R.string.rounding_down
                        }
                    FilterChip(
                        selected = settings.cashRoundingDirection == direction.name,
                        onClick = { applyAndSave(settings.copy(cashRoundingDirection = direction.name)) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }
    }
    if (showTypes) PaymentTypesDialog(onDismiss = { showTypes = false })
}
