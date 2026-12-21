package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.viewmodel.ReorderViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * حقلا إعادة الطلب في نافذة حد التنبيه (المرحلة 5ب): الكمية المفضّلة ومورد الصنف.
 * [onSupplierChange] يستلم null لـ«بلا مورد».
 */
@Composable
internal fun ReorderSettingsFields(
    unit: String,
    preferredText: String,
    onPreferredChange: (String) -> Unit,
    supplierId: Long?,
    onSupplierChange: (Long?) -> Unit,
) {
    val viewModel: ReorderViewModel = koinViewModel()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.loadSuppliers() }
    val selectedName = suppliers.firstOrNull { it.id == supplierId }?.name ?: stringResource(R.string.ro_threshold_no_supplier)

    Column(modifier = Modifier.padding(top = 12.dp)) {
        OutlinedTextField(
            value = preferredText,
            onValueChange = onPreferredChange,
            label = { Text(stringResource(R.string.ro_threshold_preferred, unit)) },
            supportingText = { Text(stringResource(R.string.ro_threshold_preferred_hint), fontSize = 11.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("preferred_qty_input"),
        )
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("reorder_supplier_button"),
        ) {
            Text(
                text = stringResource(R.string.ro_threshold_supplier) + ": " + selectedName,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ro_threshold_no_supplier)) },
                onClick = {
                    expanded = false
                    onSupplierChange(null)
                },
            )
            suppliers.forEach { supplier ->
                DropdownMenuItem(
                    text = { Text(supplier.name) },
                    onClick = {
                        expanded = false
                        onSupplierChange(supplier.id)
                    },
                )
            }
        }
    }
}
