package com.moamen.keygen

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.moamen.keygen.util.LicenseAdmin
import com.moamen.keygen.util.LicenseKeyring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LicenseAdminTest {
    private fun freshContext(): Context {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context
            .getSharedPreferences("license_admin_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        return context
    }

    /** المفتاح العام الأول (الحالي) المكتوب فعلاً في تطبيق الكاشير. */
    private fun appCurrentPublicKey(): String {
        val file =
            listOf(
                "../app/src/main/java/com/moamen/pos/util/LicenseManager.kt",
                "app/src/main/java/com/moamen/pos/util/LicenseManager.kt",
            ).map(::File).first { it.exists() }
        val m =
            Regex("""PUBLIC_KEYS_B64[^=]*=\s*listOf\(\s*(?://[^\n]*\n\s*)*"([A-Za-z0-9+/=]+)"""")
                .find(file.readText())
        return requireNotNull(m) { "تعذر إيجاد المفتاح العام في LicenseManager.kt" }.groupValues[1]
    }

    @Test
    fun keyringPublicKeyMatchesTheKeyInsideTheApp() {
        assertEquals(
            "المفتاح العام في LicenseManager.kt لا يطابق المولّد — انسخ LicenseKeyring.PUBLIC_KEY_B64 إلى أول PUBLIC_KEYS_B64",
            LicenseKeyring.PUBLIC_KEY_B64,
            appCurrentPublicKey(),
        )
    }

    @Test
    fun setupWithPasswordOnly_thenIssuedKeyVerifiesWithTheAppPublicKey() {
        val context = freshContext()
        assertFalse(LicenseAdmin.hasKey(context))

        val passphrase = "mypassphrase12345"
        LicenseAdmin.createKey(context, passphrase)
        assertTrue(LicenseAdmin.hasKey(context))

        val privateKey = LicenseAdmin.unlock(context, passphrase)
        val token = LicenseAdmin.issue(privateKey, "A1B2-C3D4-E5F6", days = 30, plan = LicenseAdmin.PLAN_BASIC)
        assertNotNull(token)

        // نفس خطوات LicenseManager.verifySignature لكن بالمفتاح العام الذي داخل التطبيق فعلاً
        val (p, s) = token!!.split(".")

        fun b64d(x: String) = Base64.decode(x + "=".repeat((4 - x.length % 4) % 4), Base64.URL_SAFE)
        val payload = b64d(p)
        val pub =
            KeyFactory
                .getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.decode(appCurrentPublicKey(), Base64.DEFAULT)))
        val ok =
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(pub)
                update(payload)
                verify(b64d(s))
            }
        assertTrue("المفتاح الصادر لا يجتاز تحقق التطبيق", ok)
        assertTrue(String(payload).startsWith("A1B2C3D4E5F6|"))
        assertTrue("الخطة داخل المفتاح الموقَّع", String(payload).endsWith("|basic"))
    }

    @Test
    fun fingerprintMatchesTheOneComputedFromTheAppKey() {
        val digest =
            java.security.MessageDigest
                .getInstance("SHA-256")
                .digest(Base64.decode(appCurrentPublicKey(), Base64.DEFAULT))
                .take(4)
                .joinToString("") { "%02X".format(it) }
                .chunked(4)
                .joinToString("-")
        assertEquals(digest, LicenseAdmin.keyFingerprint())
    }

    @Test
    fun wrongPasswordCannotUnlock() {
        val context = freshContext()
        LicenseAdmin.createKey(context, "mypassphrase12345")
        val failed = runCatching { LicenseAdmin.unlock(context, "another-wrong-pass") }.isFailure
        assertTrue(failed)
    }

    @Test
    fun staleSealFromAnOlderKeygenIsTreatedAsMissing() {
        val context = freshContext()
        context
            .getSharedPreferences("license_admin_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("sealed_private_key", "old")
            .putString("public_key", "OLD-KEY")
            .apply()
        assertFalse(LicenseAdmin.hasKey(context))
        LicenseAdmin.createKey(context, "mypassphrase12345")
        assertTrue(LicenseAdmin.hasKey(context))
    }

    @Test
    fun deviceCodeParsingIsForgiving() {
        assertEquals("A1B2C3D4E5F6", LicenseAdmin.normalizeDevice("a1b2-c3d4-e5f6"))
        assertEquals("A1B2C3D4E5F6", LicenseAdmin.normalizeDevice("  A1B2 C3D4 E5F6 "))
        assertEquals("A1B2C3D4E5F6", LicenseAdmin.normalizeDevice("ID: A1B2-C3D4-E5F6"))
        assertNull(LicenseAdmin.normalizeDevice("A1B2-C3D4"))
        assertNull(LicenseAdmin.normalizeDevice(""))
    }
}
