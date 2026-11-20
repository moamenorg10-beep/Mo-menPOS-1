package com.moamen.pos

import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintFallback
import com.moamen.pos.util.PrintRouter
import com.moamen.pos.util.PrintRoutingTable
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrinterSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات وحدة نقية لتوجيه الطباعة (بدون Android): الافتراضي بدون جدول ما بيغيّرش السلوك، والجدول بيوجّه حسب النوع والتصنيف. */
class PrintRouterTest {
    private val settings =
        PrinterSettings(
            connectionType = "NETWORK",
            networkIpAddress = "192.168.1.50",
            networkPort = 9101,
            bluetoothMacAddress = "AA:BB:CC:DD:EE:FF",
            paperWidth = 58,
            storeName = "اسم تجريبي",
            kitchenAutoPrint = true,
        )

    @Test
    fun everyDocType_routesToDefaultStationBuiltFromCurrentSettings() {
        val expected = PrintStation.fromSettings(settings)
        PrintDocType.entries.forEach { docType ->
            assertEquals(expected, PrintRouter.stationFor(docType, settings))
        }
        assertEquals(PrintStation.DEFAULT_ID, expected.id)
    }

    @Test
    fun defaultStation_appliedToSettings_returnsSettingsUnchanged() {
        val station = PrintStation.fromSettings(settings)
        assertEquals(settings, station.applyTo(settings))
    }

    @Test
    fun station_overridesOnlyConnectionAndPaper_keepsDocumentDesign() {
        val other =
            PrintStation(
                id = "kitchen",
                connectionType = "NETWORK",
                bluetoothDeviceName = "",
                bluetoothMacAddress = "",
                networkIpAddress = "192.168.1.60",
                networkPort = 9100,
                paperWidth = 80,
            )
        val applied = other.applyTo(settings)
        assertEquals("192.168.1.60", applied.networkIpAddress)
        assertEquals(80, applied.paperWidth)
        assertEquals(settings.storeName, applied.storeName)
        assertEquals(settings.kitchenAutoPrint, applied.kitchenAutoPrint)
        assertNotEquals(settings, applied)
    }

    private fun station(
        id: String,
        name: String,
        paper: Int = 80,
    ) = PrintStation(id, "NETWORK", "", "", "192.168.1.9", 9100, paper, name)

    private val default = PrintStation.fromSettings(settings)
    private val kitchen = station("st_k", "مطبخ")
    private val bar = station("st_b", "بار", 58)
    private val stations = listOf(default, kitchen, bar)

    private data class Item(
        val name: String,
        val category: Long?,
    )

    @Test
    fun emptyTable_routesEveryDocTypeToDefault() {
        PrintDocType.entries.forEach { assertEquals(default, PrintRouter.stationFor(it, stations, PrintRoutingTable())) }
    }

    @Test
    fun docRoute_sendsThatTypeToItsStation_othersStayDefault() {
        val table = PrintRoutingTable().withDocRoute(PrintDocType.KITCHEN_TICKET, "st_k")
        assertEquals(kitchen, PrintRouter.stationFor(PrintDocType.KITCHEN_TICKET, stations, table))
        assertEquals(default, PrintRouter.stationFor(PrintDocType.CUSTOMER_RECEIPT, stations, table))
    }

    @Test
    fun docRoute_toDeletedStation_fallsBackToDefault() {
        val table = PrintRoutingTable().withDocRoute(PrintDocType.REPORT, "st_gone")
        assertEquals(default, PrintRouter.stationFor(PrintDocType.REPORT, stations, table))
    }

    @Test
    fun withDocRoute_toDefault_removesTheEntry() {
        val table = PrintRoutingTable().withDocRoute(PrintDocType.REPORT, "st_k").withDocRoute(PrintDocType.REPORT, PrintStation.DEFAULT_ID)
        assertTrue(table.docRoutes.isEmpty())
    }

    @Test
    fun splitByStation_groupsByCategory_keepsItemOrder_andFollowsKitchenRoute() {
        val table =
            PrintRoutingTable()
                .withDocRoute(PrintDocType.KITCHEN_TICKET, "st_k")
                .withCategoryRoute(5L, "st_b")
        val items = listOf(Item("برجر", 1L), Item("شاي", 5L), Item("بطاطس", null), Item("قهوة", 5L))
        val parts = PrintRouter.splitByStation(items, { it.category }, stations, table)
        assertEquals(listOf(kitchen, bar), parts.map { it.station })
        assertEquals(listOf("برجر", "بطاطس"), parts[0].items.map { it.name })
        assertEquals(listOf("شاي", "قهوة"), parts[1].items.map { it.name })
    }

    @Test
    fun splitByStation_categoryExplicitlyOnDefault_overridesKitchenRoute() {
        val table =
            PrintRoutingTable()
                .withDocRoute(PrintDocType.KITCHEN_TICKET, "st_k")
                .withCategoryRoute(7L, PrintStation.DEFAULT_ID)
        val parts = PrintRouter.splitByStation(listOf(Item("حلو", 7L), Item("أكل", 1L)), { it.category }, stations, table)
        assertEquals(listOf(default, kitchen), parts.map { it.station })
    }

    @Test
    fun splitByStation_singleStation_returnsOnePart_andDeletedCategoryStationFollowsKitchen() {
        val table = PrintRoutingTable().withCategoryRoute(5L, "st_gone")
        val parts = PrintRouter.splitByStation(listOf(Item("شاي", 5L), Item("أكل", 1L)), { it.category }, stations, table)
        assertEquals(1, parts.size)
        assertEquals(default, parts[0].station)
        assertEquals(2, parts[0].items.size)
    }

    @Test
    fun splitByStation_emptyItems_returnsOneEmptyKitchenPart() {
        val parts = PrintRouter.splitByStation(emptyList<Item>(), { it.category }, stations, PrintRoutingTable())
        assertEquals(1, parts.size)
        assertTrue(parts[0].items.isEmpty())
    }

    @Test
    fun prunedAndWithoutStation_dropRoutesToMissingStations() {
        val table =
            PrintRoutingTable()
                .withDocRoute(PrintDocType.REPORT, "st_k")
                .withCategoryRoute(5L, "st_b")
                .withCategoryRoute(6L, PrintStation.DEFAULT_ID)
        assertEquals(mapOf(PrintDocType.REPORT to "st_k"), table.pruned(setOf("st_k")).docRoutes)
        assertEquals(mapOf(6L to PrintStation.DEFAULT_ID), table.pruned(setOf("st_k")).categoryRoutes)
        assertTrue(table.withoutStation("st_k").docRoutes.isEmpty())
        assertEquals(setOf(6L), table.withoutStation("st_b").categoryRoutes.keys)
    }

    @Test
    fun fallback_isDefaultForExtraStation_whenEnabled_otherwiseNull() {
        val on = PrintRoutingTable(fallbackToDefault = true)
        val off = PrintRoutingTable(fallbackToDefault = false)
        assertEquals(default, PrintFallback.fallbackFor(kitchen, stations, on))
        assertNull(PrintFallback.fallbackFor(kitchen, stations, off))
        assertNull(PrintFallback.fallbackFor(default, stations, on))
    }

    @Test
    fun cashDrawer_pulsesOnlyForDefaultStation() {
        val withDrawer = settings.copy(openCashDrawer = true)
        assertTrue(default.applyTo(withDrawer).openCashDrawer)
        assertFalse(kitchen.applyTo(withDrawer).openCashDrawer)
        assertFalse(default.applyTo(withDrawer.copy(openCashDrawer = false)).openCashDrawer)
    }
}
