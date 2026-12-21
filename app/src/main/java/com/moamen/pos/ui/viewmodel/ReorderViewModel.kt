package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.ReorderGroup
import com.moamen.pos.data.repository.StockCountReportingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** تقرير إعادة الطلب (المرحلة 5ب): يُحمَّل عند الفتح. */
class ReorderViewModel(
    private val reportingRepository: StockCountReportingRepository,
    sessionState: SessionState = SessionState(),
    settingsState: SettingsState? = null,
) : ViewModel() {
    private val permissions = sessionState.gate { settingsState?.appSettings?.value?.enableActionPermissions == true }
    private val _groups = MutableStateFlow<List<ReorderGroup>>(emptyList())
    val groups: StateFlow<List<ReorderGroup>> = _groups

    private val _suppliers = MutableStateFlow<List<Supplier>>(emptyList())
    val suppliers: StateFlow<List<Supplier>> = _suppliers

    /** قائمة الموردين لاختيار مورد الصنف في نافذة حد التنبيه. */
    fun loadSuppliers() {
        viewModelScope.launch { _suppliers.value = reportingRepository.activeSuppliers() }
    }

    fun load() {
        if (!permissions.has(Permission.INVENTORY)) {
            _groups.value = emptyList()
            return
        }
        viewModelScope.launch { _groups.value = reportingRepository.reorderGroups() }
    }
}
