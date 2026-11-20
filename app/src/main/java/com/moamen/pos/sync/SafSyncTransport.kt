package com.moamen.pos.sync

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

/** لاحقة الملف المؤقت أثناء الرفع. تُخفى من القوائم، فلا يقرأ جهاز آخر ملفاً ناقصاً. */
private const val PART_SUFFIX = ".part"

/** نوع MIME ثابت: بعض المزوّدين يضيفون لاحقة للاسم بحسب النوع، و`octet-stream` لا يُضاف له شيء. */
private const val BINARY_MIME = "application/octet-stream"

/**
 * وسيط النقل عبر **مجلد يختاره المستخدم** (Storage Access Framework)، ومنه مجلد داخل Google Drive
 * يظهر في منتقي المجلدات في أندرويد. لا حساب Google API ولا تسجيل تطبيق ولا SHA-1:
 * تطبيق Drive نفسه يتولى المزامنة، وكل أجهزة المتجر تسجّل الدخول بالإيميل نفسه وتختار المجلد نفسه.
 *
 * **حدود معروفة** (يتحمّلها الاختيار، وتنعكس على الواجهة):
 * - تطبيق Drive يخزّن القوائم مؤقتاً، فقد يتأخر ظهور ملفات جهاز آخر حتى يحدّث Drive مجلده.
 * - لا وقت خادم: [ListFilesResult.serverTimeMs] و[UploadResult.serverTimeMs] فارغان، فلا يُحسب انحراف
 *   الساعة. يجب أن يكون التاريخ والوقت تلقائيين على كل الأجهزة.
 * - `createdTime` هو آخر تعديل للملف (الملفات تُكتب مرة واحدة ولا تُعدَّل).
 *
 * @param treeUriProvider عنوان المجلد المختار (tree URI) كنص، أو null إن لم يُختر مجلد.
 */
