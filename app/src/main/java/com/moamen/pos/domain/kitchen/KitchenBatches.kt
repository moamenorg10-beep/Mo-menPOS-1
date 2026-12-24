package com.moamen.pos.domain.kitchen

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.KitchenItemStatus

/**
 * منطق الإرسال للمطبخ بدفعات (خطة الطاولات، المرحلة 5). دوال نقيّة على قائمة السلة، من غير Context ولا قاعدة.
 *
 * النموذج: **سطر السلة = صف في الطلب**. السطر اللي لسه ما اتبعتش ([CartItem.kitchenBatch] = 0) هو «المعلّق»،
 * وبيتبعت في الدفعة الجاية. بعد الإرسال السطر بيتقفل (الكمية والإضافات والخصم ما بتتعدّلش)، وأي زيادة على نفس
 * الصنف بتبقى سطر جديد معلّق، فالمطبخ يستلم الإضافة بس. الإلغاء بعد الإرسال بيعلّم السطر ملغي ([cancelSent])
 * وبيفضل ظاهر، وما بيتحسبش في الإجمالي.
 *
 * نفس الصنف والحجم ممكن يبقى في أكتر من سطر معلّق، فالسطر بيتحدد بـ[CartItem.lineId] بس.
 */
object KitchenBatches {
    /** السطر ده ينفع يتبعت: ما اتبعتش ولا اتلغى وكميته موجبة. */
    fun isPending(item: CartItem): Boolean = !item.isSent && !item.isCancelled && item.quantity > 0L

    /** الأسطر اللي لسه ما اتبعتتش للمطبخ. */
    fun pending(cart: List<CartItem>): List<CartItem> = cart.filter { isPending(it) }

    fun hasPending(cart: List<CartItem>): Boolean = cart.any { isPending(it) }

    /** رقم آخر دفعة اتبعتت (صفر لو مفيش). */
    fun lastBatch(cart: List<CartItem>): Int = cart.maxOfOrNull { it.kitchenBatch } ?: 0

    /** رقم الدفعة الجاية. */
    fun nextBatch(cart: List<CartItem>): Int = lastBatch(cart) + 1

    /** الدفعة دي إضافة على طلب اتبعت قبل كده (من التانية وطالع). */
    fun isAddition(batch: Int): Boolean = batch > 1

    /** فيه أسطر اتبعتت للمطبخ وما اتلغتش (يعني المطبخ شغّال عليها). */
    fun hasActiveSent(cart: List<CartItem>): Boolean = cart.any { it.isSent && !it.isCancelled }

    /** الأسطر اللي بتدخل في الفاتورة: من غير الملغي. */
    fun activeLines(cart: List<CartItem>): List<CartItem> = cart.filterNot { it.isCancelled }

    /**
     * يختم الأسطر المعلّقة بدفعة [batch] ووقت [now] (حالتها «جديد»). لو [only] اتحددت، بيتختم المعلّق اللي
     * بيطابق واحد منها بس (نفس السطر والكمية)، علشان زيادة حصلت وقت الطباعة ما تتحسبش اتبعتت.
     */
    fun stampPending(
        cart: List<CartItem>,
        batch: Int,
        now: Long,
        only: List<CartItem>? = null,
    ): List<CartItem> =
        cart.map { line ->
            if (isPending(line) && (only == null || only.any { sameLine(it, line) })) {
                line.copy(
                    kitchenBatch = batch,
                    kitchenStatus = KitchenItemStatus.NEW,
                    kitchenSentAt = now,
                    kitchenReadyAt = null,
                )
            } else {
                line
            }
        }

    /**
     * يعلّم السطر المرسل [lineId] ملغي بوقت [now]، أو يرجّع null لو مفيش سطر مرسل غير ملغي بالهوية دي.
     * السطر بيفضل في القائمة.
     */
    fun cancelSent(
        cart: List<CartItem>,
        lineId: String,
        now: Long,
    ): List<CartItem>? {
        val index = cart.indexOfFirst { matchesSent(it, lineId) }
        if (index < 0) return null
        return cart.toMutableList().also { it[index] = it[index].copy(kitchenCancelledAt = now) }
    }

    /** السطر المرسل (غير الملغي) بالهوية دي، أو null. */
    fun findSent(
        cart: List<CartItem>,
        lineId: String,
    ): CartItem? = cart.firstOrNull { matchesSent(it, lineId) }

    private fun matchesSent(
        item: CartItem,
        lineId: String,
    ): Boolean = item.isSent && !item.isCancelled && item.lineId == lineId

    private fun sameLine(
        a: CartItem,
        b: CartItem,
    ): Boolean = a.lineId == b.lineId && a.quantity == b.quantity
}
