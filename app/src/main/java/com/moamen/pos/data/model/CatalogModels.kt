// نماذج الكتالوج: المنتجات والفئات والإضافات. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.data.CategoryNames

/**
 * Commercial products sold in POS.
 * Linked to a StockItem for inventory tracking or managed via Recipe.
 */
@Entity(
    tableName = "products",
    foreignKeys = [
        // الفئة: مفتاح رقمي حقيقي. حذف فئة لها منتجات مرفوض على مستوى القاعدة (يُفصل المنتجات أولاً).
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        // ربط المنتج بصنف المخزون: حذف صنف مرتبط بمنتج مرفوض (قرار 2-ب: RESTRICT بدل SET_NULL
        // لأن فقدان الربط بصمت يعطّل خصم المخزون للمنتج).
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["stockItemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("categoryId"),
        Index("stockItemId"),
        Index("scalePlu"),
        // المرحلة 3-ب: باركود فريد. NULL (لا "") لمنتج بلا باركود، لأن SQLite يعدّ كل NULL قيمة مختلفة.
        // التفرد عبر المنتجات والمتغيرات والوحدات يُفحص بالكود قبل الحفظ (CatalogDao.isBarcodeTaken).
        Index(value = ["barcode"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** معرّف الفئة في categories.id. null = منتج بلا فئة (يظهر في "الكل" فقط). */
    val categoryId: Long? = null,
    val price: Long, // Selling price in Qirsh
    val wholesalePrice: Long = 0L, // In Qirsh
    /** null = بلا باركود (لا تخزّن نصاً فارغاً: القيد الفريد يرفضه). التنظيف عبر [Barcodes.normalize]. */
    val barcode: String? = null,
    val imageUri: String = "",
    val description: String = "",
    val unit: String = "قطعة", // Selling unit
    @ColumnInfo(defaultValue = "SIMPLE") val trackingMode: String = "SIMPLE", // SIMPLE, BATCH, RECIPE, SERVICE
    val stockItemId: Long? = null, // For linked items
    /** false = موقوف: يُخفى من شبكة البيع والقوائم ويبقى في سجل الطلبات (المرحلة 5-ج). */
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    /** حذف منطقي (tombstone) للمزامنة. null = غير محذوف. */
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val hlc: Long = 0L,
    /** وقت التحضير بالثواني (اختياري). null = المنتج ما بيدخلش في حساب وقت الطلب في شاشة التحضير. */
    val prepTimeSeconds: Int? = null,
    /** نسبة الضريبة من tax_rates.id. null = النسبة الافتراضية. لا تُحترم إلا مع تفعيل النسب المتعددة (docs/TAX_MODEL.md). */
    val taxRateId: Long? = null,
    /** السعر المُدخل شامل الضريبة (تُستخرج منه لا تُضاف عليه). لا يُحترم إلا مع تفعيل النسب المتعددة. */
    @ColumnInfo(defaultValue = "0") val priceIncludesTax: Boolean = false,
    /** رمز المنتج في باركود الميزان بلا أصفار بادئة (المرحلة 5د). null = لا يُباع بالميزان. لا يُحترم إلا مع تفعيل باركود الميزان. */
    val scalePlu: String? = null,
    /** يُسمح بتعديل سعر المنتج وقت البيع (المرحلة 3)، ويلزم مع ذلك صلاحية `price.override`. */
    @ColumnInfo(defaultValue = "0") val priceChangeAllowed: Boolean = false,
)

/**
 * Product Add-ons / Modifiers / Extras.
 */
@Entity(tableName = "product_addons", indices = [Index(value = ["uuid"], unique = true)])
data class ProductAddon(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val categoryName: String = "",
    val price: Long = 0L, // In Qirsh
    val costPrice: Long = 0L, // In Qirsh
    val isAvailable: Boolean = true,
    val linkedStockItemId: Long? = null,
    val linkedStockItemQty: Long = 1000L, // In milli-units (1.0 = 1000L)
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val linkedIngredientId: Long? get() = linkedStockItemId
    val linkedIngredientQty: Long get() = linkedStockItemQty
}

/**
 * Product Categories with default behavior.
 */
@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** هوية السجل بين الأجهزة (للمزامنة فقط). تُولَّد عند الإنشاء ولا تتغير. */
    val uuid: String =
        java.util.UUID
            .randomUUID()
            .toString(),
    /** الاسم بعد التنظيف ([CategoryNames.clean])، والفرادة غير حساسة لحالة الأحرف. */
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    @ColumnInfo(defaultValue = "SIMPLE") val defaultTrackingMode: String = "SIMPLE",
    @ColumnInfo(defaultValue = "0") val allowDecimalQty: Boolean = false,
    @ColumnInfo(defaultValue = "0") val hasAddons: Boolean = false,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    /**
     * التصنيف الأب (null = جذر) للتصنيفات المتداخلة. بلا مفتاح أجنبي مقصود: يُتحقق من الدورات والعمق في
     * `domain.catalog.CategoryTree`، وحذف الأب ينقل أبناءه إلى جدّهم، والمزامنة تحوّله إلى `parentUuid`.
     */
    val parentId: Long? = null,
    /**
     * حذف منطقي للمزامنة. تُستعمل حالياً عند دمج فئتين بنفس الاسم (القديمة تبقى والمكررة تُوسَم هنا
     * ويُعاد تسمية صفها بلاحقة كي لا تصطدم بفهرس الاسم الفريد). كل قوائم الفئات تتجاهل المحذوف.
     */
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val hlc: Long = 0L,
)

/** باركود إضافي يخص منتجاً (باركود متغير أو وحدة تحويل مرتبطة بصنف المنتج). نتيجة استعلام فقط، ليست جدولاً. */
data class ProductBarcodeRow(
    val productId: Long,
    val barcode: String,
)

/**
 * Composite data structures for inventory.
 */
data class ProductView(
    @Embedded val product: Product,
    val stockQuantity: Long, // In milli-units (x1000)
    val costPrice: Long, // In Qirsh
    val minStockAlert: Long, // In milli-units (x1000)
)
