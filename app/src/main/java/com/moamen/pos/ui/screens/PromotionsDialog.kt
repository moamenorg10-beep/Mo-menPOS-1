package com.moamen.pos.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.domain.pricing.engine.PromotionSchedule
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.viewmodel.PromotionForm
import com.moamen.pos.ui.viewmodel.PromotionsViewModel
import org.koin.androidx.compose.koinViewModel
import java.time.DayOfWeek
import java.time.format.TextStyle

private const val MAX_MATCHES = 5

@Composable
fun PromotionsDialog(onDismiss: () -> Unit) {
    val viewModel: PromotionsViewModel = koinViewModel()
    val promotions by viewModel.promotions.collectAsStateWithLifecycle()
    var confirmDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    // تبقى البنود محمّلة حتى يملأ زر «تعديل» النموذج
    val items by viewModel.items.collectAsStateWithLifecycle()

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.promotions_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!viewModel.allowed()) {
                    Text(stringResource(R.string.promotions_not_allowed))
                    return@Column
                }
                promotions.forEach { promotion ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(promotion.name, Modifier.weight(1f))
                        Switch(promotion.isActive, onCheckedChange = { viewModel.setActive(promotion.id, it) })
                        TextButton(onClick = { editingId = promotion.id }, enabled = items.any { it.promotionId == promotion.id }) {
                            Text(stringResource(R.string.promotions_edit))
                        }
                        TextButton(
                            onClick = {
                                if (confirmDeleteId == promotion.id) viewModel.delete(promotion.id)
                                confirmDeleteId = promotion.id
                            },
                        ) {
                            val label =
                                if (confirmDeleteId == promotion.id) R.string.promotions_confirm else R.string.promotions_delete
                            Text(stringResource(label))
                        }
                    }
                }
                HorizontalDivider()
                key(editingId) {
                    PromotionEditor(viewModel, editingId) { editingId = null }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.promotions_close)) } },
    )
}

@Suppress("LongMethod", "CyclomaticComplexMethod") // نموذج واحد متماسك
@Composable
private fun PromotionEditor(
    viewModel: PromotionsViewModel,
    editingId: Long?,
    onDone: () -> Unit,
) {
    val initial = editingId?.let(viewModel::formOf)
    val products by viewModel.products.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var byCategory by rememberSaveable { mutableStateOf(initial?.categoryId != null) }
    var search by rememberSaveable { mutableStateOf("") }
    var targetId by rememberSaveable { mutableStateOf<Long?>(initial?.productId ?: initial?.categoryId) }
    var isPercent by rememberSaveable { mutableStateOf(initial?.isPercent ?: true) }
    var value by rememberSaveable { mutableStateOf(initial?.value.orEmpty()) }
    var buy by rememberSaveable { mutableStateOf(initial?.buyUnits.orEmpty()) }
    var get by rememberSaveable { mutableStateOf(initial?.getUnits.orEmpty()) }
    var daysMask by rememberSaveable { mutableStateOf(initial?.daysMask ?: PromotionSchedule.ALL_DAYS) }
    var fromTime by rememberSaveable { mutableStateOf(initial?.fromTime.orEmpty()) }
    var toTime by rememberSaveable { mutableStateOf(initial?.toTime.orEmpty()) }
    var lastDay by rememberSaveable { mutableStateOf(initial?.lastDay.orEmpty()) }
    var firstDay by rememberSaveable { mutableStateOf(initial?.firstDay.orEmpty()) }
    var allUnits by rememberSaveable { mutableStateOf(initial?.allUnits ?: false) }
    var invalid by rememberSaveable { mutableStateOf(false) }

    Field(name, R.string.promotions_name) { name = it }
    Row {
        Chip(!byCategory, R.string.promotions_product) {
            byCategory = false
            targetId = null
        }
        Chip(byCategory, R.string.promotions_category) {
            byCategory = true
            targetId = null
        }
    }
    Field(search, R.string.promotions_search) { search = it }
    val options = if (byCategory) categories.map { it.id to it.name } else products.map { it.id to it.name }
    val selected = options.filter { it.first == targetId }
    val matches = options.filter { it.first != targetId && it.second.contains(search.trim(), ignoreCase = true) }
    (selected + matches.take(MAX_MATCHES)).forEach { (id, label) ->
        FilterChip(selected = id == targetId, onClick = { targetId = id }, label = { Text(label) })
    }
    Row {
        Chip(isPercent, R.string.promotions_percent) { isPercent = true }
        Chip(!isPercent, R.string.promotions_fixed_price) { isPercent = false }
    }
    Field(value, R.string.promotions_value) { value = it }
    Row {
        Chip(!allUnits, R.string.promotions_mode_next) { allUnits = false }
        Chip(allUnits, R.string.promotions_mode_all) { allUnits = true }
    }
    if (allUnits) {
        Field(buy, R.string.promotions_min_qty) { buy = it }
    } else {
        Field(buy, R.string.promotions_buy) { buy = it }
        Field(get, R.string.promotions_get) { get = it }
    }
    val locale = LocalLocale.current.platformLocale
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        DayOfWeek.entries.forEach { day ->
            val bit = PromotionSchedule.dayBit(day)
            FilterChip(
                selected = daysMask and bit != 0,
                onClick = { daysMask = daysMask xor bit },
                label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
            )
        }
    }
    Field(fromTime, R.string.promotions_from) { fromTime = it }
    Field(toTime, R.string.promotions_to) { toTime = it }
    Field(firstDay, R.string.promotions_first_day) { firstDay = it }
    Field(lastDay, R.string.promotions_last_day) { lastDay = it }
    if (invalid) Text(stringResource(R.string.promotions_invalid))
    TextButton(
        onClick = {
            val form =
                PromotionForm(
                    name = name,
                    productId = targetId.takeUnless { byCategory },
                    categoryId = targetId.takeIf { byCategory },
                    isPercent = isPercent,
                    value = value,
                    buyUnits = buy,
                    getUnits = get,
                    daysMask = daysMask,
                    fromTime = fromTime,
                    toTime = toTime,
                    lastDay = lastDay,
                    firstDay = firstDay,
                    allUnits = allUnits,
                )
            invalid = !viewModel.save(form, editingId)
            if (!invalid) {
                name = ""
                value = ""
                buy = ""
                get = ""
                targetId = null
                onDone()
            }
        },
    ) { Text(stringResource(if (editingId == null) R.string.promotions_add else R.string.promotions_save)) }
    if (editingId != null) {
        TextButton(onClick = onDone) { Text(stringResource(R.string.promotions_cancel_edit)) }
    }
}

@Composable
internal fun Field(
    value: String,
    label: Int,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(stringResource(label)) }, singleLine = true)
}

@Composable
internal fun Chip(
    selected: Boolean,
    label: Int,
    onClick: () -> Unit,
) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(stringResource(label)) })
}
