package com.moamen.pos.ui.screens.purchases

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.PersonAdd
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseSupplierCard(
    uiState: PurchasesScreenState,
    suppliers: List<Supplier>,
    appSettings: AppSettings,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, tint = PosPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.purchases_purchase_supplier_3),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = { uiState.showQuickAddSupplierDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.purchases_purchase_supplier_2),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            SearchableDropdown(
                label = stringResource(R.string.purchases_purchase_supplier_5),
                options = suppliers,
                selectedOption = uiState.selectedSupplier,
                onOptionSelected = { uiState.selectedSupplier = it },
                optionToString = { it.name },
                itemSecondaryText = { "${it.category} • ${it.phone}" },
                placeholder = stringResource(R.string.purchases_purchase_supplier_4),
                searchPlaceholder = stringResource(R.string.purchases_purchase_supplier_6),
                leadingIcon = { Icon(Icons.Default.LocalShipping, contentDescription = null, tint = PosPrimary) },
                modifier = Modifier.fillMaxWidth(),
            )

            uiState.selectedSupplier?.let { supp ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.purchases_purchase_supplier_7, supp.category.toString()),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                stringResource(R.string.common_12, (supp.phone.ifBlank { stringResource(R.string.common_35) }).toString()),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (supp.balance > 0) MaterialTheme.colorScheme.errorContainer else PosSuccess.copy(alpha = 0.15f),
                        ) {
                            Text(
                                text =
                                    if (supp.balance > 0) {
                                        stringResource(
                                            R.string.purchases_purchase_supplier_8,
                                            Money.format(supp.balance).toString(),
                                            appSettings.currencySymbol.toString(),
                                        )
                                    } else {
                                        stringResource(R.string.purchases_purchase_supplier_1)
                                    },
                                color = if (supp.balance > 0) MaterialTheme.colorScheme.error else PosSuccess,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
