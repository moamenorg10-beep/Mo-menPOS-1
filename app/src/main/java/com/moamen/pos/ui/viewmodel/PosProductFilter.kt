package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.domain.catalog.CategoryNode
import com.moamen.pos.domain.catalog.CategoryTree

/**
 * تصفية منتجات شاشة البيع بالبحث والفئة. عند تفعيل التصنيفات المتداخلة ([nested]) يشمل فلتر الفئة الأب منتجات
 * كل فروعه. [allSelected] (خيار «الكل») يعرض كل المنتجات؛ واسم فئة غير موجود لا يعرض شيئاً.
 */
internal fun filterPosProducts(
    products: List<Product>,
    criteria: PosProductFilterCriteria,
): List<Product> {
    val category = criteria.category
    val allSelected = criteria.allSelected
    val categoryRows = criteria.categoryRows
    val nested = criteria.nested
    val query = criteria.query
    val selectedCategoryId =
        categoryRows
            .firstOrNull { CategoryNames.key(it.name) == CategoryNames.key(category) }
            ?.id
    val selectedIds =
        when {
            selectedCategoryId == null -> {
                emptySet()
            }

            nested -> {
                CategoryTree.withDescendants(
                    categoryRows.map { CategoryNode(it.id, it.parentId, it.name) },
                    selectedCategoryId,
                )
            }

            else -> {
                setOf(selectedCategoryId)
            }
        }
    return products.filter { product ->
        val matchesCategory = allSelected || (product.categoryId != null && product.categoryId in selectedIds)
        val matchesQuery =
            query.isBlank() ||
                product.name.contains(query, ignoreCase = true) ||
                product.barcode.orEmpty().contains(query, ignoreCase = true)
        matchesCategory && matchesQuery
    }
}
