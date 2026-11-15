package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * نافذة الطلبات المحمَّلة في الذاكرة (المرحلة 4.1). بدل تحميل كل الطلبات منذ أول يوم، تُحمَّل:
 *  - آخر [DEFAULT_DAYS] يوماً، و
 *  - الوردية المفتوحة كاملة (حتى لو بدأت قبل ذلك)، و
 *  - ما تطلبه الشاشات صراحةً عبر [request] (مثل فلتر «الكل» أو بحث في فواتير قديمة).
 * يُؤخذ أقدم تاريخ بين هذه الطلبات. وعند انصراف الشاشة تسحب طلبها (`request(owner, null)`) فتعود النافذة للحجم الافتراضي.
 *
 * التصدير والنسخ الاحتياطي لا يقرآن من هذه النافذة أبداً: يقرآن القاعدة كاملة بـ `*Sync`.
 */
internal class OrdersWindow(
    scope: CoroutineScope,
    repository: PosRepository,
    activeShift: Flow<Shift?>,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val requests = MutableStateFlow<Map<String, Long>>(emptyMap())

    @OptIn(ExperimentalCoroutinesApi::class)
    val orders: StateFlow<List<Order>> =
        combine(requests, activeShift) { asked, shift ->
            (asked.values + listOfNotNull(now() - DEFAULT_DAYS * DAY_MILLIS, shift?.startTime)).min()
        }.distinctUntilChanged()
            .flatMapLatest { fromMillis -> repository.ordersFrom(fromMillis) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    /** عدد كل الطلبات في القاعدة (استعلام COUNT، لا تحميل للصفوف). */
    val count: StateFlow<Int> = repository.ordersCount.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    /** يطلب [owner] طلبات من [fromMillis] فصاعداً (0 = كل التاريخ). `null` يسحب الطلب. */
    fun request(
        owner: String,
        fromMillis: Long?,
    ) {
        requests.update { current -> if (fromMillis == null) current - owner else current + (owner to fromMillis) }
    }

    companion object {
        const val DEFAULT_DAYS = 90L
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
