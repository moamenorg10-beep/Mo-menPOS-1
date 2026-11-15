package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.sync.DriveAuthManager
import com.moamen.pos.sync.DriveAuthStore
import com.moamen.pos.sync.DriveTokenResult
import com.moamen.pos.sync.DriveTokenSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * اختبارات طبقة ربط Drive (المرحلة 6) بمصدر رموز وهمي. لا تتصل بـ Google، فهي لا تُثبت شيئاً عن
 * Play Services؛ ذلك يُختبر يدوياً على جهاز حقيقي كما تنص الخطة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriveAuthManagerTest {
    private lateinit var context: Context
    private lateinit var store: DriveAuthStore

    private class FakeSource(
        var next: DriveTokenResult,
    ) : DriveTokenSource {
        var calls = 0

        override suspend fun fetch(accountEmail: String): DriveTokenResult {
            calls++
            return next
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        store = DriveAuthStore(context)
        store.unlink()
    }

    @Test
    fun noLinkedAccount_returnsNullWithoutCallingSource(): Unit =
        runBlocking {
            val source = FakeSource(DriveTokenResult.Token("unused"))
            val manager = DriveAuthManager(store, source)

            assertNull(manager.accessTokenOrNull())
            assertEquals(0, source.calls)
        }

    @Test
    fun linkAccount_withToken_savesEmailAndServesToken(): Unit =
        runBlocking {
            val source = FakeSource(DriveTokenResult.Token("tok-1"))
            val manager = DriveAuthManager(store, source)

            assertEquals(DriveTokenResult.Token("tok-1"), manager.linkAccount("owner@example.com"))
            assertEquals("owner@example.com", manager.linkedEmail())
            assertEquals("tok-1", manager.accessTokenOrNull())
        }

    @Test
    fun linkAccount_needingConsent_doesNotSaveAccount(): Unit =
        runBlocking {
            val source = FakeSource(DriveTokenResult.NeedsConsent(null))
            val manager = DriveAuthManager(store, source)

            assertTrue(manager.linkAccount("owner@example.com") is DriveTokenResult.NeedsConsent)
            assertNull(manager.linkedEmail())
        }

    @Test
    fun revokedPermission_flagsRelink_andRelinkingClearsIt(): Unit =
        runBlocking {
            store.link("owner@example.com")
            val source = FakeSource(DriveTokenResult.NeedsConsent(null))
            val manager = DriveAuthManager(store, source)

            assertNull(manager.accessTokenOrNull())
            assertTrue(manager.needsRelink())

            source.next = DriveTokenResult.Token("fresh")
            assertEquals(DriveTokenResult.Token("fresh"), manager.linkAccount("owner@example.com"))
            assertFalse(manager.needsRelink())
        }

    @Test
    fun invalidAccount_flagsRelink(): Unit =
        runBlocking {
            store.link("owner@example.com")
            val manager = DriveAuthManager(store, FakeSource(DriveTokenResult.Invalid("account removed")))

            assertNull(manager.accessTokenOrNull())
            assertTrue(manager.needsRelink())
        }

    @Test
    fun transientError_keepsLinkAndDoesNotFlagRelink(): Unit =
        runBlocking {
            store.link("owner@example.com")
            val manager = DriveAuthManager(store, FakeSource(DriveTokenResult.Transient("network")))

            assertNull(manager.accessTokenOrNull())
            assertFalse(manager.needsRelink())
            assertEquals("owner@example.com", manager.linkedEmail())
        }

    @Test
    fun unlink_clearsAccountAndFlag(): Unit =
        runBlocking {
            store.link("owner@example.com")
            store.markNeedsRelink()
            val manager = DriveAuthManager(store, FakeSource(DriveTokenResult.Token("x")))

            manager.unlink()

            assertNull(manager.linkedEmail())
            assertFalse(manager.needsRelink())
        }
}
