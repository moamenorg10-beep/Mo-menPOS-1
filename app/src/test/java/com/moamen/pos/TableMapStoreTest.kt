package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.model.TableDef
import com.moamen.pos.data.model.TableShape
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.TableMapStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** المرحلة 11: تخزين خريطة الطاولات على الجهاز وزر «خريطة الطاولات» (يحتاج SharedPreferences فعلياً). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TableMapStoreTest {
    private lateinit var context: Context

    private fun clear() {
        context
            .getSharedPreferences(TableMapStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        AppSettingsManager.clearAll(context)
        clear()
    }

    @After
    fun tearDown() {
        AppSettingsManager.clearAll(context)
        clear()
    }

    @Test
    fun emptyByDefault() {
        assertTrue(TableMapStore.load(context).isEmpty())
    }

    @Test
    fun saveAndLoad_roundTripsShapeSeatsAndReservation() {
        val saved =
            TableMapStore.save(
                context,
                listOf(
                    TableDef("2", TableShape.ROUND, 6, reserved = true),
                    TableDef("1", TableShape.RECT, 8),
                ),
            )
        assertEquals(listOf("1", "2"), saved.map { it.number })
        assertEquals(saved, TableMapStore.load(context))
        assertTrue(TableMapStore.load(context).first { it.number == "2" }.reserved)
        assertEquals(TableShape.RECT, TableMapStore.load(context).first { it.number == "1" }.shape)
    }

    @Test
    fun load_survivesCorruptJson_andCleansBadEntries() {
        context
            .getSharedPreferences(TableMapStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("tables", "{not json")
            .commit()
        assertTrue(TableMapStore.load(context).isEmpty())

        val decoded = TableMapStore.decode("""[{"number":"5#"},{"number":"3","shape":"X","seats":50},{"number":"3"},{"number":"4"}]""")
        assertEquals(listOf("3", "4"), decoded.map { it.number })
        assertEquals(TableShape.SQUARE, decoded[0].shape)
        assertEquals(20, decoded[0].seats)
    }

    @Test
    fun tableMapToggle_isOffByDefault_andRoundTrips() {
        assertFalse(AppSettingsManager.getSettings(context).enableTableMap)
        AppSettingsManager.saveSettings(context, AppSettings(enableTableMap = true))
        assertTrue(AppSettingsManager.getSettings(context).enableTableMap)
    }
}
