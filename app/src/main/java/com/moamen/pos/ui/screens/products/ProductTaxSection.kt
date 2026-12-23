package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.ui.viewmodel.ProductTaxChoice
import com.moamen.pos.ui.viewmodel.TaxRatesViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * قسم ضريبة المنتج في نموذجه: نسبة مخصصة (أو الافتراضية) وهل السعر شامل الضريبة. لا يظهر إلا عند تفعيل «نسب الضريبة
 * المتعددة»؛ بدونه يبقى كل منتج على النسبة العامة بسعر غير شامل (سلوك المتاجر القائمة).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductTaxSection(
    choice: ProductTaxChoice,
    onChange: (ProductTaxChoice) -> Unit,
) {
    val viewModel: TaxRatesViewModel = koinViewModel()
    val enabled by viewModel.multiRateEnabled.collectAsStateWithLifecycle()
    val rates by viewModel.rates.collectAsStateWithLifecycle()
    if (!enabled) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val usable = rates.filter { it.isActive || it.id == choice.taxRateId }
    val selected: TaxRate? = usable.firstOrNull { it.id == choice.taxRateId }
    val defaultLabel = stringResource(R.string.product_tax_rate_default)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = selected?.name ?: defaultLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.product_tax_rate_label)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(defaultLabel) },
                    onClick = {
                        onChange(choice.copy(taxRateId = null))
                        expanded = false
                    },
                )
                usable.filter { !it.isDefault }.forEach { rate ->
                    DropdownMenuItem(
                        text = { Text(rate.name) },
                        onClick = {
                            onChange(choice.copy(taxRateId = rate.id))
                            expanded = false
                        },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.product_price_includes_tax), modifier = Modifier.weight(1f, fill = false))
            Switch(checked = choice.priceIncludesTax, onCheckedChange = { onChange(choice.copy(priceIncludesTax = it)) })
        }
    }
}
