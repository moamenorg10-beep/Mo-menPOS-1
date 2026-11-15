package com.moamen.pos.ui.screens.products

import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.theme.PosPrimary

/** الشريط العلوي لشاشة المنتجات: رجوع، وبحث بالباركود، وانتقال إلى المخزن. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsTopBar(
    uiState: ProductsScreenState,
    onBack: () -> Unit,
    onNavigateToInventory: () -> Unit,
) {
    TopAppBar(
        title = { Text("إدارة المنتجات والمخزون", fontWeight = FontWeight.Bold) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
            }
        },
        actions = {
            IconButton(onClick = { uiState.showSearchBarcodeScanner = true }) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "بحث بالباركود")
            }
            IconButton(onClick = onNavigateToInventory) {
                Icon(Icons.Default.Inventory, contentDescription = "الذهاب إلى المخزن")
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = PosPrimary,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White,
            ),
    )
}
