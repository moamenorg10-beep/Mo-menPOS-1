package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.ReportsPrefs
import com.moamen.pos.util.SavedReportPeriod
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReportsPrefsTest {
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        ReportsPrefs.clear(context)
    }

    @After
    fun tearDown() {
        ReportsPrefs.clear(context)
    }

    @Test
    fun periodRoundTrips() {
        assertNull(ReportsPrefs.loadPeriod(context))
        ReportsPrefs.savePeriod(context, SavedReportPeriod("THIS_MONTH", 10L, 20L))
        assertEquals(SavedReportPeriod("THIS_MONTH", 10L, 20L), ReportsPrefs.loadPeriod(context))
    }

    @Test
    fun optionsAndCashMethodPersist() {
        assertFalse(ReportsPrefs.getOption(context, "customer_statement.detailed", false))
        ReportsPrefs.setOption(context, "customer_statement.detailed", true)
        assertTrue(ReportsPrefs.getOption(context, "customer_statement.detailed", false))
        assertNull(ReportsPrefs.getCashMethodName(context))
        ReportsPrefs.setCashMethodName(context, "CARD")
        assertEquals("CARD", ReportsPrefs.getCashMethodName(context))
    }

    @Test
    fun factoryResetClearsReportsPrefs() {
        ReportsPrefs.savePeriod(context, SavedReportPeriod("TODAY", 1L, 2L))
        AppSettingsManager.clearAll(context)
        assertNull(ReportsPrefs.loadPeriod(context))
    }
}
