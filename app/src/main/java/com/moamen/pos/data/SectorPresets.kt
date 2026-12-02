package com.moamen.pos.data

/** إعدادات القطاع غير الوحدات؛ الوحدات المفعّلة لكل قطاع في `SectorModules`. */
data class SectorPreset(
    val defaultTrackingMode: String,
    val blockExpiredSales: Boolean,
)

object SectorPresets {
    fun forSector(sector: String): SectorPreset =
        when (sector.uppercase()) {
            "RESTAURANT", "BAKERY" -> SectorPreset("RECIPE", false)
            "SUPERMARKET" -> SectorPreset("SIMPLE", false)
            "PHARMACY" -> SectorPreset("BATCH", true)
            "RETAIL", "ELECTRONICS" -> SectorPreset("SIMPLE", false)
            else -> SectorPreset("SIMPLE", false)
        }
}
