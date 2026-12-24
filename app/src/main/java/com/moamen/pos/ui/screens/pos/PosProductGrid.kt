package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Product
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings

/** شريط البحث وتصنيفات المنتجات وشبكة المنتجات للبيع في شاشة نقطة البيع. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosProductGrid(
    viewModel: PosViewModel,
    appSettings: AppSettings,
    searchQuery: String,
    selectedCategory: String,
    categories: List<String>,
    products: List<Product>,
    cart: List<CartItem>,
    onBarcodeClick: () -> Unit,
    onItemForNote: (CartItem) -> Unit,
) {
// أسماء الفئات بمعرّفها (المنتج يحمل معرّف الفئة فقط)
    val categoryRows by viewModel.allCategories.collectAsStateWithLifecycle()
    val categoryNameById = remember(categoryRows) { categoryRows.associate { it.id to it.name } }

// شريط البحث
    OutlinedTextField(
        value = searchQuery,
        onValueChange = { viewModel.setSearchQuery(it) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.common_search)) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear))
                    }
                }
                if (appSettings.enableBarcodeScanner) {
                    IconButton(
                        onClick = { onBarcodeClick() },
                        modifier = Modifier.testTag("pos_search_barcode_scanner"),
                    ) {
                        Icon(
                            Icons.Default.QrCodeScanner,
                            contentDescription = stringResource(R.string.pos_product_grid_1),
                            tint = PosPrimary,
                        )
                    }
                }
            }
        },
        placeholder = {
            Text(stringResource(R.string.pos_product_grid_2))
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("pos_search_input"),
    )

// تصنيفات المأكولات والمشروبات
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(categories) { category ->
            val isSelected = (selectedCategory == category) || (selectedCategory == "All" && category == "الكل")
            FilterChip(
                selected = isSelected,
                onClick = { viewModel.setSelectedCategory(if (category == "الكل") "All" else category) },
                label = { Text(category) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PosPrimary,
                        selectedLabelColor = Color.White,
                    ),
                modifier = Modifier.testTag("filter_chip_$category"),
            )
        }
    }

// قائمة المنتجات المعروضة للبيع
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 145.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
            Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
                .testTag("pos_products_grid"),
    ) {
        if (products.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text =
                            if (searchQuery.isBlank()) {
                                stringResource(
                                    R.string.pos_product_grid_3,
                                )
                            } else {
                                stringResource(R.string.pos_product_grid_4)
                            },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(products, key = { LazyKeys.product(it.id) }) { product ->
            val inCartQuantity = cart.filter { it.product.id == product.id && !it.isCancelled }.sumOf { it.quantity }
            ArabicProductPosCard(
                product = product,
                categoryName = product.categoryId?.let { categoryNameById[it] }.orEmpty(),
                inCartCount = inCartQuantity,
                currencySymbol = appSettings.currencySymbol,
                onAdd = { viewModel.requestAddProduct(product) },
                onCustomize = {
                    if (inCartQuantity == 0L) viewModel.requestAddProduct(product)
                    // آخر سطر للمنتج ينفع يتعدّل (المرسل للمطبخ مقفول)
                    val current =
                        viewModel.cart.value.lastOrNull {
                            it.product.id == product.id && (!it.isSent || viewModel.editingOrderId.value != null)
                        }
                    if (current != null) {
                        onItemForNote(current)
                    }
                },
            )
        }
    }
}
