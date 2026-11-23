package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.ui.icons.Category
import com.moamen.pos.ui.icons.Extension
import com.moamen.pos.ui.icons.Inventory2
import com.moamen.pos.ui.theme.PosPrimary

/** شريط تبويبات المنتجات، الفئات، وإضافات الأصناف مع العدادات. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsTabRow(
    uiState: ProductsScreenState,
    filteredProducts: List<ProductView>,
    allCategoriesCount: Int,
    allAddons: List<ProductAddon>,
) {
    PrimaryTabRow(
        selectedTabIndex = uiState.selectedTab,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = PosPrimary,
    ) {
        Tab(
            selected = uiState.selectedTab == 0,
            onClick = { uiState.selectedTab = 0 },
            text = { Text(stringResource(R.string.products_tab_row_3, filteredProducts.size), fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        Tab(
            selected = uiState.selectedTab == 1,
            onClick = { uiState.selectedTab = 1 },
            text = { Text(stringResource(R.string.products_tab_row_2, allCategoriesCount.toString()), fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        Tab(
            selected = uiState.selectedTab == 2,
            onClick = { uiState.selectedTab = 2 },
            text = { Text(stringResource(R.string.products_tab_row_1, allAddons.size), fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
    }
}
