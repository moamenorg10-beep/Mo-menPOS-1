package com.moamen.pos.ui.screens.products

import java.util.Locale

/** قيم الخيار (باركود، سعر، سعر جملة، تكلفة، كمية، حد التنبيه) كما بتتكتب في حوار المنتج، كنصوص لحد الحفظ. */
internal data class VariantEditorValues(
    val barcode: String = "",
    val price: String = "",
    val wholesale: String = "",
    val cost: String = "",
    val quantity: String = "",
    val minStock: String = "",
)

/** يقرا قسم واحد "الاسم: قيمة1, قيمة2"، أو null لو مفيش ":" في القسم. */
private fun parseAttributeSection(section: String): Pair<String, List<String>>? {
    val parts = section.split(':', limit = 2)
    if (parts.size != 2) return null
    return parts[0].trim() to
        parts[1]
            .split(',')
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
}

/**
 * يقرا خصائص الخيارات من نص بالشكل "اللون: أحمر, أزرق; المقاس: S, M". أي قسم غلط، أو اسم/قيمة فاضية،
 * أو اسم خاصية متكرر (من غير حساسية للحروف) = قائمة فاضية.
 */
internal fun parseVariantAttributes(input: String): List<Pair<String, List<String>>> {
    if (input.isBlank()) return emptyList()
    val parsed = input.split(';').map(::parseAttributeSection)
    val attributes = parsed.filterNotNull()
    val invalid =
        attributes.size != parsed.size ||
            attributes.any { it.first.isBlank() || it.second.isEmpty() } ||
            attributes.map { it.first.lowercase(Locale.ROOT) }.distinct().size != attributes.size
    return if (invalid) emptyList() else attributes
}

/** كل التوليفات الممكنة من قيم الخصائص (ضرب ديكارتي). */
internal fun buildVariantCombinations(attributes: List<Pair<String, List<String>>>): List<Map<String, String>> {
    if (attributes.isEmpty()) return emptyList()
    var combinations = listOf(emptyMap<String, String>())
    for ((attribute, values) in attributes) {
        combinations =
            combinations.flatMap { current ->
                values.map { value -> current + (attribute to value) }
            }
    }
    return combinations
}
