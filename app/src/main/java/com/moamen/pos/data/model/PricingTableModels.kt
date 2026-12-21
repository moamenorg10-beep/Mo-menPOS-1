// جداول التسعير (المرحلة 3 من خطة سد فجوات Aronium): العروض وقوائم الأسعار وخصومات العميل.
// مخطط فقط: المنطق في domain/pricing/engine. القواعد في docs/SCHEMA_CONTRACT.md.
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** `promotion_items.effectKind`: نسبة خصم (أجزاء من عشرة آلاف) أو سعر ثابت جديد للوحدة بالقرش. */
object PromotionEffectKinds {
    const val PERCENT = "PERCENT"
    const val FIXED_PRICE = "FIXED_PRICE"

    val ALL: Set<String> = setOf(PERCENT, FIXED_PRICE)
}

/** `promotion_items.quantityMode`: بلا شرط كمية، أو على كل الوحدات عند حد أدنى، أو «اشترِ كذا وخذ كذا». */
object PromotionQuantityModes {
    const val NONE = "NONE"
    const val ALL_UNITS = "ALL_UNITS"
    const val NEXT_UNITS = "NEXT_UNITS"

    val ALL: Set<String> = setOf(NONE, ALL_UNITS, NEXT_UNITS)
}

/**
 * رأس العرض: الاسم والجدول الزمني (نفس حقول `PromotionSchedule` في المحرك). [daysMask] بت لكل يوم (الإثنين = البت 0)،
 * والنافذة اليومية بالدقائق من منتصف الليل ([dailyStartMinute] شاملة و[dailyEndMinute] حصرية وتقبل العبور بين يومين).
 * متزامن (آخر تعديل يفوز) ويُحذف منطقياً فقط.
 */
@Entity(
    tableName = "promotions",
    indices = [Index(value = ["uuid"], unique = true)],
)
data class PromotionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val startAt: Long? = null,
    val endAt: Long? = null,
    @ColumnInfo(defaultValue = "127") val daysMask: Int = 127,
    val dailyStartMinute: Int? = null,
    val dailyEndMinute: Int? = null,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)

/**
 * بند العرض: هدف واحد (منتج **أو** تصنيف، أحدهما فقط غير فارغ) وأثره وشرط كميته. عمودان لا عمود مختلط بنوع،
 * لأن المزامنة تحوّل كل مفتاح أجنبي إلى uuid لجدوله، ولا يمكنها ذلك لمعرّف قد يشير إلى جدولين.
 * [effectValue]: أجزاء من عشرة آلاف للنسبة، أو قرش للسعر الثابت. الكميات بالميلي-وحدة.
 * [minQtyMilli] لوضع `ALL_UNITS`، و[buyQtyMilli] و[getQtyMilli] لوضع `NEXT_UNITS`.
 * لا فهرس فريد على (العرض، الهدف): جهازان قد يضيفان الهدف نفسه فيفشل الدمج؛ التكرار يُحسم بالكود.
 */
@Entity(
    tableName = "promotion_items",
    foreignKeys = [
        ForeignKey(entity = PromotionEntity::class, parentColumns = ["id"], childColumns = ["promotionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Category::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index("promotionId"), Index("productId"), Index("categoryId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class PromotionItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val promotionId: Long,
    val productId: Long? = null,
    val categoryId: Long? = null,
    @ColumnInfo(defaultValue = PromotionEffectKinds.PERCENT) val effectKind: String = PromotionEffectKinds.PERCENT,
    @ColumnInfo(defaultValue = "0") val effectValue: Long = 0L,
    @ColumnInfo(defaultValue = PromotionQuantityModes.NONE) val quantityMode: String = PromotionQuantityModes.NONE,
    @ColumnInfo(defaultValue = "0") val minQtyMilli: Long = 0L,
    @ColumnInfo(defaultValue = "0") val buyQtyMilli: Long = 0L,
    @ColumnInfo(defaultValue = "0") val getQtyMilli: Long = 0L,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)

/**
 * خصم عميل تلقائي. المستفيد: عميل **أو** مجموعة عملاء (المرحلة 7 تستفيد من الجدول نفسه)، والهدف: منتج أو تصنيف،
 * وكلاهما فارغ = كل الأصناف. [percentBasisPoints] أجزاء من عشرة آلاف. أولوية خصم العميل على خصم مجموعته يقررها المحرك.
 */
@Entity(
    tableName = "customer_discounts",
    foreignKeys = [
        ForeignKey(entity = Customer::class, parentColumns = ["id"], childColumns = ["customerId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CustomerGroup::class, parentColumns = ["id"], childColumns = ["groupId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Category::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index("customerId"), Index("groupId"), Index("productId"), Index("categoryId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class CustomerDiscountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long? = null,
    val groupId: Long? = null,
    val productId: Long? = null,
    val categoryId: Long? = null,
    @ColumnInfo(defaultValue = "0") val percentBasisPoints: Long = 0L,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)

/** قائمة أسعار (تشمل أسعار الجملة). [allowPromotions]: هل تُطبَّق العروض على بنودها. */
@Entity(
    tableName = "price_lists",
    indices = [Index(value = ["uuid"], unique = true)],
)
data class PriceListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "1") val allowPromotions: Boolean = true,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)

/** سعر وحدة منتج داخل قائمة. لا فهرس فريد على (القائمة، المنتج) لنفس سبب [PromotionItemEntity]. */
@Entity(
    tableName = "price_list_items",
    foreignKeys = [
        ForeignKey(entity = PriceListEntity::class, parentColumns = ["id"], childColumns = ["priceListId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Product::class, parentColumns = ["id"], childColumns = ["productId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("priceListId"), Index("productId"), Index(value = ["uuid"], unique = true)],
)
data class PriceListItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val priceListId: Long,
    val productId: Long,
    @ColumnInfo(defaultValue = "0") val unitPrice: Long = 0L,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)
