package com.moamen.pos.data.dao

import androidx.room.Transaction
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.domain.pricing.TaxKinds

/** عمليات نسب الضريبة التي تحتاج معاملة واحدة فوق استعلامات [TaxRateDao]. جزء من PosDao. */
interface TaxRateTransactions : TaxRateDao {
    /** ينشئ النسبة الافتراضية أول مرة فقط (من الإعداد القديم) ويعيد معرّفها. لا يغيّر أي نسبة موجودة. */
    @Transaction
    suspend fun ensureDefaultTaxRate(
        name: String,
        basisPoints: Long,
    ): Long {
        val existing = TaxRate.pickDefault(getTaxRatesSync())
        // updatedAt = 0: الصف التلقائي لا يغلب أي افتراضي صريح أو متزامن من جهاز آخر (آخر تعديل يفوز)
        val created = TaxRate(name = name, kind = TaxKinds.PERCENT, rateValue = basisPoints, isDefault = true, updatedAt = 0L)
        return existing?.id ?: insertTaxRate(created)
    }

    /** يجعل النسبة المحددة هي الافتراضية الوحيدة. يرفض الموقوفة والمحذوفة وذات المبلغ الثابت. */
    @Transaction
    suspend fun setDefaultTaxRate(id: Long): Boolean {
        val rate = getTaxRateById(id)
        val eligible = rate != null && rate.deletedAt == null && rate.isActive && rate.kind == TaxKinds.PERCENT
        if (rate != null && eligible) {
            clearOtherDefaultTaxRates(id)
            if (!rate.isDefault) updateTaxRate(rate.copy(isDefault = true, updatedAt = System.currentTimeMillis()))
        }
        return eligible
    }

    /**
     * يحذف النسبة منطقياً. مرفوض للنسبة الافتراضية ولما يستعمله منتج (يُوقَف بدل الحذف). يعيد true عند النجاح.
     */
    @Transaction
    suspend fun softDeleteTaxRate(id: Long): Boolean {
        val rate = getTaxRateById(id)
        val deletable = rate != null && rate.deletedAt == null && !rate.isDefault && countProductsUsingTaxRate(id) == 0
        if (rate != null && deletable) {
            val now = System.currentTimeMillis()
            updateTaxRate(rate.copy(deletedAt = now, isActive = false, updatedAt = now))
        }
        return deletable
    }
}
