package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.moamen.pos.data.model.TaxRate
import kotlinx.coroutines.flow.Flow

/** نسب الضريبة (المرحلة 1). جزء من PosDao. القواعد في docs/TAX_MODEL.md. */
interface TaxRateDao {
    @Query("SELECT * FROM tax_rates WHERE deletedAt IS NULL ORDER BY isDefault DESC, name ASC, id ASC")
    fun observeTaxRates(): Flow<List<TaxRate>>

    @Query("SELECT * FROM tax_rates WHERE deletedAt IS NULL ORDER BY isDefault DESC, name ASC, id ASC")
    suspend fun getTaxRatesSync(): List<TaxRate>

    /** كل الصفوف بما فيها المحذوفة منطقياً (للنسخ الاحتياطي). */
    @Query("SELECT * FROM tax_rates ORDER BY id ASC")
    suspend fun getAllTaxRatesSync(): List<TaxRate>

    @Query("SELECT * FROM tax_rates WHERE id = :id LIMIT 1")
    suspend fun getTaxRateById(id: Long): TaxRate?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTaxRate(rate: TaxRate): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTaxRates(rates: List<TaxRate>): List<Long>

    @Update
    suspend fun updateTaxRate(rate: TaxRate)

    @Query("DELETE FROM tax_rates")
    suspend fun deleteAllTaxRates()

    @Query("UPDATE tax_rates SET isDefault = 0 WHERE isDefault = 1 AND id != :keepId AND deletedAt IS NULL")
    suspend fun clearOtherDefaultTaxRates(keepId: Long)

    @Query("SELECT COUNT(*) FROM products WHERE taxRateId = :id AND deletedAt IS NULL")
    suspend fun countProductsUsingTaxRate(id: Long): Int
}
