package com.moamen.pos.util

import android.content.Context
import android.util.AtomicFile
import java.io.File

/**
 * مكان حفظ مسودة السلة. الإنتاج: [RoomCartDraftStore] (جدول `cart_drafts` في القاعدة). الاختبارات: تنفيذ في الذاكرة.
 */
interface CartDraftStore {
    /** المسودة المحفوظة، أو null لو مفيش أو المحتوى تالف. */
    suspend fun load(): CartDraft?

    /** بيكتب [draft]؛ فشل الكتابة بيتسجّل في اللوج ومش بيوقّف الشغل. */
    suspend fun save(draft: CartDraft)

    suspend fun clear()

    companion object {
        /** ملف المسودة القديم (قبل النقل للقاعدة)، بيتمسح مرة واحدة عند أول تشغيل. */
        const val LEGACY_FILE_NAME = "cart_draft.json"

        /** مسح ملف المسودة القديم وملفاته المؤقتة (من غير coroutine). */
        fun deleteLegacyFile(context: Context) {
            AtomicFile(File(context.filesDir, LEGACY_FILE_NAME)).delete()
        }
    }
}
