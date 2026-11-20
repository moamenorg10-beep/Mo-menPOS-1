package com.moamen.pos.ui.viewmodel

import com.moamen.pos.domain.kitchen.KitchenTicket
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * قناة تنبيه الكاشير لما طلب يجهز في شاشة التحضير (خطة الطاولات، المرحلة 6). Singleton في Koin، علشان البانر
 * العام في `MainActivity` يسمع من أي شاشة. التنبيه على نفس الجهاز بس (حالة المطبخ ما بتتزامنش بين الأجهزة).
 */
class KitchenReadyNotifier {
    private val _events =
        MutableSharedFlow<KitchenTicket>(extraBufferCapacity = EVENT_BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** الطلبات اللي جهزت كلها لحظة ما حصل ده. */
    val events: SharedFlow<KitchenTicket> = _events.asSharedFlow()

    fun announce(ticket: KitchenTicket) {
        _events.tryEmit(ticket)
    }

    private companion object {
        const val EVENT_BUFFER = 8
    }
}
