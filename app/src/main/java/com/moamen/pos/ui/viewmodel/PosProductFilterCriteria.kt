package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Category

internal data class PosProductFilterCriteria(
    val query: String,
    val category: String,
    val allSelected: Boolean,
    val categoryRows: List<Category>,
    val nested: Boolean,
)
