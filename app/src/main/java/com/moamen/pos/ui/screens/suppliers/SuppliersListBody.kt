package com.moamen.pos.ui.screens.suppliers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.util.AppSettings

/** عنوان القائمة ثم الحالة الفارغة أو قائمة الموردين. */
@Composable
fun ColumnScope.SuppliersListBody(
    uiState: SuppliersScreenState,
    filteredSuppliers: List<Supplier>,
    appSettings: AppSettings,
) {
    Text(
        stringResource(R.string.suppliers_list_body_1),
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onBackground,
    )

    Spacer(modifier = Modifier.height(8.dp))

    if (filteredSuppliers.isEmpty()) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.suppliers_list_body_2), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(filteredSuppliers, key = { LazyKeys.supplier(it.id) }) { supplier ->
                SupplierCard(
                    supplier = supplier,
                    currencySymbol = appSettings.currencySymbol,
                    onClick = { uiState.selectedSupplierForDetails = supplier },
                    onPayDebt = { uiState.supplierToPayDebt = supplier },
                    onEdit = {
                        uiState.supplierToEdit = supplier
                        uiState.editSupplierNameInput = supplier.name
                        uiState.editSupplierCategoryInput = supplier.category
                        uiState.editSupplierPhoneInput = supplier.phone
                        uiState.editSupplierAddressInput = supplier.address
                        uiState.editSupplierEmailInput = supplier.email
                    },
                    onDelete = { uiState.supplierToDelete = supplier },
                )
            }
            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}
