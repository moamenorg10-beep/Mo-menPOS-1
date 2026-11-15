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
 * ربط مجلد المزامنة (SAF) بمصدر وهمي: الهوية المخزّنة هي عنوان المجلد واسمه للعرض يُحفظ معه.
 * لا يلمس Drive ولا مزوّد المستندات؛ ذلك يُجرَّب يدوياً على جهاز حقيقي.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FolderLinkTest {
    private val tree = "content://com.google.android.apps.docs.storage/tree/folder-1"

    private lateinit var store: DriveAuthStore

    private class FakeSource(
        var next: DriveTokenResult,
    ) : DriveTokenSource {
        override suspend fun fetch(accountEmail: String): DriveTokenResult = next
    }

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        store = DriveAuthStore(context)
        store.unlink()
    }

    @Test
    fun linkFolder_savesIdentityAndLabel(): Unit =
        runBlocking {
            val manager = DriveAuthManager(store, FakeSource(DriveTokenResult.Token("folder")))

            assertEquals(DriveTokenResult.Token("folder"), manager.linkFolder(tree, "مزامنة المتجر"))
            assertEquals(tree, manager.linkedEmail())
            assertEquals("مزامنة المتجر", manager.linkedLabel())
            assertFalse(manager.needsRelink())
        }

    @Test
    fun linkFolder_whenInvalid_savesNothing(): Unit =
        runBlocking {
            val manager = DriveAuthManager(store, FakeSource(DriveTokenResult.Invalid("no grant")))

            assertTrue(manager.linkFolder(tree, "مزامنة المتجر") is DriveTokenResult.Invalid)
            assertNull(manager.linkedEmail())
            assertNull(manager.linkedLabel())
        }

    @Test
    fun lostFolderPermission_flagsRelink_andUnlinkClearsLabel(): Unit =
        runBlocking {
            val source = FakeSource(DriveTokenResult.Token("folder"))
            val manager = DriveAuthManager(store, source)
            manager.linkFolder(tree, "مزامنة المتجر")

            source.next = DriveTokenResult.Invalid("سُحبت صلاحية الوصول إلى المجلد")
            assertNull(manager.accessTokenOrNull())
            assertTrue(manager.needsRelink())

            manager.unlink()
            assertNull(manager.linkedEmail())
            assertNull(manager.linkedLabel())
            assertFalse(manager.needsRelink())
        }
}
