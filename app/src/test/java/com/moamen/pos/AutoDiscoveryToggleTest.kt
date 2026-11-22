package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** زر «اكتشاف الطابعات تلقائياً» (المرحلة 9): معطّل افتراضياً، وبيتخزن مع إعدادات الجهاز ومش بيأثر على الأزرار التانية. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AutoDiscoveryToggleTest {
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        AppSettingsManager.clearAll(context)
    }

    @After
    fun tearDown() {
        AppSettingsManager.clearAll(context)
    }

    @Test
    fun toggle_isOffByDefault() {
        assertFalse(AppSettings().enableAutoDiscovery)
        assertFalse(AppSettingsManager.getSettings(context).enableAutoDiscovery)
    }

    @Test
    fun toggle_roundTrips_andLeavesOtherPrintingTogglesAlone() {
        AppSettingsManager.saveSettings(context, AppSettings(enableMultiPrintStations = true, enableAutoDiscovery = true))
        val loaded = AppSettingsManager.getSettings(context)
        assertTrue(loaded.enableAutoDiscovery)
        assertTrue(loaded.enableMultiPrintStations)
        assertFalse(loaded.enableA4Printing)
        assertFalse(loaded.enableWarehousePrinting)

        AppSettingsManager.saveSettings(context, loaded.copy(enableAutoDiscovery = false))
        assertFalse(AppSettingsManager.getSettings(context).enableAutoDiscovery)
        assertTrue(AppSettingsManager.getSettings(context).enableMultiPrintStations)
    }
}
