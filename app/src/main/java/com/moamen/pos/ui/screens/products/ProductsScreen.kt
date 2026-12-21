package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
    onNavigateToInventory: () -> Unit = {},
) {
    val productsViewModel: ProductsViewModel = koinViewModel()
    val allProductViews by productsViewModel.productViews.collectAsStateWithLifecycle()
    val extraBarcodes by productsViewModel.productExtraBarcodes.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategoryNames.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    val allAddons by productsViewModel.productAddons.collectAsStateWithLifecycle()
    val allCategoriesList by productsViewModel.categories.collectAsStateWithLifecycle()
    val allStockItems by productsViewModel.stockItems.collectAsStateWithLifecycle()

    // حالة الشاشة: التبويب والبحث والفلاتر والحوارات الظاهرة
    val uiState = remember { ProductsScreenState() }

    // المنتج يحمل معرّف الفئة؛ الواجهة تعرض وتفلتر بالاسم
    val categoryNameById = remember(allCategoriesList) { allCategoriesList.associate { it.id to it.name } }

    val nestedCategories = productsViewModel.features.isOn(FeatureId.NESTED_CATEGORIES, appSettings)

    // null = «الكل»؛ وإلا الفئة المختارة (ومعها أحفادها إن كانت التصنيفات المتداخلة مفعّلة)
    val filterCategoryIds =
        remember(uiState.selectedCategoryFilter, allCategoriesList, nestedCategories) {
            if (uiState.selectedCategoryFilter == "الكل") {
                null
            } else {
                categoryIdsForFilter(allCategoriesList, uiState.selectedCategoryFilter, nestedCategories).orEmpty()
            }
        }

    val filteredProducts =
        remember(allProductViews, uiState.searchQuery, filterCategoryIds, extraBarcodes) {
            allProductViews.filter { pv ->
                (filterCategoryIds == null || pv.product.categoryId in filterCategoryIds) &&
                    (
                        pv.product.name.contains(uiState.searchQuery, ignoreCase = true) ||
                            pv.product.barcode
                                .orEmpty()
                                .contains(uiState.searchQuery) ||
                            // باركود متغير أو وحدة تحويل (كرتونة) يجد المنتج صاحبه
                            extraBarcodes[pv.product.id].orEmpty().any { it.contains(uiState.searchQuery) }
                    )
            }
        }

    val filteredAddons =
        remember(allAddons, uiState.addonSearchQuery, uiState.selectedAddonCategoryFilter) {
            allAddons.filter { addon ->
                (uiState.selectedAddonCategoryFilter == "الكل" || addon.categoryName == uiState.selectedAddonCategoryFilter) &&
                    (addon.name.contains(uiState.addonSearchQuery, ignoreCase = true) || addon.categoryName.contains(uiState.addonSearchQuery, ignoreCase = true))
            }
        }

    val addonCategoryFilterOptions =
        remember(allCategoriesList) {
            val list = mutableListOf("الكل")
            allCategoriesList.forEach { cat ->
                val n = cat.name.trim()
                if (n.isNotEmpty() && n != "الكل" && !list.contains(n)) {
                    list.add(n)
                }
            }
            list
        }

    val actualCategoriesCount =
        remember(allCategoriesList) {
            allCategoriesList.count { it.name.trim() != "الكل" }
        }

    val productCountByCategoryId =
        remember(allProductViews) {
            allProductViews.groupBy { it.product.categoryId ?: -1L }.mapValues { it.value.size }
        }

    Scaffold(
        topBar = {
            ProductsTopBar(
                uiState = uiState,
                onBack = onBack,
                onNavigateToInventory = onNavigateToInventory,
            )
        },
        floatingActionButton = {
            ProductsFab(uiState = uiState)
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            ProductsTabRow(
                uiState = uiState,
                filteredProducts = filteredProducts,
                allCategoriesCount = actualCategoriesCount,
                allAddons = allAddons,
            )

            when (uiState.selectedTab) {
                0 -> {
                    ProductsListTab(
                        uiState = uiState,
                        filteredProducts = filteredProducts,
                        allCategories = allCategories,
                        appSettings = appSettings,
                        categoryNameById = categoryNameById,
                    )
                }

                1 -> {
                    ProductCategoriesTab(
                        uiState = uiState,
                        categoriesList = allCategoriesList,
                        productCountByCategoryId = productCountByCategoryId,
                        onAddCategory = { uiState.showAddCategoryDialog = true },
                        onEditCategory = { category -> uiState.categoryToEdit = category },
                        onDeleteCategory = { category -> uiState.categoryToDelete = category },
                        nested = nestedCategories,
                    )
                }

                2 -> {
                    ProductAddonsTab(
                        viewModel = productsViewModel,
                        uiState = uiState,
                        filteredAddons = filteredAddons,
                        addonCategoryFilterOptions = addonCategoryFilterOptions,
                        allCategoriesList = allCategoriesList,
                        allStockItems = allStockItems,
                        appSettings = appSettings,
                    )
                }
            }
        }
    }

    ProductsDialogsHost(
        viewModel = productsViewModel,
        uiState = uiState,
        allCategories = allCategories,
        allCategoriesList = allCategoriesList,
        allStockItems = allStockItems,
        appSettings = appSettings,
    )
}
