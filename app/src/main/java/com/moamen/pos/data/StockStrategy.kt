package com.moamen.pos.data

import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Recipe
import java.math.BigDecimal
import java.math.RoundingMode

interface StockStrategy {
    fun requirements(
        product: Product,
        qtyMilliUnits: Long,
        recipes: List<Recipe>,
    ): Map<Long, Long>
}

object SimpleStockStrategy : StockStrategy {
    override fun requirements(
        product: Product,
        qtyMilliUnits: Long,
        recipes: List<Recipe>,
    ): Map<Long, Long> = product.stockItemId?.let { mapOf(it to qtyMilliUnits) } ?: emptyMap()
}

object RecipeStockStrategy : StockStrategy {
    override fun requirements(
        product: Product,
        qtyMilliUnits: Long,
        recipes: List<Recipe>,
    ): Map<Long, Long> {
        val bdQty = BigDecimal.valueOf(qtyMilliUnits)
        val bd1000 = BigDecimal.valueOf(1000)
        return recipes
            .groupBy { it.stockItemId }
            .mapValues { (_, rows) ->
                val perUnitRequired = rows.sumOf { it.quantityRequired }
                BigDecimal
                    .valueOf(perUnitRequired)
                    .multiply(bdQty)
                    .divide(bd1000, 0, RoundingMode.HALF_UP)
                    .longValueExact()
            }
    }
}

object ServiceStockStrategy : StockStrategy {
    override fun requirements(
        product: Product,
        qtyMilliUnits: Long,
        recipes: List<Recipe>,
    ): Map<Long, Long> = emptyMap()
}

object StockStrategyProvider {
    fun getStrategy(trackingMode: String): StockStrategy =
        when (trackingMode) {
            "SIMPLE", "BATCH" -> SimpleStockStrategy
            "RECIPE" -> RecipeStockStrategy
            "SERVICE" -> ServiceStockStrategy
            else -> SimpleStockStrategy
        }
}
