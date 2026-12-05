package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules
import com.moamen.pos.util.PrintStationStore
import com.moamen.pos.util.PrinterSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** تخزين المحطات الإضافية في إعدادات الجهاز وزر «محطات الطباعة المتعددة» (يحتاج SharedPreferences فعلياً). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrintStationStoreTest {
    private lateinit var context: Context
    private val settings = PrinterSettings(connectionType = "NETWORK", networkIpAddress = "192.168.1.50", paperWidth = 58)

    private fun clearPrinterPrefs() {
        val printerPrefs = context.getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
        printerPrefs.edit().clear().commit()
    }

    private val kitchen = PrintStation("st_k", "NETWORK", "", "", "192.168.1.60", 9100, 80, "مطبخ")
    private val bar = PrintStation("st_b", "BLUETOOTH", "BarPrinter", "11:22:33:44:55:66", "192.168.1.100", 9100, 58, "بار")

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        AppSettingsManager.clearAll(context)
        clearPrinterPrefs()
    }

    @After
    fun tearDown() {
        AppSettingsManager.clearAll(context)
        clearPrinterPrefs()
    }

    @Test
    fun multiStationToggle_isOffByDefault_andRoundTrips() {
        assertFalse(AppSettings().enableMultiPrintStations)
        assertFalse(AppSettingsManager.getSettings(context).enableMultiPrintStations)
        assertFalse(AppSettingsManager.isMultiPrintStationsEnabled(context))

        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = true))
        assertTrue(AppSettingsManager.getSettings(context).enableMultiPrintStations)
        assertTrue(AppSettingsManager.isMultiPrintStationsEnabled(context))
    }

    @Test
    fun resetToDefaults_turnsToggleOff() {
        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = true))
        AppSettingsManager.resetToDefaults(context)
        assertFalse(AppSettingsManager.isMultiPrintStationsEnabled(context))
    }

    @Test
    fun noSavedStations_meansEmptyList() {
        assertTrue(PrintStationStore.loadExtras(context).isEmpty())
    }

    @Test
    fun stations_roundTripWithAllFields() {
        PrintStationStore.saveExtras(context, listOf(kitchen, bar))
        assertEquals(listOf(kitchen, bar), PrintStationStore.loadExtras(context))
    }

    @Test
    fun toggleOff_allStationsIsOnlyTheDefault_evenWithSavedStations() {
        PrintStationStore.saveExtras(context, listOf(kitchen))
        val all = PrintStationStore.allStations(context, settings)
        assertEquals(listOf(PrintStation.fromSettings(settings)), all)
    }

    @Test
    fun toggleOn_allStationsIsDefaultThenSavedStations() {
        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = true))
        PrintStationStore.saveExtras(context, listOf(kitchen, bar))
        val all = PrintStationStore.allStations(context, settings)
        assertEquals(listOf(PrintStation.fromSettings(settings), kitchen, bar), all)
        assertEquals(PrintStation.DEFAULT_ID, all.first().id)
    }

    @Test
    fun sanitize_dropsDefaultId_duplicates_andUnsupportedConnections() {
        val bad =
            listOf(
                kitchen.copy(id = PrintStation.DEFAULT_ID),
                kitchen,
                kitchen.copy(name = "نسخة مكررة"),
                bar.copy(id = "st_none", connectionType = "NONE"),
                bar.copy(id = " "),
                bar,
            )
        PrintStationStore.saveExtras(context, bad)
        assertEquals(listOf(kitchen, bar), PrintStationStore.loadExtras(context))
    }

    @Test
    fun sanitize_fixesBadPaperAndPort_andCapsTheCount() {
        val odd = kitchen.copy(paperWidth = 72, networkPort = 99999)
        val many = (1..12).map { kitchen.copy(id = "st_$it", name = "م$it") }
        PrintStationStore.saveExtras(context, listOf(odd))
        val loaded = PrintStationStore.loadExtras(context).single()
        assertEquals(80, loaded.paperWidth)
        assertEquals(9100, loaded.networkPort)

        PrintStationStore.saveExtras(context, many)
        assertEquals(PrintStationRules.MAX_EXTRA_STATIONS, PrintStationStore.loadExtras(context).size)
    }

    @Test
    fun corruptedJson_neverCrashes_andIsTreatedAsEmpty() {
        val prefs = context.getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("printStations", "{not json[").commit()
        assertTrue(PrintStationStore.loadExtras(context).isEmpty())
    }

    @Test
    fun factoryResetOfPrinterPrefs_removesStations_andDefaultIsRebuiltFromSettings() {
        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = true))
        PrintStationStore.saveExtras(context, listOf(kitchen))
        clearPrinterPrefs()
        assertTrue(PrintStationStore.loadExtras(context).isEmpty())
        assertEquals(
            listOf(PrintStation.fromSettings(settings)),
            PrintStationStore.allStations(context, settings),
        )
    }

    @Test
    fun newStationId_isNeverTheDefaultId_andUnique() {
        val ids = (1..50).map { PrintStationStore.newStationId() }.toSet()
        assertEquals(50, ids.size)
        assertFalse(PrintStation.DEFAULT_ID in ids)
    }
}
