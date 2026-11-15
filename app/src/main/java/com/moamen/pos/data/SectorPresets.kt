package com.moamen.pos.data

data class SectorPreset(
    val defaultTrackingMode: String,
    val enableBatchTracking: Boolean,
    val enableRecipes: Boolean,
    val enableWeightSales: Boolean,
    val blockExpiredSales: Boolean,
)

object SectorPresets {
    fun forSector(sector: String): SectorPreset =
        when (sector.uppercase()) {
            "RESTAURANT", "BAKERY" -> SectorPreset("RECIPE", false, true, false, false)
            "SUPERMARKET" -> SectorPreset("SIMPLE", false, false, true, false)
            "PHARMACY" -> SectorPreset("BATCH", true, false, false, true)
            "RETAIL", "ELECTRONICS" -> SectorPreset("SIMPLE", false, false, false, false)
            else -> SectorPreset("SIMPLE", false, false, false, false)
        }
}
