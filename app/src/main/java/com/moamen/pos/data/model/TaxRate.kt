// نموذج نسب الضريبة (المرحلة 1 من خطة سد فجوات Aronium). القواعد في docs/TAX_MODEL.md.
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.domain.pricing.TaxKinds
import com.moamen.pos.domain.pricing.TaxRateSpec

/**
 * نسبة ضريبة مسماة. [rateValue] = أجزاء من عشرة آلاف لنوع النسبة (14% = 1400)، أو قرش لكل وحدة لنوع المبلغ الثابت.
 * المصدر الوحيد للنسب؛ صف واحد افتراضي ([isDefault]) تأخذه كل المنتجات بلا نسبة خاصة.
 * متزامن بين الأجهزة (آخر تعديل يفوز) ويُحذف منطقياً فقط.
 */
@Entity(
    tableName = "tax_rates",
    indices = [Index(value = ["uuid"], unique = true)],
)
data class TaxRate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = TaxKinds.PERCENT) val kind: String = TaxKinds.PERCENT,
    val rateValue: Long,
    @ColumnInfo(defaultValue = "0") val isDefault: Boolean = false,
    /** false = موقوفة: لا تُعرض عند اختيار نسبة منتج جديد، وتبقى مطبّقة على منتجاتها الحالية. */
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
) {
    fun toSpec(): TaxRateSpec = TaxRateSpec(id, name, kind, rateValue)

    companion object {
        /**
         * الصف الافتراضي الفعلي. لو أنشأ جهازان افتراضيين مختلفين قبل التزامن فالأحدث تعديلاً يفوز
         * (ثم الأكبر uuid، لأن id محلي ويختلف بين الأجهزة)، فيتفق كل الأجهزة على نفس الاختيار دون تدخل.
         */
        fun pickDefault(rates: List<TaxRate>): TaxRate? =
            rates
                .filter { it.isDefault && it.deletedAt == null && it.kind == TaxKinds.PERCENT }
                .maxWithOrNull(compareBy<TaxRate>({ it.updatedAt }, { it.uuid }))
    }
}
