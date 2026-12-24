package com.moamen.pos.data

/** إعدادات القطاع غير الوحدات؛ الوحدات المفعّلة لكل قطاع في `SectorModules`. */
data class SectorPreset(
    val defaultTrackingMode: String,
    val blockExpiredSales: Boolean,
    /** كل ضغطة على منتج (أو مسح باركود) تعمل سطر جديد في السلة، بدل ما تزوّد كمية السطر الموجود. */
    val newLinePerAdd: Boolean = false,
)

object SectorPresets {
    fun forSector(sector: String): SectorPreset =
        when (sector.uppercase()) {
            "RESTAURANT", "BAKERY" -> SectorPreset("RECIPE", false, newLinePerAdd = true)
            "SUPERMARKET" -> SectorPreset("SIMPLE", false)
            "PHARMACY" -> SectorPreset("BATCH", true)
            "RETAIL", "ELECTRONICS" -> SectorPreset("SIMPLE", false)
            else -> SectorPreset("SIMPLE", false)
        }
}
