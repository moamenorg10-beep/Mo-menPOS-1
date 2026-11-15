package com.moamen.pos.ui.screens

import com.moamen.pos.data.CategoryNames

/** هل أي فلتر في شاشة الطلبات يخالف حالته الافتراضية؟ (عندها يظهر زر «إعادة ضبط الفلاتر»). */
@Suppress("LongParameterList") // سبع قيم حالة بسيطة من الشاشة؛ تجميعها في كائن لا يضيف وضوحاً
internal fun isFiltered(
    searchQuery: String,
    statusFilter: String,
    typeFilter: String,
    datePreset: String,
    defaultDatePreset: String,
    fromDateStr: String,
    toDateStr: String,
): Boolean =
    searchQuery.isNotEmpty() ||
        statusFilter != CategoryNames.ALL ||
        typeFilter != CategoryNames.ALL ||
        datePreset != defaultDatePreset ||
        fromDateStr.isNotEmpty() ||
        toDateStr.isNotEmpty()
