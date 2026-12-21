package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.util.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MS = 5_000L

/** Owns POS catalog streams and search/category filtering, separate from cart and checkout orchestration. */
internal class PosCatalogOperations(
    scope: CoroutineScope,
    repository: PosRepository,
    appSettings: StateFlow<AppSettings>,
    features: FeatureGate,
) {
    val allProducts: StateFlow<List<Product>> =
        repository.allProducts.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val searchQuery = MutableStateFlow("")
    val searchQueryState: StateFlow<String> = searchQuery.asStateFlow()

    private val selectedCategory = MutableStateFlow(CategoryNames.ALL)
    val selectedCategoryState: StateFlow<String> = selectedCategory.asStateFlow()

    val filteredProducts: StateFlow<List<Product>> =
        combine(
            allProducts,
            searchQuery,
            selectedCategory,
            repository.allCategories,
            appSettings,
        ) { products, query, category, categoryRows, settings ->
            filterPosProducts(
                products,
                PosProductFilterCriteria(
                    query = query,
                    category = category,
                    allSelected = category == "All" || category == CategoryNames.ALL,
                    categoryRows = categoryRows,
                    nested = features.isOn(FeatureId.NESTED_CATEGORIES, settings),
                ),
            )
        }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allCategories: StateFlow<List<Category>> =
        repository.allCategories.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allCategoryNames: StateFlow<List<String>> =
        repository.allCategories
            .combine(repository.allProducts) { categories, _ ->
                val fromDb = categories.map { it.name.trim() }.filter { it.isNotEmpty() }
                val fromCustom =
                    appSettings.value.customCategories
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                (listOf(CategoryNames.ALL) + fromDb + fromCustom).distinct()
            }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), listOf(CategoryNames.ALL))

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        selectedCategory.value = category
    }
}
