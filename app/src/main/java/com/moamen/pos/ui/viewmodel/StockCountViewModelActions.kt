package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.CountScan
import com.moamen.pos.domain.permission.ActionPermission
import kotlinx.coroutines.launch

fun StockCountViewModel.open(id: Long?) {
    openCountIdState.value = id
}

fun StockCountViewModel.create(
    countDate: Long,
    note: String,
) {
    if (!canCount()) return emit(CountEvent.Denied)
    viewModelScope.launch {
        openCountIdState.value = repository.create(countDate, note, sessionState.currentUser.value?.id)
    }
}

fun StockCountViewModel.scan(
    code: String,
    onDone: (CountEvent) -> Unit = {},
) {
    val id = openCountIdState.value ?: return
    if (!canCount()) {
        emit(CountEvent.Denied)
        onDone(CountEvent.Denied)
        return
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

fun StockCountViewModel.setCounted(
    itemId: Long,
    actual: Long?,
) {
    val id = openCountIdState.value ?: return
    if (!canCount()) return emit(CountEvent.Denied)
    viewModelScope.launch { repository.setCounted(id, itemId, actual) }
}

fun StockCountViewModel.removeLine(itemId: Long) {
    val id = openCountIdState.value ?: return
    if (!canCount()) return emit(CountEvent.Denied)
    viewModelScope.launch { repository.removeLine(id, itemId) }
}

fun StockCountViewModel.addItem(itemId: Long) {
    val id = openCountIdState.value ?: return
    if (!canCount()) return emit(CountEvent.Denied)
    viewModelScope.launch { itemsRepository.addItem(id, itemId) }
}

fun StockCountViewModel.addAllItems() {
    val id = openCountIdState.value ?: return
    if (!canCount()) return emit(CountEvent.Denied)
    viewModelScope.launch { emit(CountEvent.AllAdded(itemsRepository.addAllItems(id))) }
}

suspend fun StockCountViewModel.search(query: String): List<StockItem> = itemsRepository.searchItems(query)

fun StockCountViewModel.approve() {
    val id = openCountIdState.value ?: return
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
