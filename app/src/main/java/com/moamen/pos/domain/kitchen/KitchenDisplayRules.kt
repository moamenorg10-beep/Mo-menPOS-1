package com.moamen.pos.domain.kitchen

import com.moamen.pos.data.model.KitchenItemStatus

/**
 * حالة الأسطر والطلبات على شاشة التحضير (خطة الطاولات، المرحلة 6). دوال نقيّة على [KitchenTicket]، من غير Context ولا قاعدة.
 * التوقيت في [KitchenTimer] والترتيب والتبويبات في [KitchenQueue].
 */
object KitchenDisplayRules {
    /** الأصناف اللي ما اتلغتش. */
    fun activeLines(ticket: KitchenTicket): List<KitchenLine> = ticket.lines.filterNot { it.cancelled }

    /** الأصناف اللي المطبخ لسه شغّال عليها: مش ملغية ومش جاهزة. */
    fun openLines(ticket: KitchenTicket): List<KitchenLine> = ticket.lines.filter { !it.cancelled && !it.isReady }

    /** الطلب لسه عند المطبخ (فيه صنف مفتوح). */
    fun isInQueue(ticket: KitchenTicket): Boolean = openLines(ticket).isNotEmpty()

    /** كل أصناف الطلب جاهزة (وفيه صنف واحد على الأقل مش ملغي). */
    fun isFullyReady(ticket: KitchenTicket): Boolean {
        val active = activeLines(ticket)
        return active.isNotEmpty() && active.all { it.isReady }
    }

    /** الحالة اللي بعد [current] لما الشيف يدوس الزر الرئيسي: جديد ← قيد التحضير ← جاهز. null = جاهز بالفعل. */
    fun nextStatus(current: String): String? =
        when (current) {
            KitchenItemStatus.NEW -> KitchenItemStatus.PREPARING
            KitchenItemStatus.PREPARING -> KitchenItemStatus.READY
            else -> null
        }

    /** نسخة من [ticket] بعد تغيير حالة السطر [ref] (لحساب «الطلب كله جهز» قبل التنبيه). */
    fun withStatus(
        ticket: KitchenTicket,
        ref: KitchenLineRef,
        status: String,
        now: Long,
    ): KitchenTicket =
        ticket.copy(
            lines =
                ticket.lines.map { line ->
                    if (line.ref == ref && !line.cancelled) line.withStatus(status, now) else line
                },
        )

    /** نسخة من [ticket] بعد ما كل الأصناف غير الملغية بقت جاهزة. */
    fun withAllReady(
        ticket: KitchenTicket,
        now: Long,
    ): KitchenTicket = ticket.copy(lines = ticket.lines.map { if (it.cancelled) it else it.withStatus(KitchenItemStatus.READY, now) })

    private fun KitchenLine.withStatus(
        status: String,
        now: Long,
    ): KitchenLine {
        if (status == this.status) return this
        return copy(status = status, readyAt = if (status == KitchenItemStatus.READY) now else null)
    }
}
