package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.domain.pricing.TaxKinds
import kotlinx.coroutines.flow.Flow

/** نتيجة عملية على نسبة ضريبة؛ تُحوَّل في الواجهة إلى رسالة من strings.xml. */
enum class TaxRateOutcome {
    OK,
    INVALID,
    DUPLICATE_NAME,
    NOT_FOUND,
    IN_USE,
    DEFAULT_PROTECTED,
    NOT_ALLOWED,
}

/**
 * إدارة نسب الضريبة فوق [PosDao]. كل التحققات هنا (لا في الواجهة): اسم غير فارغ وغير مكرر، نوع وقيمة صالحان،
 * والنسبة الافتراضية تبقى نسبة مفعّلة غير محذوفة. القواعد في docs/TAX_MODEL.md.
 */
class TaxRepository(
    private val dao: PosDao,
) {
    val rates: Flow<List<TaxRate>> = dao.observeTaxRates()

    suspend fun getRates(): List<TaxRate> = dao.getTaxRatesSync()

    suspend fun countProductsUsing(id: Long): Int = dao.countProductsUsingTaxRate(id)

    /** ينشئ الصف الافتراضي أول مرة من نسبة الإعداد القديم (بالأجزاء من عشرة آلاف). لا يغيّر نسبة موجودة. */
    suspend fun ensureDefault(
        name: String,
        legacyBasisPoints: Long,
    ): Long = dao.ensureDefaultTaxRate(name, legacyBasisPoints.coerceIn(0L, TaxKinds.MAX_PERCENT_BP))

    suspend fun create(
        name: String,
        kind: String,
        value: Long,
    ): TaxRateOutcome {
        val clean = name.trim()
        return when {
            !isValidInput(clean, kind, value) -> {
                TaxRateOutcome.INVALID
            }

            isDuplicateName(clean, exceptId = 0L) -> {
                TaxRateOutcome.DUPLICATE_NAME
            }

            else -> {
                dao.insertTaxRate(TaxRate(name = clean, kind = kind, rateValue = value))
                TaxRateOutcome.OK
            }
        }
    }

    suspend fun update(
        id: Long,
        name: String,
        kind: String,
        value: Long,
        isActive: Boolean,
    ): TaxRateOutcome {
        val current = dao.getTaxRateById(id)?.takeIf { it.deletedAt == null }
        val clean = name.trim()
        return when {
            current == null -> {
                TaxRateOutcome.NOT_FOUND
            }

            !isValidInput(clean, kind, value) -> {
                TaxRateOutcome.INVALID
            }

            current.isDefault && (kind != TaxKinds.PERCENT || !isActive) -> {
                TaxRateOutcome.DEFAULT_PROTECTED
            }

            isDuplicateName(clean, exceptId = id) -> {
                TaxRateOutcome.DUPLICATE_NAME
            }

            else -> {
                val now = System.currentTimeMillis()
                dao.updateTaxRate(current.copy(name = clean, kind = kind, rateValue = value, isActive = isActive, updatedAt = now))
                TaxRateOutcome.OK
            }
        }
    }

    suspend fun setDefault(id: Long): TaxRateOutcome = if (dao.setDefaultTaxRate(id)) TaxRateOutcome.OK else TaxRateOutcome.INVALID

    /** يغيّر قيمة النسبة الافتراضية (حقل «نسبة الضريبة» في الإعدادات) وينشئها إن لم توجد. */
    suspend fun setDefaultPercent(
        name: String,
        basisPoints: Long,
    ): TaxRateOutcome {
        if (!TaxKinds.isValidValue(TaxKinds.PERCENT, basisPoints)) return TaxRateOutcome.INVALID
        val current = dao.getTaxRateById(dao.ensureDefaultTaxRate(name, basisPoints))
        if (current != null && current.rateValue != basisPoints) {
            dao.updateTaxRate(current.copy(rateValue = basisPoints, updatedAt = System.currentTimeMillis()))
        }
        return if (current == null) TaxRateOutcome.NOT_FOUND else TaxRateOutcome.OK
    }

    suspend fun delete(id: Long): TaxRateOutcome {
        val rate = dao.getTaxRateById(id)?.takeIf { it.deletedAt == null }
        return when {
            rate == null -> TaxRateOutcome.NOT_FOUND
            rate.isDefault -> TaxRateOutcome.DEFAULT_PROTECTED
            dao.softDeleteTaxRate(id) -> TaxRateOutcome.OK
            else -> TaxRateOutcome.IN_USE
        }
    }

    private fun isValidInput(
        cleanName: String,
        kind: String,
        value: Long,
    ): Boolean = cleanName.isNotEmpty() && TaxKinds.isValid(kind) && TaxKinds.isValidValue(kind, value)

    private suspend fun isDuplicateName(
        name: String,
        exceptId: Long,
    ): Boolean = dao.getTaxRatesSync().any { it.id != exceptId && it.name.trim().equals(name, ignoreCase = true) }
}
