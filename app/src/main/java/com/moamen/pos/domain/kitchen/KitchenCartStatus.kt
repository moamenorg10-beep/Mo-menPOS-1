package com.moamen.pos.domain.kitchen

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.KitchenItemStatus

/** تغيير حالة التحضير لأسطر السلة المرسلة (خطة الطاولات، المرحلة 6). دوال نقيّة على قائمة السلة. */
object KitchenCartStatus {
    /**
     * يغيّر حالة السطر المرسل (غير الملغي) [ref] إلى [status]، وبيضبط وقت الجاهزية ([now] لو جاهز، وإلا null).
     * يرجّع null لو مفيش سطر مرسل بالمواصفات دي.
     */
    fun setStatus(
        cart: List<CartItem>,
        ref: KitchenLineRef,
        status: String,
        now: Long,
    ): List<CartItem>? {
        val target = KitchenBatches.findSent(cart, ref.productId, ref.variantId, ref.batch) ?: return null
        val readyAt = if (status == KitchenItemStatus.READY) now else null
        return cart.map { if (it === target) it.copy(kitchenStatus = status, kitchenReadyAt = readyAt) else it }
    }

    /** يعلّم كل الأسطر المرسلة (غير الملغية وغير الجاهزة) جاهزة بوقت [now]. */
    fun setAllReady(
        cart: List<CartItem>,
        now: Long,
    ): List<CartItem> =
        cart.map { line ->
            if (line.isSent && !line.isCancelled && line.kitchenStatus != KitchenItemStatus.READY) {
                line.copy(kitchenStatus = KitchenItemStatus.READY, kitchenReadyAt = now)
            } else {
                line
            }
        }
}
