package com.moamen.pos.ui.screens.products

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductView

/**
 * حالة شاشة المنتجات: التبويب المحدد (0: المنتجات، 1: الفئات، 2: إضافات الأصناف)،
 * والبحث والفلاتر في التبويبات، والحوارات الظاهرة.
 * تُنشأ مرة في ProductsScreen وتُمرَّر إلى الأجزاء كما هي، فتبقى القراءة والكتابة على الحقول نفسها.
 */
class ProductsScreenState {
    var selectedTab by mutableIntStateOf(0) // 0 = المنتجات, 1 = الفئات, 2 = إضافات الأصناف

    var searchQuery by mutableStateOf("")
    var selectedCategoryFilter by mutableStateOf("الكل")

    var categorySearchQuery by mutableStateOf("")
    var selectedCategoryTypeFilter by mutableStateOf("الكل")
    var categoryToEdit by mutableStateOf<Category?>(null)
    var categoryToDelete by mutableStateOf<Category?>(null)

    var addonSearchQuery by mutableStateOf("")
    var selectedAddonCategoryFilter by mutableStateOf("الكل")
    var showAddAddonDialog by mutableStateOf(false)
    var addonToEdit by mutableStateOf<ProductAddon?>(null)

    var showAddProductDialog by mutableStateOf(false)
    var productToEdit by mutableStateOf<ProductView?>(null)
    var productToDelete by mutableStateOf<ProductView?>(null)
    var productForVariants by mutableStateOf<ProductView?>(null)
    var showAddCategoryDialog by mutableStateOf(false)
    var showSearchBarcodeScanner by mutableStateOf(false)
}
