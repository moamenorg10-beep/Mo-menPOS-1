package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.Barcodes

/**
 * فحص تفرد الباركود **عبر** الجداول الخمسة (منتج، متغير، وحدة، مادة مخزن، باركود إضافي للمنتج). جزء من PosDao.
 * هذا هو المكان الوحيد لقاعدة التفرد: كل كاتب (حفظ منتج، استيراد، مادة، باركود إضافي) يمرّ به.
 *
 * كل جدول فيه فهرس فريد على باركوده، لكن SQLite لا يستطيع فرض التفرد بين جدولين،
 * فيُفحص هنا بالكود قبل الحفظ (المرحلة 3-ب). الفحص يشمل المعطَّل أيضاً لأن الفهرس الفريد يشمله.
 *
 * استثناء وحيد: المنتج البسيط (SIMPLE/BATCH) ومادة المخزن المرتبطة به (`products.stockItemId`) هما **نفس الصنف**
 * فيجوز أن يحملا الباركود نفسه. أي تعارض آخر (منتج مع منتج، أو مع متغير/وحدة، أو مع مادة غير مرتبطة) يبقى مرفوضاً.
 */
interface BarcodeDao {
    /**
     * [exceptLinkedStockItemId] > 0: المنتجات المرتبطة بهذه المادة لا تُعدّ تعارضاً (هي نفس الصنف).
     * 0 = لا استثناء (لا منتج مرتبط بالمادة رقم 0).
     */
    @Query(
        "SELECT COUNT(*) FROM products WHERE barcode = :barcode AND id != :exceptId " +
            "AND (stockItemId IS NULL OR stockItemId != :exceptLinkedStockItemId)",
    )
    suspend fun countProductsWithBarcodeExcept(
        barcode: String,
        exceptId: Long,
        exceptLinkedStockItemId: Long,
    ): Int

    @Query("SELECT COUNT(*) FROM product_variants WHERE barcode = :barcode AND id != :exceptId")
    suspend fun countVariantsWithBarcodeExcept(
        barcode: String,
        exceptId: Long,
    ): Int

    @Query("SELECT COUNT(*) FROM unit_conversions WHERE barcode = :barcode AND id != :exceptId")
    suspend fun countUnitConversionsWithBarcodeExcept(
        barcode: String,
        exceptId: Long,
    ): Int

    @Query("SELECT COUNT(*) FROM stock_items WHERE barcode = :barcode AND id != :exceptId")
    suspend fun countStockItemsWithBarcodeExcept(
        barcode: String,
        exceptId: Long,
    ): Int

    @Query("SELECT COUNT(*) FROM product_barcodes WHERE barcode = :barcode AND id != :exceptId")
    suspend fun countProductBarcodesWithBarcodeExcept(
        barcode: String,
        exceptId: Long,
    ): Int

    /**
     * true إن كان الباركود مستعملاً في أي من الجداول الخمسة. استثنِ السجل الجاري تعديله
     * بمعرّفه (0 = لا استثناء). الباركود الفارغ أو null لا يُعدّ مستعملاً أبداً.
     *
     * - حفظ **منتج** مرتبط بمادة: مرّر `exceptStockItemId = product.stockItemId` ليجوز أن تحمل مادته باركوده.
     * - حفظ **مادة مخزن**: مرّر `exceptStockItemId = id` و`exceptProductsOfStockItemId = id`
     *   ليجوز أن تحمل منتجاتها المرتبطة باركودها.
     */
    @Suppress("LongParameterList") // معرّف استثناء لكل جدول من الخمسة + الاستثناء المشترك للمنتج ومادته
    @Transaction
    suspend fun isBarcodeTaken(
        rawBarcode: String?,
        exceptProductId: Long = 0L,
        exceptVariantId: Long = 0L,
        exceptUnitConversionId: Long = 0L,
        exceptStockItemId: Long = 0L,
        exceptProductsOfStockItemId: Long = 0L,
        exceptProductBarcodeId: Long = 0L,
    ): Boolean {
        val barcode = Barcodes.normalize(rawBarcode) ?: return false
        return countProductsWithBarcodeExcept(barcode, exceptProductId, exceptProductsOfStockItemId) > 0 ||
            countVariantsWithBarcodeExcept(barcode, exceptVariantId) > 0 ||
            countUnitConversionsWithBarcodeExcept(barcode, exceptUnitConversionId) > 0 ||
            countStockItemsWithBarcodeExcept(barcode, exceptStockItemId) > 0 ||
            countProductBarcodesWithBarcodeExcept(barcode, exceptProductBarcodeId) > 0
    }

    /**
     * باركود داخلي جديد غير مستعمل (للمنتج الذي لم يُدخل له المستخدم باركوداً).
     * يحلّ محل `BR` + (الوقت % 1000000) الذي كان يتكرر كل ~17 دقيقة ويتصادم داخل حلقة الاستيراد.
     */
    @Transaction
    suspend fun generateUniqueBarcode(prefix: String = "BR"): String {
        var candidate: String
        do {
            candidate = prefix + (1_000_000L..999_999_999L).random()
        } while (isBarcodeTaken(candidate))
        return candidate
    }
}
