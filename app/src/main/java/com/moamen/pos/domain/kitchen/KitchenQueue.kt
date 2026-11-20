package com.moamen.pos.domain.kitchen

/** ترتيب الطلبات وتقسيمها لتبويبات «قيد التحضير» و«جاهز» على شاشة التحضير (خطة الطاولات، المرحلة 6). دوال نقيّة. */
object KitchenQueue {
    /** الطلب الجاهز بيفضل ظاهر في تبويب «جاهز» ساعتين من آخر صنف جهز. */
    const val READY_VISIBLE_MILLIS = 2L * 60L * 60L * 1000L

    /** آخر لحظة جهز فيها صنف في الطلب. */
    fun lastReadyAt(ticket: KitchenTicket): Long? = KitchenDisplayRules.activeLines(ticket).mapNotNull { it.readyAt }.maxOrNull()

    /** طلبات المطبخ المفتوحة، الأقدم أول. */
    fun queue(tickets: List<KitchenTicket>): List<KitchenTicket> =
        tickets
            .filter { KitchenDisplayRules.isInQueue(it) }
            .sortedWith(
                compareBy<KitchenTicket>(
                    { KitchenTimer.startedAt(it) ?: Long.MAX_VALUE },
                    { it.key.source.ordinal },
                    { it.key.id },
                ),
            )

    /** الطلبات اللي جهزت كلها في آخر [READY_VISIBLE_MILLIS]، الأحدث أول. */
    fun recentlyReady(
        tickets: List<KitchenTicket>,
        now: Long,
    ): List<KitchenTicket> =
        tickets
            .filter { KitchenDisplayRules.isFullyReady(it) && (lastReadyAt(it) ?: 0L) >= now - READY_VISIBLE_MILLIS }
            .sortedByDescending { lastReadyAt(it) ?: 0L }

    /** ترتيب أسطر الطلب للعرض: المفتوحة بترتيب البدء، وبعدها الجاهزة، وفي الآخر الملغية. */
    fun displayOrder(ticket: KitchenTicket): List<KitchenLine> =
        KitchenTimer.startOrder(ticket) +
            KitchenDisplayRules.activeLines(ticket).filter { it.isReady } +
            ticket.lines.filter { it.cancelled }

    /** معرّفات الأصناف المفتوحة في كل الطلبات، علشان الشاشة تعرف إن صنف جديد وصل وتنبّه بصوت. */
    fun openLineIds(tickets: List<KitchenTicket>): Set<String> =
        tickets
            .flatMap { ticket ->
                val owner = "${ticket.key.source}:${ticket.key.id}"
                KitchenDisplayRules.openLines(ticket).map { "$owner:${it.productId}:${it.variantId}:${it.batch}" }
            }.toSet()
}
