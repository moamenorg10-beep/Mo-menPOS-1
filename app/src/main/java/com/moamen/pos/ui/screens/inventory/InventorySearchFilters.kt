package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.screens.barcode.InvoiceScanButton
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventorySearchFilters(
    ingredients: List<Ingredient>,
    lowStockItems: List<Ingredient>,
    uiState: InventoryScreenState,
    categories: List<String> = emptyList(),
) {
    // شريط البحث والفلترة
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
    ) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = { uiState.searchQuery = it },
            placeholder = { Text(stringResource(R.string.inventory_search_filters_1)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = {
                InvoiceScanButton(
                    onScanned = { uiState.searchQuery = it },
                    testTag = "inventory_scan_button",
                    contentDescriptionRes = R.string.inventory_scan_button,
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("inventory_search_input"),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PosPrimary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item {
                FilterChip(
                    selected = uiState.selectedFilter == "ALL",
                    onClick = { uiState.selectedFilter = "ALL" },
                    label = { Text(stringResource(R.string.inventory_search_filters_2, ingredients.size)) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PosPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                )
            }
            item {
                FilterChip(
                    selected = uiState.selectedFilter == "LOW_STOCK",
                    onClick = { uiState.selectedFilter = "LOW_STOCK" },
                    label = { Text(stringResource(R.string.inventory_search_filters_4, lowStockItems.size), fontWeight = FontWeight.Bold) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PosDanger,
                            selectedLabelColor = Color.White,
                            containerColor = if (lowStockItems.isNotEmpty()) PosDanger.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            labelColor = if (lowStockItems.isNotEmpty()) PosDanger else MaterialTheme.colorScheme.onSurface,
                        ),
                )
            }
            item {
                FilterChip(
                    selected = uiState.selectedFilter == "IN_STOCK",
                    onClick = { uiState.selectedFilter = "IN_STOCK" },
                    label = { Text(stringResource(R.string.inventory_search_filters_5, ingredients.size - lowStockItems.size)) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PosSuccess,
                            selectedLabelColor = Color.White,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                )
            }
        }

        if (categories.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("inventory_category_filter"),
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { uiState.selectedCategory = null },
                        label = { Text(stringResource(R.string.inventory_search_filters_3)) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosPrimary,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
                items(categories, key = { it }) { cat ->
                    FilterChip(
                        selected = uiState.selectedCategory?.let { StockCategories.matches(it, cat) } == true,
                        onClick = { uiState.selectedCategory = cat },
                        label = { Text(cat) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosPrimary,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.selectedCategory == "",
                        onClick = { uiState.selectedCategory = "" },
                        label = { Text(StockCategories.NONE_LABEL) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosPrimary,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
            }
        }
    }
}
