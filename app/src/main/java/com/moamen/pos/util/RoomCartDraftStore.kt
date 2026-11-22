package com.moamen.pos.util

import android.database.sqlite.SQLiteException
import com.moamen.pos.data.model.CartDraftRow
import com.moamen.pos.data.repository.PosRepository

/**
 * مسودة السلة في جدول `cart_drafts` (صف واحد، المحتوى JSON من [CartDrafts.encode]). خاص بالجهاز: خارج النسخة
 * الاحتياطية والمزامنة، والاستعادة وتهيئة المصنع بيمسحوه. أي فشل في القاعدة بيتسجّل في اللوج ومش بيوقّف الشغل.
 */
class RoomCartDraftStore(
    private val repository: PosRepository,
) : CartDraftStore {
    override suspend fun load(): CartDraft? =
        try {
            CartDrafts.decode(repository.loadCartDraftRow()?.payload)
        } catch (e: SQLiteException) {
            AppLog.w(TAG, "Could not read cart draft: ${e.javaClass.simpleName}")
            null
        }

    override suspend fun save(draft: CartDraft) {
        try {
            repository.saveCartDraftRow(CartDraftRow(payload = CartDrafts.encode(draft), savedAt = draft.savedAt))
        } catch (e: SQLiteException) {
            AppLog.w(TAG, "Could not save cart draft: ${e.javaClass.simpleName}")
        }
    }

    override suspend fun clear() {
        try {
            repository.clearCartDraftRow()
        } catch (e: SQLiteException) {
            AppLog.w(TAG, "Could not clear cart draft: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "CartDraft"
    }
}
