package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.Extension
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.util.AppSettings

/** تبويب إضافات الأصناف: البطاقة التعريفية والبحث وفلتر الفئات والقائمة أو الحالة الفارغة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductAddonsTab(
    viewModel: ProductsViewModel,
    uiState: ProductsScreenState,
    filteredAddons: List<ProductAddon>,
    addonCategoryFilterOptions: List<String>,
    allCategoriesList: List<Category>,
    allStockItems: List<StockItem>,
    appSettings: AppSettings,
) {
    // Addons View
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = PosPrimary.copy(alpha = 0.08f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, PosPrimary.copy(alpha = 0.2f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Info, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.products_product_addons_tab_2),
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 16.sp,
            )
        }
    }

    // Addons search
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = uiState.addonSearchQuery,
            onValueChange = { uiState.addonSearchQuery = it },
            placeholder = { Text(stringResource(R.string.products_product_addons_tab_4)) },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.products_product_addons_tab_5)) },
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
        )
    }

    // Addons Category Filters
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 6.dp),
    ) {
        items(addonCategoryFilterOptions) { catName ->
            val isCatHasAddons = allCategoriesList.any { it.name == catName && it.hasAddons }
            FilterChip(
                selected = uiState.selectedAddonCategoryFilter == catName,
                onClick = { uiState.selectedAddonCategoryFilter = catName },
                label = {
                    Text(
                        text = if (isCatHasAddons) "$catName ⭐" else catName,
                        fontSize = 12.sp,
                    )
                },
            )
        }
    }

    if (filteredAddons.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    Icons.Default.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text =
                        if (uiState.addonSearchQuery.isNotBlank()) {
                            stringResource(
                                R.string.products_product_addons_tab_1,
                            )
                        } else {
                            stringResource(R.string.products_product_addons_tab_6)
                        },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.products_product_addons_tab_7),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Button(
                    onClick = { uiState.showAddAddonDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.products_product_addons_tab_3))
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filteredAddons, key = { LazyKeys.addon(it.id) }) { addon ->
                val catObj = allCategoriesList.firstOrNull { it.name == addon.categoryName }
                val linkedStockItem = allStockItems.firstOrNull { it.id == addon.linkedStockItemId }
                ProductAddonCard(
                    addon = addon,
                    categoryHasAddons = catObj?.hasAddons == true,
                    linkedStockItemName = linkedStockItem?.let { "${it.name} (${it.unit})" },
                    currencySymbol = appSettings.currencySymbol,
                    onToggleAvailable = { viewModel.toggleProductAddonAvailability(addon) },
                    onEdit = { uiState.addonToEdit = addon },
                    onDelete = { viewModel.deleteProductAddon(addon.id) },
                )
            }
        }
    }
}
