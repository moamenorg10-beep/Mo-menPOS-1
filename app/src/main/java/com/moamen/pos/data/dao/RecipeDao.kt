package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.moamen.pos.data.StockStrategyProvider
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.RecipeDetail
import kotlinx.coroutines.flow.Flow

/** وصفات المنتجات (BOM). جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface RecipeDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecipeNew(recipe: Recipe): Long

    @Query(
        """
        SELECT p.*,
            CASE WHEN p.trackingMode = 'RECIPE' THEN COALESCE((
                SELECT MIN(CAST(MAX(rs.stockQuantity, 0.0) / r.quantityRequired AS INTEGER))
                FROM recipes r INNER JOIN stock_items rs ON rs.id = r.stockItemId
                WHERE r.productId = p.id AND r.quantityRequired > 0), 0.0)
                 ELSE COALESCE(s.stockQuantity, 0.0) END AS stockQuantity,
            CASE WHEN p.trackingMode = 'RECIPE' THEN COALESCE((
                SELECT SUM(r.quantityRequired * rs.costPerUnitMilli)
                FROM recipes r INNER JOIN stock_items rs ON rs.id = r.stockItemId
                WHERE r.productId = p.id), 0.0)
                 ELSE COALESCE(s.costPerUnitMilli, 0.0) END AS costPrice,
            CASE WHEN p.trackingMode = 'RECIPE' THEN 0.0
                 ELSE COALESCE(s.minStockAlert, 0.0) END AS minStockAlert
        FROM products p 
        LEFT JOIN stock_items s ON s.id = p.stockItemId 
        ORDER BY p.name ASC
    """,
    )
    fun getAllProductViews(): Flow<List<ProductView>>

    @Query(
        """
        SELECT p.*,
            CASE WHEN p.trackingMode = 'RECIPE' THEN COALESCE((
                SELECT MIN(CAST(MAX(rs.stockQuantity, 0.0) / r.quantityRequired AS INTEGER))
                FROM recipes r INNER JOIN stock_items rs ON rs.id = r.stockItemId
                WHERE r.productId = p.id AND r.quantityRequired > 0), 0.0)
                 ELSE COALESCE(s.stockQuantity, 0.0) END AS stockQuantity,
            CASE WHEN p.trackingMode = 'RECIPE' THEN COALESCE((
                SELECT SUM(r.quantityRequired * rs.costPerUnitMilli)
                FROM recipes r INNER JOIN stock_items rs ON rs.id = r.stockItemId
                WHERE r.productId = p.id), 0.0)
                 ELSE COALESCE(s.costPerUnitMilli, 0.0) END AS costPrice,
            CASE WHEN p.trackingMode = 'RECIPE' THEN 0.0
                 ELSE COALESCE(s.minStockAlert, 0.0) END AS minStockAlert
        FROM products p 
        LEFT JOIN stock_items s ON s.id = p.stockItemId 
        ORDER BY p.name ASC
    """,
    )
    suspend fun getAllProductViewsSync(): List<ProductView>

    @Query(
        """
        SELECT p.*,
            CASE WHEN p.trackingMode = 'RECIPE' THEN COALESCE((
                SELECT MIN(CAST(MAX(rs.stockQuantity, 0.0) / r.quantityRequired AS INTEGER))
                FROM recipes r INNER JOIN stock_items rs ON rs.id = r.stockItemId
                WHERE r.productId = p.id AND r.quantityRequired > 0), 0.0)
                 ELSE COALESCE(s.stockQuantity, 0.0) END AS stockQuantity,
            CASE WHEN p.trackingMode = 'RECIPE' THEN COALESCE((
                SELECT SUM(r.quantityRequired * rs.costPerUnitMilli)
                FROM recipes r INNER JOIN stock_items rs ON rs.id = r.stockItemId
                WHERE r.productId = p.id), 0.0)
                 ELSE COALESCE(s.costPerUnitMilli, 0.0) END AS costPrice,
            CASE WHEN p.trackingMode = 'RECIPE' THEN 0.0
                 ELSE COALESCE(s.minStockAlert, 0.0) END AS minStockAlert
        FROM products p 
        LEFT JOIN stock_items s ON s.id = p.stockItemId 
        WHERE p.id = :id LIMIT 1
    """,
    )
    suspend fun getProductViewById(id: Long): ProductView?

    @Query("SELECT * FROM recipes WHERE productId = :productId")
    suspend fun getRecipesForProductSync(productId: Long): List<Recipe>

    suspend fun perUnitRequirements(product: Product): Map<Long, Long> {
        val recipes = if (product.trackingMode == "RECIPE") getRecipesForProductSync(product.id) else emptyList()
        return StockStrategyProvider.getStrategy(product.trackingMode).requirements(product, 1000L, recipes)
    }

    @Query(
        """
        SELECT 
            r.id AS recipeId,
            r.productId AS productId,
            r.stockItemId AS stockItemId,
            s.name AS itemName,
            s.unit AS unit,
            s.costPerUnitMilli AS costPerUnitMilli,
            r.quantityRequired AS quantityRequired,
            s.stockQuantity AS currentStock
        FROM recipes r
        INNER JOIN stock_items s ON r.stockItemId = s.id
        WHERE r.productId = :productId
    """,
    )
    suspend fun getRecipeDetailsForProductSync(productId: Long): List<RecipeDetail>

    @Query("SELECT * FROM recipes")
    fun getAllRecipes(): Flow<List<Recipe>>

    @Query("SELECT * FROM recipes")
    suspend fun getAllRecipesSync(): List<Recipe>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: Recipe): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipes(recipes: List<Recipe>): List<Long>

    @Query("DELETE FROM recipes WHERE id = :recipeId")
    suspend fun deleteRecipe(recipeId: Long)

    @Query("DELETE FROM recipes")
    suspend fun deleteAllRecipes()
}
