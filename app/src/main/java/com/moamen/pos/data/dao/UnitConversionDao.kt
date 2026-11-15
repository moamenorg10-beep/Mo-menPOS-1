package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.moamen.pos.data.model.UnitConversion
import kotlinx.coroutines.flow.Flow

/** تحويلات الوحدات. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface UnitConversionDao {
    // --- Unit Conversions (WP-E) ---
    @Query("SELECT * FROM unit_conversions WHERE stockItemId = :stockItemId AND isActive = 1 ORDER BY conversionFactor ASC")
    fun getUnitConversionsForStockItem(stockItemId: Long): Flow<List<UnitConversion>>

    @Query("SELECT * FROM unit_conversions WHERE stockItemId = :stockItemId AND isActive = 1 ORDER BY conversionFactor ASC")
    suspend fun getUnitConversionsForStockItemSync(stockItemId: Long): List<UnitConversion>

    @Query("SELECT * FROM unit_conversions WHERE isActive = 1")
    suspend fun getAllUnitConversionsSync(): List<UnitConversion>

    @Query("SELECT * FROM unit_conversions WHERE barcode = :barcode AND isActive = 1 LIMIT 1")
    suspend fun getUnitConversionByBarcode(barcode: String): UnitConversion?

    @Query("SELECT * FROM unit_conversions WHERE id = :id LIMIT 1")
    suspend fun getUnitConversionById(id: Long): UnitConversion?

    // ABORT: انظر UserDao؛ باركود الوحدة فريد الآن، وREPLACE كان سيحذف وحدة أخرى بصمت.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUnitConversion(unitConversion: UnitConversion): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUnitConversions(unitConversions: List<UnitConversion>): List<Long>

    @Update
    suspend fun updateUnitConversion(unitConversion: UnitConversion)

    @Query("DELETE FROM unit_conversions WHERE id = :id")
    suspend fun deleteUnitConversion(id: Long)

    @Query("DELETE FROM unit_conversions")
    suspend fun deleteAllUnitConversions()
}
