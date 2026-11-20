package com.moamen.pos.sync

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import kotlinx.coroutines.withContext

private const val FOLDER_UNREACHABLE_MESSAGE = "تعذّر الوصول إلى مجلد المزامنة"

/**
 * «مصدر الصلاحية» لمجلد المزامنة المختار. يُستعمل مكان [GoogleDriveTokenSource] ليبقى كل منطق
 * الربط والانقطاع و«يلزم الربط من جديد» كما هو: الهوية المخزّنة ([DriveAuthStore.linkedEmail])
 * صارت عنوان المجلد (tree URI) بدل الإيميل، و[DriveTokenResult.Token] يعني أن المجلد متاح.
 */
class FolderTokenSource(
    private val context: Context,
) : DriveTokenSource {
    override suspend fun fetch(accountEmail: String): DriveTokenResult =
        withContext(AppDispatchers.io) {
            val tree =
                try {
                    accountEmail.toUri()
                } catch (e: IllegalArgumentException) {
                    AppLog.w("FolderTokenSource", "Invalid selected folder URI: ${e.javaClass.simpleName}")
                    return@withContext DriveTokenResult.Invalid("عنوان المجلد غير صالح")
                }

            val hasGrant =
                context.contentResolver.persistedUriPermissions.any {
                    it.uri == tree && it.isReadPermission && it.isWritePermission
                }
            if (!hasGrant) return@withContext DriveTokenResult.Invalid("سُحبت صلاحية الوصول إلى المجلد")

            try {
                val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                val cursor =
                    context.contentResolver.query(
                        root,
                        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                        null,
                        null,
                        null,
                    )
                val ok = cursor?.use { it.moveToFirst() } == true
                // مزوّد لم يستجب (غير متصل) ليس سبباً لطلب الربط من جديد: خطأ عابر
                if (ok) DriveTokenResult.Token("folder") else DriveTokenResult.Transient(FOLDER_UNREACHABLE_MESSAGE)
            } catch (e: SecurityException) {
                DriveTokenResult.Invalid("لا صلاحية على المجلد")
            } catch (e: java.io.IOException) {
                DriveTokenResult.Transient(e.message ?: FOLDER_UNREACHABLE_MESSAGE)
            } catch (e: IllegalStateException) {
                DriveTokenResult.Transient(e.message ?: FOLDER_UNREACHABLE_MESSAGE)
            }
        }
}

/** أدوات مجلد المزامنة للواجهة. */
object DriveFolder {
    /** اسم المجلد كما يعرضه المزوّد، أو آخر جزء من العنوان إن تعذّر. يستدعى خارج الخيط الرئيسي. */
    fun displayName(
        context: Context,
        tree: Uri,
    ): String {
        val fromProvider =
            try {
                val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                context.contentResolver
                    .query(
                        root,
                        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null }
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        return fromProvider?.takeIf { it.isNotBlank() } ?: (tree.lastPathSegment ?: "مجلد Drive")
    }
}
