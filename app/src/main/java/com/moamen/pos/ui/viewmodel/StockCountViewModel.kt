package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.CountScan
import com.moamen.pos.data.repository.StockCountRepository
import com.moamen.pos.data.repository.StockCountReportingRepository
import com.moamen.pos.data.repository.StockCountItemsRepository
import com.moamen.pos.domain.permission.ActionPermission
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

/** ما يُعرض للمستخدم بعد كل عملية. النصوص تُبنى في الشاشة من strings.xml. */
sealed class CountEvent {
    data class Scanned(
        val item: StockItem,
        val added: Long,
        val total: Long,
    ) : CountEvent()

    data object NotFound : CountEvent()

    data object Denied : CountEvent()

    data class Approved(
        val adjusted: Int,
    ) : CountEvent()

    data class Blocked(
        val reason: CountApproval,
    ) : CountEvent()

    data class AllAdded(
        val count: Int,
    ) : CountEvent()
}

/**
 * مستندات الجرد: إنشاء مسودة بتاريخ، مسح متكرر للباركود، تعديل الكميات، واعتماد ينتج تسويات.
 * الصلاحيات تُفحص هنا: `INVENTORY` للعد، و`STOCK_ADJUST` للاعتماد (المرحلة 2 من الخطة).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StockCountViewModel(
    internal val repository: StockCountRepository,
    internal val reportingRepository: StockCountReportingRepository,
    internal val itemsRepository: StockCountItemsRepository,
    internal val sessionState: SessionState = SessionState(),
    settingsState: SettingsState? = null,
) : ViewModel() {
    internal val permissions = sessionState.gate { settingsState?.appSettings?.value?.enableActionPermissions == true }
    private val _events = MutableSharedFlow<CountEvent>(extraBufferCapacity = EVENT_BUFFER)
    val events: SharedFlow<CountEvent> = _events.asSharedFlow()

    internal val refresh = MutableStateFlow(0)
    internal val openCountIdState = MutableStateFlow<Long?>(null)
    val openCountId: StateFlow<Long?> = openCountIdState

    val counts: StateFlow<List<StockCount>> =
        repository.counts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), emptyList())

    val openCount: StateFlow<StockCount?> =
        combine(openCountIdState, counts) { id, all -> all.firstOrNull { it.id == id } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), null)

    val lines: StateFlow<List<StockCountLine>> =
        openCountIdState
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.lines(id) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), emptyList())

    /** المتوقع لكل صنف، يُحدَّث عند تغيّر الأسطر أو الحالة. */
    val expected: StateFlow<Map<Long, Long>> =
        combine(openCountIdState, lines, openCount, refresh) { id, _, _, _ -> id }
            .flatMapLatest {
                id -> kotlinx.coroutines.flow.flow { emit(if (id == null) emptyMap() else reportingRepository.expectedFor(id)) }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), emptyMap())

    fun canCount(): Boolean = permissions.has(Permission.INVENTORY)

    fun canApprove(): Boolean = permissions.has(Permission.INVENTORY) && permissions.can(ActionPermission.STOCK_ADJUST)

    fun canViewCost(): Boolean = permissions.can(ActionPermission.COST_VIEW)

    internal fun emit(event: CountEvent) {
        _events.tryEmit(event)
    }

    private companion object {
        const val EVENT_BUFFER = 8
    }
}
