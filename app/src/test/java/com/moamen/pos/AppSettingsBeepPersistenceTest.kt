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

/** الاختبار الوحيد الذي يحتاج SharedPreferences فعليًا، ولذلك يبقى على Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppSettingsBeepPersistenceTest {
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
    fun individualBeepTogglesRoundTripThroughPreferences() {
        AppSettingsManager.saveSettings(
            context,
            AppSettings(enableSoundEffects = true, enableBarcodeBeep = false, enableAddToCartBeep = false),
        )
        val loaded = AppSettingsManager.getSettings(context)

        assertTrue(loaded.enableSoundEffects)
        assertFalse(loaded.enableBarcodeBeep)
        assertFalse(loaded.enableAddToCartBeep)
    }
}
