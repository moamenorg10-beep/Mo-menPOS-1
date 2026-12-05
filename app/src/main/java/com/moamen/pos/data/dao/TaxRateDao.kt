package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.domain.pricing.TaxKinds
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

    /** ينشئ النسبة الافتراضية أول مرة فقط (من الإعداد القديم) ويعيد معرّفها. لا يغيّر أي نسبة موجودة. */
    @Transaction
    suspend fun ensureDefaultTaxRate(
        name: String,
        basisPoints: Long,
    ): Long {
        TaxRate.pickDefault(getTaxRatesSync())?.let { return it.id }
        // updatedAt = 0: الصف التلقائي لا يغلب أي افتراضي صريح أو متزامن من جهاز آخر (آخر تعديل يفوز)
        return insertTaxRate(TaxRate(name = name, kind = TaxKinds.PERCENT, rateValue = basisPoints, isDefault = true, updatedAt = 0L))
    }

    /** يجعل النسبة المحددة هي الافتراضية الوحيدة. يرفض الموقوفة والمحذوفة وذات المبلغ الثابت. */
    @Transaction
    suspend fun setDefaultTaxRate(id: Long): Boolean {
        val rate = getTaxRateById(id) ?: return false
        if (rate.deletedAt != null || !rate.isActive || rate.kind != TaxKinds.PERCENT) return false
        clearOtherDefaultTaxRates(id)
        if (!rate.isDefault) updateTaxRate(rate.copy(isDefault = true, updatedAt = System.currentTimeMillis()))
        return true
    }

    /**
     * يحذف النسبة منطقياً. مرفوض للنسبة الافتراضية ولما يستعمله منتج (يُوقَف بدل الحذف). يعيد true عند النجاح.
     */
    @Transaction
    suspend fun softDeleteTaxRate(id: Long): Boolean {
        val rate = getTaxRateById(id) ?: return false
        if (rate.deletedAt != null || rate.isDefault || countProductsUsingTaxRate(id) > 0) return false
        val now = System.currentTimeMillis()
        updateTaxRate(rate.copy(deletedAt = now, isActive = false, updatedAt = now))
        return true
    }
}
