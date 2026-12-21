package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.domain.catalog.AddBarcodeResult
import kotlinx.coroutines.flow.Flow

/**
 * الباركودات الإضافية للمنتج (بند اختياري في المرحلة 5). جزء من PosDao.
 *
 * التفرد **لا** يُفحص هنا بل في [BarcodeDao.isBarcodeTaken] (مكان واحد لكل الجداول)؛ [addProductBarcode] هو الطريق
 * الوحيد للإضافة ويستدعيه داخل المعاملة نفسها.
 */
interface ProductBarcodeDao : BarcodeDao {
    @Query("SELECT * FROM product_barcodes WHERE productId = :productId AND deletedAt IS NULL ORDER BY id")
    fun observeProductBarcodes(productId: Long): Flow<List<ProductBarcode>>

    @Query("SELECT * FROM product_barcodes WHERE productId = :productId AND deletedAt IS NULL ORDER BY id")
    suspend fun getProductBarcodesSync(productId: Long): List<ProductBarcode>

    @Query("SELECT * FROM product_barcodes")
    suspend fun getAllProductBarcodesSync(): List<ProductBarcode>

    @Query("SELECT COUNT(*) FROM products WHERE id = :productId")
    suspend fun countProductById(productId: Long): Int

    // ABORT: الفهرس الفريد على الباركود شبكة أمان؛ REPLACE كان سيحذف باركود منتج آخر بصمت.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductBarcode(row: ProductBarcode): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductBarcodes(rows: List<ProductBarcode>): List<Long>

    @Query("DELETE FROM product_barcodes WHERE id = :id")
    suspend fun deleteProductBarcode(id: Long)

    @Query("DELETE FROM product_barcodes")
    suspend fun deleteAllProductBarcodes()

    /** يضيف [rawBarcode] باركوداً إضافياً للمنتج بعد فحص التفرد المركزي؛ لا يُكتب شيء إن لم تكن النتيجة ADDED. */
    @Transaction
    suspend fun addProductBarcode(
        productId: Long,
        rawBarcode: String?,
    ): AddBarcodeResult {
        val barcode = Barcodes.normalize(rawBarcode)
        val result =
            if (barcode == null) {
                AddBarcodeResult.EMPTY
            } else if (countProductById(productId) == 0) {
                AddBarcodeResult.PRODUCT_MISSING
            } else if (isBarcodeTaken(barcode)) {
                AddBarcodeResult.TAKEN
            } else {
                insertProductBarcode(ProductBarcode(productId = productId, barcode = barcode))
                AddBarcodeResult.ADDED
            }
        return result
    }
}
