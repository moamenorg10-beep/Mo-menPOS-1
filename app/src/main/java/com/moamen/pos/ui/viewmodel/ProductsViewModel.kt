package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

class ProductsViewModel(
    posRepository: PosRepository,
) : ViewModel() {
    val products: StateFlow<List<Product>> =
        posRepository.allProducts.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val productViews: StateFlow<List<ProductView>> =
        posRepository.allProductViews.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val categories: StateFlow<List<Category>> =
        posRepository.allCategories.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val productAddons: StateFlow<List<ProductAddon>> =
        posRepository.allProductAddons.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val stockItems: StateFlow<List<StockItem>> =
        posRepository.allStockItems.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )
}
