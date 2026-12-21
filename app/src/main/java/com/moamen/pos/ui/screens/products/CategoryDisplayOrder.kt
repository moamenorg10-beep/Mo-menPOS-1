package com.moamen.pos.ui.screens.products

import com.moamen.pos.data.model.Category
import com.moamen.pos.domain.catalog.CategoryNode
import com.moamen.pos.domain.catalog.CategoryTree

/** فئة معروضة مع عمقها في الشجرة (0 = جذر أو العرض المسطّح). */
internal data class CategoryDisplay(
    val category: Category,
    val depth: Int,
)

private fun List<Category>.toNodes(): List<CategoryNode> = map { CategoryNode(it.id, it.parentId, it.name) }

/**
 * ترتيب عرض الفئات: مسطّح كما هو عند إيقاف التصنيفات المتداخلة، وإلا شجري (كل أب يليه أبناؤه) بعمق كل فئة.
 * [visible] هي الفئات التي تجتاز البحث والفلتر؛ العمق يُحسب من شجرة [all] كاملة كي لا يتغير عند البحث.
 */
internal fun categoriesForDisplay(
    all: List<Category>,
    visible: List<Category>,
    nested: Boolean,
): List<CategoryDisplay> {
    if (!nested) return visible.map { CategoryDisplay(it, 0) }
    val visibleIds = visible.mapTo(HashSet()) { it.id }
    val byId = all.associateBy { it.id }
    return CategoryTree
        .ordered(all.toNodes())
        .filter { it.node.id in visibleIds }
        .mapNotNull { row -> byId[row.node.id]?.let { CategoryDisplay(it, row.depth) } }
}

/**
 * معرّفات الفئات التي يشملها فلتر الفئة المختار في قائمة المنتجات: الفئة نفسها، ومعها أحفادها عند تفعيل
 * التصنيفات المتداخلة (منتجات الأب تشمل منتجات فروعه). null: لا فئة بهذا الاسم.
 */
internal fun categoryIdsForFilter(
    all: List<Category>,
    selectedName: String,
    nested: Boolean,
): Set<Long>? {
    val selected = all.firstOrNull { it.name == selectedName } ?: return null
    return if (nested) CategoryTree.withDescendants(all.toNodes(), selected.id) else setOf(selected.id)
}

/** قائمة الآباء الممكنة لفئة (تستثني نفسها وأحفادها وما يتجاوز العمق الأقصى) بالترتيب الشجري. */
internal fun parentCandidates(
    all: List<Category>,
    editing: Category?,
): List<CategoryDisplay> {
    val byId = all.associateBy { it.id }
    val rows = CategoryTree.candidateParents(all.toNodes(), editing?.id)
    return rows.mapNotNull { row -> byId[row.node.id]?.let { CategoryDisplay(it, row.depth) } }
}
