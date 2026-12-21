package com.moamen.pos.domain.imports

/** ربط أعمدة الملف بالحقول تلقائياً من أسماء العناوين. المرادفات تأتي من الواجهة (strings.xml). */
object ColumnMapper {
    fun guess(
        header: List<String>,
        synonyms: Map<ImportField, List<String>>,
        target: ImportTarget,
    ): Map<ImportField, Int> {
        val keys = header.map { key(it) }
        val result = LinkedHashMap<ImportField, Int>()
        val fields = ImportField.entries.filter { target in it.targets }
        // المطابقة التامة أولاً ثم «العنوان يبدأ بالمرادف» (مثل «السعر (ج.م)»)
        for (exact in listOf(true, false)) {
            for (field in fields) {
                if (field in result) continue
                val wanted = synonyms[field].orEmpty().map { key(it) }.filter { it.isNotEmpty() }
                val index =
                    keys.indices.firstOrNull { i ->
                        i !in result.values && wanted.any { if (exact) keys[i] == it else keys[i].startsWith(it) }
                    }
                if (index != null) result[field] = index
            }
        }
        return result
    }

    private fun key(raw: String): String =
        raw
            .trim()
            .lowercase(java.util.Locale.ROOT)
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('ة', 'ه')
            .replace(Regex("\\s+"), " ")
}
