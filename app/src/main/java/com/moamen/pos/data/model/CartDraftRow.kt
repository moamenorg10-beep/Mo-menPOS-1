// مسودة السلة المحفوظة في القاعدة (المرحلة 13 من خطة المطبخ والطاولات).
package com.moamen.pos.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * مسودة السلة الحالية (الطلب اللي لسه ما اتدفعش ولا اتعلّق)، صف واحد ثابت ([SINGLE_ID]) لكل جهاز.
 * [payload] هو ناتج `CartDrafts.encode` (JSON بنسخته الخاصة `v`)، فالتحقق من المنتجات والأحجام بيتم وقت الاسترجاع
 * في `CartDrafts.toCartItems`. الجدول محلي (`LOCAL_ONLY`) وخارج النسخة الاحتياطية، والاستعادة وتهيئة المصنع بيمسحوه.
 */
@Entity(tableName = "cart_drafts")
data class CartDraftRow(
    @PrimaryKey
    val id: Int = SINGLE_ID,
    val payload: String,
    val savedAt: Long,
) {
    companion object {
        const val SINGLE_ID = 1
    }
}
