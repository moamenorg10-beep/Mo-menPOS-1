package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.CountScan
import com.moamen.pos.data.repository.StockCountRepository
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
    private val repository: StockCountRepository,
    private val sessionState: SessionState = SessionState(),
    settingsState: SettingsState? = null,
) : ViewModel() {
    private val permissions = sessionState.gate { settingsState?.appSettings?.value?.enableActionPermissions == true }
    private val _events = MutableSharedFlow<CountEvent>(extraBufferCapacity = EVENT_BUFFER)
    val events: SharedFlow<CountEvent> = _events.asSharedFlow()

    private val refresh = MutableStateFlow(0)
    private val _openCountId = MutableStateFlow<Long?>(null)
    val openCountId: StateFlow<Long?> = _openCountId

    val counts: StateFlow<List<StockCount>> =
        repository.counts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), emptyList())

    val openCount: StateFlow<StockCount?> =
        combine(_openCountId, counts) { id, all -> all.firstOrNull { it.id == id } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), null)

    val lines: StateFlow<List<StockCountLine>> =
        _openCountId
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.lines(id) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), emptyList())

    /** المتوقع لكل صنف، يُحدَّث عند تغيّر الأسطر أو الحالة. */
    val expected: StateFlow<Map<Long, Long>> =
        combine(_openCountId, lines, openCount, refresh) { id, _, _, _ -> id }
            .flatMapLatest { id -> kotlinx.coroutines.flow.flow { emit(if (id == null) emptyMap() else repository.expectedFor(id)) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), emptyMap())

    fun canCount(): Boolean = permissions.has(Permission.INVENTORY)

    fun canApprove(): Boolean = permissions.has(Permission.INVENTORY) && permissions.can(ActionPermission.STOCK_ADJUST)

    fun canViewCost(): Boolean = permissions.can(ActionPermission.COST_VIEW)

    fun open(id: Long?) {
        _openCountId.value = id
    }

    fun create(
        countDate: Long,
        note: String,
    ) {
        if (!canCount()) return emit(CountEvent.Denied)
        viewModelScope.launch {
            _openCountId.value = repository.create(countDate, note, sessionState.currentUser.value?.id)
        }
    }

    /** يعدّ باركوداً؛ [onDone] تُستدعى بنتيجته (للماسح المفتوح الذي يعرض الرسالة بنفسه). */
    fun scan(
        code: String,
        onDone: (CountEvent) -> Unit = {},
    ) {
        val id = _openCountId.value ?: return
        if (!canCount()) {
            emit(CountEvent.Denied)
            return onDone(CountEvent.Denied)
        }
        viewModelScope.launch {
            val event =
                when (val result = repository.scan(id, code)) {
                    is CountScan.Added -> CountEvent.Scanned(result.item, result.added, result.total)
                    CountScan.NotFound, CountScan.NotDraft -> CountEvent.NotFound
                }
            emit(event)
            onDone(event)
        }
    }

    fun setCounted(
        itemId: Long,
        actual: Long?,
    ) {
        val id = _openCountId.value ?: return
        if (!canCount()) return emit(CountEvent.Denied)
        viewModelScope.launch { repository.setCounted(id, itemId, actual) }
    }

    fun removeLine(itemId: Long) {
        val id = _openCountId.value ?: return
        if (!canCount()) return emit(CountEvent.Denied)
        viewModelScope.launch { repository.removeLine(id, itemId) }
    }

    fun addItem(itemId: Long) {
        val id = _openCountId.value ?: return
        if (!canCount()) return emit(CountEvent.Denied)
        viewModelScope.launch { repository.addItem(id, itemId) }
    }

    fun addAllItems() {
        val id = _openCountId.value ?: return
        if (!canCount()) return emit(CountEvent.Denied)
        viewModelScope.launch { emit(CountEvent.AllAdded(repository.addAllItems(id))) }
    }

    fun updateNote(note: String) {
        val id = _openCountId.value ?: return
        viewModelScope.launch { repository.updateNote(id, note) }
    }

    suspend fun search(query: String): List<StockItem> = repository.searchItems(query)

    fun approve() {
        val id = _openCountId.value ?: return
        if (!permissions.has(Permission.INVENTORY) || !permissions.authorize(ActionPermission.STOCK_ADJUST)) {
            return emit(CountEvent.Denied)
        }
        viewModelScope.launch {
            when (val result = repository.approve(id, sessionState.currentUser.value?.id)) {
                is CountApproval.Approved -> emit(CountEvent.Approved(result.adjusted))
                else -> emit(CountEvent.Blocked(result))
            }
            refresh.value++
        }
    }

    fun deleteDraft(id: Long) {
        if (!canCount()) return emit(CountEvent.Denied)
        viewModelScope.launch {
            if (repository.deleteDraft(id) && _openCountId.value == id) _openCountId.value = null
        }
    }

    private fun emit(event: CountEvent) {
        _events.tryEmit(event)
    }

    private companion object {
        const val EVENT_BUFFER = 8
    }
}
