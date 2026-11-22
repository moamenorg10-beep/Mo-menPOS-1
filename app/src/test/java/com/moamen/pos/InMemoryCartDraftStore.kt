package com.moamen.pos

import com.moamen.pos.util.CartDraft
import com.moamen.pos.util.CartDraftStore

/** مخزن مسودة في الذاكرة للاختبارات: نفس عقد [CartDraftStore] من غير قاعدة ولا ملفات. */
class InMemoryCartDraftStore : CartDraftStore {
    private var draft: CartDraft? = null

    override suspend fun load(): CartDraft? = draft

    override suspend fun save(draft: CartDraft) {
        this.draft = draft
    }

    override suspend fun clear() {
        draft = null
    }
}
