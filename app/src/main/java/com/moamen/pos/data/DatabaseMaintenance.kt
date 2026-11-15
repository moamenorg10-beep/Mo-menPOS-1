package com.moamen.pos.data

/**
 * عمليات صيانة قاعدة البيانات التي تحتاجها الاستعادة وإعادة الضبط، مغلّفة هنا كي لا تلمس طبقة الواجهة [AppDatabase] (خطة 3.3).
 */
class DatabaseMaintenance(
    private val database: AppDatabase,
) {
    /** يمسح كل جداول قاعدة البيانات. */
    fun clearAllTables() = database.clearAllTables()

    /** مشاكل `integrity_check` و`foreign_key_check`؛ القائمة الفارغة = القاعدة سليمة (انظر [DatabaseIntegrity]). */
    fun integrityProblems(): List<String> = DatabaseIntegrity.problems(database.openHelper.readableDatabase)
}
