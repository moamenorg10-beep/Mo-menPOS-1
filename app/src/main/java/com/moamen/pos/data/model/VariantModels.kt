// نماذج المتغيرات: السمات وقيمها وصفات المتغيرات. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.util.Money

@Entity(
    tableName = "product_attributes",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class ProductAttribute(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "product_attribute_values",
    foreignKeys = [
        ForeignKey(
            entity = ProductAttribute::class,
            parentColumns = ["id"],
            childColumns = ["attributeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("attributeId"),
        Index(value = ["attributeId", "value"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class ProductAttributeValue(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attributeId: Long,
    val value: String,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "product_variants",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["stockItemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["linkedStockItemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("productId"),
        Index("stockItemId"),
        Index("linkedStockItemId"),
        Index(value = ["productId", "combinationKey"], unique = true),
        Index(value = ["barcode"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class ProductVariant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val name: String,
    val combinationKey: String,
    /** null = بلا باركود (لا تخزّن نصاً فارغاً). التنظيف عبر [Barcodes.normalize]. */
    val barcode: String? = null,
    val price: Long? = null,
    val wholesalePrice: Long? = null,
    /** صنف المخزون الخاص بالمتغير؛ يُستخدم فقط في الوضع OWN_ITEM (مقاس/لون لسلعة جاهزة)، وإلا null. */
    val stockItemId: Long? = null,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    /** مصدر خصم المخزون: انظر [VariantStockMode]. */
    @ColumnInfo(defaultValue = "OWN_ITEM") val stockMode: String = VariantStockMode.OWN_ITEM,
    /** صنف مخزون يخصمه المتغير نفسه فوق وصفته (مثل الإضافة)، مثلاً جبنة موتزاريلا. */
    val linkedStockItemId: Long? = null,
    /** الكمية المخصومة من [linkedStockItemId] للوحدة الواحدة، بالميلي وحدة. */
    @ColumnInfo(defaultValue = "1000") val linkedStockItemQty: Long = 1000L,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val hlc: Long = 0L,
)

/**
 * مصدر خصم مخزون المتغير:
 * - OWN_ITEM: للمتغير صنف مخزون مستقل (مقاس/لون لسلعة جاهزة) - السلوك القديم.
 * - PRODUCT_RECIPE: يستخدم وصفة المنتج (أو مخزونه إن كان بسيطاً) ويضاف إليه الصنف المرتبط بالمتغير.
 * - OWN_RECIPE: وصفة خاصة بالمتغير تحل محل وصفة المنتج، ويضاف إليها الصنف المرتبط بالمتغير.
 */
object VariantStockMode {
    const val OWN_ITEM = "OWN_ITEM"
    const val PRODUCT_RECIPE = "PRODUCT_RECIPE"
    const val OWN_RECIPE = "OWN_RECIPE"
    val ALL = setOf(OWN_ITEM, PRODUCT_RECIPE, OWN_RECIPE)
}

/**
 * مكونات وصفة خاصة بمتغير (تُستخدم عندما يكون stockMode = OWN_RECIPE).
 */
@Entity(
    tableName = "variant_recipes",
    foreignKeys = [
        ForeignKey(
            entity = ProductVariant::class,
            parentColumns = ["id"],
            childColumns = ["variantId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["stockItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("variantId"),
        Index("stockItemId"),
        Index(value = ["variantId", "stockItemId"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class VariantRecipe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val variantId: Long,
    val stockItemId: Long,
    val quantityRequired: Long, // In milli-units (x1000)
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** ما يخصمه المتغير من المخزون للوحدة الواحدة (بالميلي وحدة). */
data class VariantStockRequirements(
    /** مكونات الأساس: وصفة المنتج / وصفة المتغير / صنف المتغير المستقل. */
    val base: Map<Long, Long>,
    /** true لو الأساس وصفة (تُستبعد عند تعطيل الخصم التلقائي للوصفات). */
    val baseFromRecipe: Boolean,
    /** الصنف المرتبط بالمتغير نفسه (يُخصم دائماً مثل الإضافات). */
    val linked: Map<Long, Long>,
)

data class ProductVariantDraft(
    val name: String,
    val barcode: String,
    val price: Long?,
    val wholesalePrice: Long?,
    val costPerUnitMilli: Long,
    val openingQty: Long,
    val minStockAlert: Long,
    val unit: String,
    val trackingMode: String,
    val attributeValues: Map<String, String>,
    val batchNumber: String = "",
    val expiryDate: String = "",
)

@Entity(
    tableName = "variant_attribute_values",
    primaryKeys = ["variantId", "valueId"],
    foreignKeys = [
        ForeignKey(
            entity = ProductVariant::class,
            parentColumns = ["id"],
            childColumns = ["variantId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProductAttributeValue::class,
            parentColumns = ["id"],
            childColumns = ["valueId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("valueId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class VariantAttributeValue(
    val variantId: Long,
    val valueId: Long,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * متغير مع المتاح منه للبيع.
 * - OWN_ITEM: رصيد صنف المتغير نفسه.
 * - غير ذلك: عدد الوحدات التي تكفيها مكونات المتغير (وصفة + صنف مرتبط)، بالميلي وحدة.
 */
data class ProductVariantView(
    val variant: ProductVariant,
    val stockQuantity: Long,
    val stockUnit: String,
    /** false لو المتغير لا يخصم أي مخزون (منتج خدمة بلا مكونات) فلا معنى للرصيد. */
    val tracksStock: Boolean = true,
) {
    val isAvailable: Boolean get() = !tracksStock || stockQuantity > 0L
}

/** سطر وصفة متغير مع بيانات الصنف للعرض والتكلفة. */
data class VariantRecipeDetail(
    val recipeId: Long,
    val variantId: Long,
    val stockItemId: Long,
    val itemName: String,
    val unit: String,
    val costPerUnitMilli: Long, // In Milli-Qirsh
    val quantityRequired: Long, // In milli-units (x1000)
    val currentStock: Long, // In milli-units (x1000)
) {
    val calculatedCost: Long get() = Money.costForQty(quantityRequired, costPerUnitMilli)
}
