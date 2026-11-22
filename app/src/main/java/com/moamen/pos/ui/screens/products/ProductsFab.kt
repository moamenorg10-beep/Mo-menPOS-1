package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.Category
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSecondary

/** زر الإضافة العائم: صنف في تبويب المنتجات، فئة في تبويب الفئات، وإضافة في تبويب الإضافات. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsFab(uiState: ProductsScreenState) {
    when (uiState.selectedTab) {
        0 -> {
            FloatingActionButton(
                onClick = { uiState.showAddProductDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.products_add_edit_product_1))
            }
        }

        1 -> {
            FloatingActionButton(
                onClick = { uiState.showAddCategoryDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.products_fab_1))
            }
        }

        2 -> {
            FloatingActionButton(
                onClick = { uiState.showAddAddonDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.products_add_edit_addon_dialog_1))
            }
        }
    }
}
