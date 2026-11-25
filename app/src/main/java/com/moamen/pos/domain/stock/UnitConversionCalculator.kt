package com.moamen.pos.domain.stock

/**
 * Pure calculation logic for multi-unit conversions (WP-E).
 * Ensures financial and quantity accuracy without rounding drift.
 * - Quantities in milli-units (x1000).
 * - Costs in milli-qirsh.
 * - Money in qirsh.
 */
object UnitConversionCalculator {
    data class PurchaseConversionResult(
        val totalStockMilliUnits: Long,
        val baseUnitCostMilliQirsh: Long,
        val totalCostQirsh: Long,
    )

    /**
     * يحسب كمية المخزون الإجمالية وتكلفة الوحدة الأساسية بالميلي-قرش عند شراء وحدات كبرى (مثل كراتين/شكائر).
     *
     * @param packageQty عدد العبوات/الكراتين المشتراة بالميلي-وحدة (مثلاً: 2 كرتونة = 2000L).
     * @param conversionFactor معامل التحويل للوحدة الكبرى بالميلي-وحدة (مثلاً: 24 قطعة = 24_000L).
     * @param packageCostQirsh تكلفة العبوة الواحدة بالقرش (مثلاً: 240.00 ج = 24000 قرش).
     */
    fun calculatePurchase(
        packageQty: Long,
        conversionFactor: Long,
        packageCostQirsh: Long,
    ): PurchaseConversionResult {
        require(conversionFactor > 0L) { "معامل التحويل يجب أن يكون أكبر من الصفر" }
        require(packageQty >= 0L) { "كمية الشراء لا يمكن أن تكون سالبة" }
        require(packageCostQirsh >= 0L) { "تكلفة الشراء لا يمكن أن تكون سالبة" }

        // كمية المخزون الإجمالية = (packageQty * conversionFactor) / 1000
        val totalStockMilliUnits = (packageQty * conversionFactor) / 1000L

        // إجمالي التكلفة بالقرش = (packageCostQirsh * packageQty) / 1000
        val totalCostQirsh = (packageCostQirsh * packageQty) / 1000L

        // تكلفة الوحدة الأساسية الواحدة بالميلي-قرش = (packageCostQirsh * 1000 * 1000) / conversionFactor
        // لضمان الدقة بالميلي-قرش (1 قرش = 1000 ميلي-قرش)
        val baseUnitCostMilliQirsh =
            if (conversionFactor > 0L) {
                (packageCostQirsh * 1_000_000L) / conversionFactor
            } else {
                0L
            }

        return PurchaseConversionResult(
            totalStockMilliUnits = totalStockMilliUnits,
            baseUnitCostMilliQirsh = baseUnitCostMilliQirsh,
            totalCostQirsh = totalCostQirsh,
        )
    }
}
