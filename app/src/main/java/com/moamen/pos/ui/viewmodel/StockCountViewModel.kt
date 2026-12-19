package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountApproval
import com.moamen.pos.data.model.StockCountRow
import com.moamen.pos.data.repository.StockCountRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * مستندات الجرد (المرحلة 5أ): قائمة المستندات، ومستند مفتوح بأسطره، وتسجيل المعدود، والاعتماد والإلغاء.
 * كلها لصاحب صلاحية المخزون فقط؛ والاعتماد يولّد تسويات `ADJUSTMENT` في دفتر الحركات داخل معاملة واحدة.
 */
class StockCountViewModel(
    application: Application,
    private val repository: StockCountRepository,
    private val sessionState: SessionState,
) : AndroidViewModel(application) {
    private val permissions = PermissionGate { sessionState.currentUser.value }

    val counts: StateFlow<List<StockCount>> =
        repository.counts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** هل يملك المستخدم الحالي صلاحية إنشاء الجرد واعتماده. */
    val canManage: Boolean get() = permissions.has(Permission.INVENTORY)

    fun rows(countId: Long): Flow<List<StockCountRow>> = repository.rows(countId)

    /** ينشئ مستنداً بتاريخ الجرد [countDate] (الآن افتراضياً)؛ يعيد رقمه أو null إن لم تكن الصلاحية. */
    fun create(
        note: String,
        countDate: Long = System.currentTimeMillis(),
        onDone: (Long?) -> Unit,
    ) {
        if (!canManage) {
            onDone(null)
            return
        }
        viewModelScope.launch { onDone(repository.create(countDate, note, sessionState.currentUser.value?.id)) }
    }

    /** يسجّل المعدود من نص المستخدم: فارغ = مسح القيمة، ورقم غير سالب = كمية بالميلي؛ غير ذلك لا يُحفظ (false). */
    fun setCounted(
        lineId: Long,
        text: String,
        onDone: (Boolean) -> Unit,
    ) {
        val trimmed = text.trim()
        val qty = if (trimmed.isEmpty()) null else Money.parseDouble(trimmed)?.takeIf { it.isFinite() && it >= 0.0 }?.let(Qty::fromDouble)
        if (!canManage || (trimmed.isNotEmpty() && qty == null)) {
            onDone(false)
            return
        }
        viewModelScope.launch { onDone(repository.setCounted(lineId, qty)) }
    }

    fun approve(
        countId: Long,
        onDone: (StockCountApproval?) -> Unit,
    ) {
        if (!canManage) {
            onDone(null)
            return
        }
        viewModelScope.launch { onDone(repository.approve(countId, sessionState.currentUser.value?.id)) }
    }

    fun cancel(
        countId: Long,
        onDone: (Boolean) -> Unit,
    ) {
        if (!canManage) {
            onDone(false)
            return
        }
        viewModelScope.launch { onDone(repository.cancel(countId)) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
