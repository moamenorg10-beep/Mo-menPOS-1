package com.moamen.pos

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.domain.feature.LicensePlan
import com.moamen.pos.util.LicenseManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LicenseManagerTest {
    @After
    fun forgetPlan() = LicenseManager.forgetPlan()

    @Test
    fun testKnownPlanFollowsLastCheckAndDefaultsToAdvanced() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LicenseManager.forgetPlan()
        assertEquals(LicensePlan.ADVANCED, LicenseManager.knownPlan())
        LicenseManager.check(context)
        assertEquals(LicensePlan.BASIC, LicenseManager.knownPlan())
        val now = System.currentTimeMillis()
        LicenseManager.applyTrialReply(context, serverNow = now, start = now, end = now + dayMs)
        LicenseManager.check(context)
        assertEquals(LicensePlan.TRIAL, LicenseManager.knownPlan())
    }

    @Test
    fun testConfiguredPublicKeyIsValid() {
        val keyB64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEwF1h5d+mEs0rQ+Modp0oSqfU1ikNEr3+XnohoF4eZpidLVy8YsIP4iycidt0aPj/C7+yZFMw/yMALYJmNDom3A=="
        val raw = Base64.decode(keyB64, Base64.DEFAULT)
        val spec = X509EncodedKeySpec(raw)
        val kf = KeyFactory.getInstance("EC")
        val pubKey = kf.generatePublic(spec)
        assertNotNull("Public key should parse successfully", pubKey)
        assertEquals("EC", pubKey.algorithm)
    }

    @Test
    fun testDeviceCodeFormat() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val code = LicenseManager.deviceCode(context)
        assertNotNull(code)
        assertTrue("Device code should match XXXX-XXXX-XXXX format", code.matches(Regex("^[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}$")))
    }

    private val dayMs = 24L * 60 * 60 * 1000

    @Test
    fun testTrialNeedsInternetBeforeFirstSync() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(LicenseManager.Result.NEEDS_INTERNET, LicenseManager.check(context).result)
        assertTrue(!LicenseManager.isActivated(context))
        assertTrue(!LicenseManager.hasToken(context))
    }

    @Test
    fun testTrialValidAfterServerReply() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        assertTrue(LicenseManager.applyTrialReply(context, serverNow = now, start = now, end = now + dayMs))
        val state = LicenseManager.check(context)
        assertEquals(LicenseManager.Result.TRIAL, state.result)
        assertEquals(1, state.daysLeft)
        assertTrue(LicenseManager.isActivated(context))
    }

    @Test
    fun testTrialExpiredWhenServerEndPassed() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        assertTrue(LicenseManager.applyTrialReply(context, serverNow = now, start = now - 2 * dayMs, end = now - dayMs))
        assertEquals(LicenseManager.Result.TRIAL_EXPIRED, LicenseManager.check(context).result)
        assertTrue(!LicenseManager.isActivated(context))
    }

    @Test
    fun testTrialRejectsNonsenseReply() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        assertTrue(!LicenseManager.applyTrialReply(context, serverNow = now, start = now, end = now - 1000))
        assertTrue(!LicenseManager.applyTrialReply(context, serverNow = now, start = 0L, end = now + dayMs))
        assertEquals(LicenseManager.Result.NEEDS_INTERNET, LicenseManager.check(context).result)
    }
}