class SafSyncTransport(
    private val context: Context,
    private val treeUriProvider: () -> String?,
) : SyncTransport {
    private val resolver get() = context.contentResolver

    private fun tree(): Uri {
        val raw = treeUriProvider()?.takeIf { it.isNotBlank() } ?: throw IOException("لم يُختر مجلد المزامنة")
        return raw.toUri()
    }

    private fun rootDocumentUri(tree: Uri): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    /** كل الملفات (لا المجلدات ولا المؤقتة) في جذر المجلد المختار. */
    private fun children(): List<RemoteFileInfo> {
        val tree = tree()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val projection =
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
        val list = mutableListOf<RemoteFileInfo>()
        try {
            val cursor =
                resolver.query(childrenUri, projection, null, null, null)
                    ?: throw IOException("تعذّر قراءة مجلد المزامنة")
            cursor.use { c ->
                while (c.moveToNext()) {
                    val mime = if (c.isNull(4)) null else c.getString(4)
                    val name = if (c.isNull(1)) null else c.getString(1)
                    val skip =
                        mime == DocumentsContract.Document.MIME_TYPE_DIR ||
                            name == null || name.endsWith(PART_SUFFIX)
                    if (!skip && name != null) {
                        val modified = if (c.isNull(3)) 0L else c.getLong(3)
                        list.add(
                            RemoteFileInfo(
                                id = c.getString(0),
                                name = name,
                                size = if (c.isNull(2)) 0L else c.getLong(2),
                                createdTime = if (modified > 0L) modified else System.currentTimeMillis(),
                            ),
                        )
                    }
                }
            }
        } catch (e: SecurityException) {
            throw IOException("لا صلاحية على مجلد المزامنة: ${e.message}", e)
        } catch (e: IllegalArgumentException) {
            throw IOException("مجلد المزامنة غير صالح: ${e.message}", e)
        }
        return list
    }

    override suspend fun listFiles(
        prefix: String?,
        pageSize: Int,
        pageToken: String?,
    ): ListFilesResult =
        withContext(AppDispatchers.io) {
            var matched = children()
            if (!prefix.isNullOrEmpty()) matched = matched.filter { it.name.startsWith(prefix) }
            matched = matched.sortedWith(compareBy({ it.createdTime }, { it.name }))

            val start = pageToken?.toIntOrNull() ?: 0
            val end = (start + pageSize).coerceAtMost(matched.size)
            val page = if (start < matched.size) matched.subList(start, end) else emptyList()
            ListFilesResult(page, if (end < matched.size) end.toString() else null, null)
        }

    override suspend fun getFileByName(fileName: String): RemoteFileInfo? = findFilesByName(fileName).firstOrNull()

    override suspend fun findFilesByName(fileName: String): List<RemoteFileInfo> =
        withContext(AppDispatchers.io) {
            children().filter { it.name == fileName }.sortedBy { it.createdTime }
        }

    override suspend fun uploadFile(
        fileName: String,
        content: ByteArray,
        mimeType: String,
    ): UploadResult =
        withContext(AppDispatchers.io) {
            val tree = tree()
            val parent = rootDocumentUri(tree)
            try {
                val id = uploadViaTempFile(parent, fileName, content) ?: uploadDirect(parent, fileName, content)
                UploadResult(id, null)
            } catch (e: SecurityException) {
                throw IOException("لا صلاحية على مجلد المزامنة: ${e.message}", e)
            }
        }

    /**
     * يكتب في `اسم.part` ثم يعيد التسمية، ليظهر الملف للأجهزة الأخرى كاملاً أو لا يظهر.
     * يعيد null إن لم يدعم المزوّد إعادة التسمية (يُنظَّف المؤقت ويُكتب مباشرة).
     */
    private fun uploadViaTempFile(
        parent: Uri,
        fileName: String,
        content: ByteArray,
    ): String? {
        val temp =
            DocumentsContract.createDocument(resolver, parent, BINARY_MIME, fileName + PART_SUFFIX)
                ?: return null
        var writeCompleted = false
        try {
            writeAll(temp, content)
            writeCompleted = true
        } finally {
            if (!writeCompleted) deleteQuietly(temp)
        }
        val renamed =
            try {
                DocumentsContract.renameDocument(resolver, temp, fileName)
            } catch (e: IllegalArgumentException) {
                AppLog.w("SafSyncTransport", "Provider does not support rename: ${e.javaClass.simpleName}")
                null
            } catch (e: IllegalStateException) {
                AppLog.w("SafSyncTransport", "Provider rename failed: ${e.javaClass.simpleName}")
                null
            } catch (e: SecurityException) {
                AppLog.w("SafSyncTransport", "Provider rename denied: ${e.javaClass.simpleName}")
                null
            }
        if (renamed == null) {
            deleteQuietly(temp)
            return null
        }
        if (displayName(renamed) != fileName) {
            deleteQuietly(renamed)
            return null
        }
        return DocumentsContract.getDocumentId(renamed)
    }

    private fun uploadDirect(
        parent: Uri,
        fileName: String,
        content: ByteArray,
    ): String {
        val doc =
            DocumentsContract.createDocument(resolver, parent, BINARY_MIME, fileName)
                ?: throw IOException("تعذّر إنشاء الملف في مجلد المزامنة")
        var writeCompleted = false
        try {
            writeAll(doc, content)
            writeCompleted = true
        } finally {
            if (!writeCompleted) deleteQuietly(doc)
        }
        if (displayName(doc) != fileName) {
            deleteQuietly(doc)
            throw IOException("غيّر المزوّد اسم الملف المرفوع")
        }
        return DocumentsContract.getDocumentId(doc)
    }

    private fun writeAll(
        doc: Uri,
        content: ByteArray,
    ) {
        val out = resolver.openOutputStream(doc, "wt") ?: throw IOException("تعذّر فتح الملف للكتابة")
        out.use {
            it.write(content)
            it.flush()
        }
    }

    private fun displayName(doc: Uri): String? =
        try {
            resolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
            }
        } catch (_: SecurityException) {
            AppLog.w("SafSyncTransport", "Document display-name query denied")
            null
        } catch (_: IllegalArgumentException) {
            AppLog.w("SafSyncTransport", "Document display-name query rejected")
            null
        } catch (_: IllegalStateException) {
            AppLog.w("SafSyncTransport", "Document display-name query unavailable")
            null
        }

    private fun deleteQuietly(doc: Uri) {
        try {
            DocumentsContract.deleteDocument(resolver, doc)
        } catch (e: SecurityException) {
            AppLog.w("SafSyncTransport", "Temporary document cleanup denied: ${e.javaClass.simpleName}")
        } catch (_: IllegalArgumentException) {
            AppLog.w("SafSyncTransport", "Temporary document cleanup rejected")
        } catch (_: IllegalStateException) {
            AppLog.w("SafSyncTransport", "Temporary document cleanup unavailable")
        }
    }

    override suspend fun downloadFile(fileId: String): Pair<ByteArray, Long?>? =
        withContext(AppDispatchers.io) {
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree(), fileId)
            try {
                val stream = resolver.openInputStream(uri) ?: return@withContext null
                Pair(stream.use { it.readBytes() }, null)
            } catch (_: FileNotFoundException) {
                null
            } catch (e: SecurityException) {
                throw IOException("لا صلاحية على مجلد المزامنة: ${e.message}", e)
            }
        }

    override suspend fun deleteFile(fileId: String): Boolean =
        withContext(AppDispatchers.io) {
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree(), fileId)
            try {
                DocumentsContract.deleteDocument(resolver, uri)
            } catch (_: FileNotFoundException) {
                false
            } catch (e: SecurityException) {
                throw IOException("لا صلاحية على مجلد المزامنة: ${e.message}", e)
            }
        }
}
