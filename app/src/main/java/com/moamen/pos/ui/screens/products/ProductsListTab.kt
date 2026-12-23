package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.AppSettings

/** تبويب المنتجات: البحث وفلتر الفئات وقائمة المنتجات. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsListTab(
    uiState: ProductsScreenState,
    filteredProducts: List<ProductView>,
    allCategories: List<String>,
    appSettings: AppSettings,
    categoryNameById: Map<Long, String> = emptyMap(),
) {
    ProductsSearchBar(uiState)

    // Categories Filter Scroll
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        item {
            FilterChip(
                selected = uiState.selectedCategoryFilter == "الكل",
                onClick = { uiState.selectedCategoryFilter = "الكل" },
                label = { Text(stringResource(R.string.common_all)) },
            )
        }
        items(allCategories.filter { it != "الكل" }) { cat ->
            FilterChip(
                selected = uiState.selectedCategoryFilter == cat,
                onClick = { uiState.selectedCategoryFilter = cat },
                label = { Text(cat) },
            )
        }
    }

    // Products List
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(filteredProducts, key = { LazyKeys.product(it.product.id) }) { pv ->
            ProductItemCard(
                productView = pv,
                currencySymbol = appSettings.currencySymbol,
                categoryName =
                    pv.product.categoryId
                        ?.let { categoryNameById[it] }
                        .orEmpty(),
                onEdit = { uiState.productToEdit = pv },
                onDelete = { uiState.productToDelete = pv },
                onManageVariants = { uiState.productForVariants = pv },
            )
        }
    }
}

/** شريط البحث وبداخله زر مسح الباركود. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductsSearchBar(uiState: ProductsScreenState) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = { uiState.searchQuery = it },
            placeholder = { Text(stringResource(R.string.products_list_tab_1)) },
            modifier = Modifier.weight(1f),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.products_list_tab_2)) },
            trailingIcon = {
                IconButton(onClick = { uiState.showSearchBarcodeScanner = true }) {
                    Icon(
                        Icons.Default.QrCodeScanner,
                        contentDescription = stringResource(R.string.products_top_bar_3),
                        tint = PosPrimary,
                    )
                }
            },
            singleLine = true,
        )
    }
}
