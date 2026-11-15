package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.util.ImageStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** دوال الملفات لصور المنتجات (الحفظ والتصغير نفسه يُجرَّب يدوياً على جهاز). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductImageStorageTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun ownDir(): File = File(context.filesDir, "product_images").apply { mkdirs() }

    @Test
    fun isDisplayable_dependsOnFileExistence() {
        val file = File(ownDir(), "a.jpg").apply { writeBytes(byteArrayOf(1)) }
        assertTrue(ImageStorage.isDisplayable(file.absolutePath))

        file.delete()
        assertFalse(ImageStorage.isDisplayable(file.absolutePath))
        assertFalse(ImageStorage.isDisplayable(""))
        assertTrue(ImageStorage.isDisplayable("content://media/external/images/1"))
    }

    @Test
    fun deleteProductImage_onlyDeletesInsideOwnFolder() {
        val own = File(ownDir(), "b.jpg").apply { writeBytes(byteArrayOf(1)) }
        val outside = File(context.filesDir, "keep.jpg").apply { writeBytes(byteArrayOf(1)) }

        ImageStorage.deleteProductImage(context, outside.absolutePath)
        assertTrue(outside.exists())

        ImageStorage.deleteProductImage(context, own.absolutePath)
        assertFalse(own.exists())
    }

    @Test
    fun isOwnProductImage_rejectsPathTraversal() {
        val sneaky = File(ownDir(), "../keep2.jpg")
        assertFalse(ImageStorage.isOwnProductImage(context, sneaky.path))
    }

    @Test
    fun imageModel_usesFileForLocalPathsAndStringForUris() {
        assertTrue(ImageStorage.imageModel("/data/x.jpg") is File)
        assertTrue(ImageStorage.imageModel("file:///data/x.jpg") is File)
        assertEquals("content://a/b", ImageStorage.imageModel("content://a/b"))
    }
}
