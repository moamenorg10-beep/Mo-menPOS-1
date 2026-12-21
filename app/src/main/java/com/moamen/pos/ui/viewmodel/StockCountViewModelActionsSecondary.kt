package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

fun StockCountViewModel.updateNote(note: String) {
    val id = openCountIdState.value ?: return
    viewModelScope.launch { repository.updateNote(id, note) }
}

fun StockCountViewModel.deleteDraft(id: Long) {
    if (!canCount()) return emit(CountEvent.Denied)
    viewModelScope.launch {
        if (repository.deleteDraft(id) && openCountIdState.value == id) openCountIdState.value = null
    }
}
