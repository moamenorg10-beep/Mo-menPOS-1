package com.moamen.pos.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import java.io.File
import java.io.FileOutputStream

object ImageStorage {
    private const val PRODUCT_IMAGES_DIR = "product_images"
    private const val PRODUCT_IMAGE_MAX_SIDE = 640
    private const val PRODUCT_IMAGE_QUALITY = 85

    /**
     * يحفظ صورة منتج مختارة داخل مخزن التطبيق (`product_images`) مصغّرة (أطول ضلع 640 بكسل) وبصيغة JPEG،
     * مع تصحيح اتجاه الصورة من EXIF وخلفية بيضاء للصور الشفافة. يعيد المسار الكامل أو null عند الفشل.
     * عملية ثقيلة: تُستدعى من خيط الإدخال والإخراج لا الرئيسي.
     */
    fun saveProductImage(
        context: Context,
        uri: Uri,
        fileName: String,
    ): String? {
        return try {
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / (sample * 2) >= PRODUCT_IMAGE_MAX_SIDE &&
                bounds.outHeight / (sample * 2) >= PRODUCT_IMAGE_MAX_SIDE
            ) {
                sample *= 2
            }

            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded =
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    ?: return null

            val rotation = readRotationDegrees(context, uri)
            val longest = maxOf(decoded.width, decoded.height)
            val scale = if (longest > PRODUCT_IMAGE_MAX_SIDE) PRODUCT_IMAGE_MAX_SIDE.toFloat() / longest else 1f
            val matrix =
                Matrix().apply {
                    if (scale != 1f) postScale(scale, scale)
                    if (rotation != 0) postRotate(rotation.toFloat())
                }
            val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

            // JPEG بلا شفافية: الخلفية البيضاء بدل الأسود
            val flat = createBitmap(transformed.width, transformed.height)
            Canvas(flat).apply {
                drawColor(Color.WHITE)
                drawBitmap(transformed, 0f, 0f, null)
            }

            val dir = File(context.filesDir, PRODUCT_IMAGES_DIR)
            if (!dir.exists()) dir.mkdirs()
            val dest = File(dir, "$fileName.jpg")
            FileOutputStream(dest).use { out -> flat.compress(Bitmap.CompressFormat.JPEG, PRODUCT_IMAGE_QUALITY, out) }

            if (transformed !== decoded) decoded.recycle()
            transformed.recycle()
            flat.recycle()

            if (dest.exists() && dest.length() > 0) {
                dest.absolutePath
            } else {
                dest.delete()
                null
            }
        } catch (e: java.io.IOException) {
            AppLog.e("ImageStorage", "Error saving product image: ${e.message}", e)
            null
        } catch (e: SecurityException) {
            AppLog.e("ImageStorage", "Error saving product image: ${e.message}", e)
            null
        } catch (e: IllegalArgumentException) {
            AppLog.e("ImageStorage", "Error saving product image: ${e.message}", e)
            null
        } catch (e: IllegalStateException) {
            AppLog.e("ImageStorage", "Error saving product image: ${e.message}", e)
            null
        }
    }

    private fun readRotationDegrees(
        context: Context,
        uri: Uri,
    ): Int =
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: java.io.IOException) {
            0
        } catch (_: SecurityException) {
            0
        } catch (_: IllegalArgumentException) {
            0
        }

    /** هل الملف داخل مجلد صور المنتجات الخاص بالتطبيق؟ (لا يُحذف أي ملف خارجه). */
    fun isOwnProductImage(
        context: Context,
        path: String,
    ): Boolean =
        try {
            path.isNotBlank() &&
                File(path).canonicalPath.startsWith(File(context.filesDir, PRODUCT_IMAGES_DIR).canonicalPath + File.separator)
        } catch (_: java.io.IOException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }

    /** يحذف ملف صورة منتج أنشأه التطبيق؛ يتجاهل أي مسار آخر. */
    fun deleteProductImage(
        context: Context,
        path: String,
    ) {
        if (!isOwnProductImage(context, path)) return
        try {
            File(path).delete()
        } catch (_: SecurityException) {
        }
    }

    /**
     * هل يمكن عرض الصورة؟ المسار المحلي يُعدّ صالحاً فقط إن كان الملف موجوداً (منتج وصل من جهاز آخر عبر المزامنة
     * يحمل مساراً لا ملف له هنا، فتُعرض أيقونة المنتج بدل مربع فارغ).
     */
    fun isDisplayable(path: String): Boolean =
        path.isNotBlank() && (
            path.startsWith("content://") || path.startsWith("http") ||
                File(path.removePrefix("file://")).exists()
        )

    /** النموذج الذي يعطى لـ Coil: النص كما هو للروابط، و[File] للمسارات المحلية. */
    fun imageModel(path: String): Any =
        if (path.startsWith("content://") ||
            path.startsWith("http")
        ) {
            path
        } else {
            File(path.removePrefix("file://"))
        }

    /**
     * Copies a selected Uri (content://) to internal app storage and returns the local file path.
     * This guarantees the image persists across app restarts without permission revocation issues.
     */
    fun saveImageToInternalStorage(
        context: Context,
        uri: Uri,
        fileName: String,
    ): String? =
        try {
            try {
                val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
            } catch (_: SecurityException) {
                // Persisted grants are unavailable for transient or non-document Uris.
            } catch (_: IllegalArgumentException) {
                // Ignore if persisted permissions aren't supported for this Uri
            }

            val logosDir = File(context.filesDir, "app_logos")
            if (!logosDir.exists()) {
                logosDir.mkdirs()
            }

            val destFile = File(logosDir, "$fileName.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0) {
                destFile.absolutePath
            } else {
                null
            }
        } catch (e: java.io.IOException) {
            AppLog.e("ImageStorage", "Error saving image locally: ${e.message}", e)
            null
        } catch (e: SecurityException) {
            AppLog.e("ImageStorage", "Error saving image locally: ${e.message}", e)
            null
        } catch (e: IllegalArgumentException) {
            AppLog.e("ImageStorage", "Error saving image locally: ${e.message}", e)
            null
        } catch (e: IllegalStateException) {
            AppLog.e("ImageStorage", "Error saving image locally: ${e.message}", e)
            null
        }

    /**
     * Resolves an image path or Uri to a guaranteed local file path.
     * If the path is a content:// Uri, attempts to copy it to internal storage.
     */
    fun resolveImagePath(
        context: Context,
        imageUriOrPath: String,
        fileNameFallback: String = "logo",
    ): String {
        if (imageUriOrPath.isBlank()) return ""

        val file = File(imageUriOrPath)
        if (file.exists() && file.isFile && file.length() > 0) {
            return file.absolutePath
        }

        if (imageUriOrPath.startsWith("file://")) {
            val localPath = imageUriOrPath.removePrefix("file://")
            val localFile = File(localPath)
            if (localFile.exists() && localFile.length() > 0) {
                return localFile.absolutePath
            }
        }

        if (imageUriOrPath.startsWith("content://")) {
            try {
                val uri = imageUriOrPath.toUri()
                val savedPath = saveImageToInternalStorage(context, uri, fileNameFallback)
                if (savedPath != null) {
                    return savedPath
                }
            } catch (e: IllegalArgumentException) {
                AppLog.e("ImageStorage", "Failed to resolve content Uri: $imageUriOrPath", e)
            } catch (e: SecurityException) {
                AppLog.e("ImageStorage", "Failed to resolve content Uri: $imageUriOrPath", e)
            } catch (e: java.io.IOException) {
                AppLog.e("ImageStorage", "Failed to resolve content Uri: $imageUriOrPath", e)
            }
        }

        return imageUriOrPath
    }
}
