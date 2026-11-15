// نماذج الوصفات (BOM) وتكلفة المنتج. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.util.Money

/**
 * Bill of Materials (BOM) junction mapping.
 */
@Entity(
    tableName = "recipes",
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
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("productId"),
        Index("stockItemId"),
        Index(value = ["productId", "stockItemId"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class Recipe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val stockItemId: Long,
    val quantityRequired: Long, // In milli-units (x1000)
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val ingredientId: Long get() = stockItemId
}

data class RecipeDetail(
    val recipeId: Long,
    val productId: Long,
    val stockItemId: Long,
    val itemName: String,
    val unit: String,
    val costPerUnitMilli: Long, // In Milli-Qirsh
    val quantityRequired: Long, // In milli-units (x1000)
    val currentStock: Long, // In milli-units (x1000)
) {
    val calculatedCost: Long get() = Money.costForQty(quantityRequired, costPerUnitMilli)
    val ingredientId: Long get() = stockItemId
    val ingredientName: String get() = itemName
}

data class ProductCostAnalysis(
    val product: Product,
    val ingredients: List<RecipeDetail>,
    val foodCost: Long, // In Qirsh
    val profit: Long, // In Qirsh
    val profitMarginPercent: Double, // Percentage rate (0..100)
    val canFulfillQuantity: Long, // In milli-units (x1000)
)
