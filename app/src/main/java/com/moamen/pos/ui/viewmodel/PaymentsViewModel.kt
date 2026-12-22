package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.PaymentAccountingKinds
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.data.repository.PaymentsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_MILLIS = 5_000L

/** أنواع الدفع المخصصة والمتبقي على الفواتير الآجلة. إدارة الأنواع للمدير فقط وتُفحص هنا لا في الواجهة وحدها. */
class PaymentsViewModel(
    private val payments: PaymentsRepository,
    private val sessionState: SessionState,
) : ViewModel() {
    private val permissions = PermissionGate { sessionState.currentUser.value }
    private val sharing = SharingStarted.WhileSubscribed(STOP_MILLIS)

    /** الأنواع التي أضافها المتجر (الأساسية ثابتة ولا تُعرض للتعديل). */
    val customTypes =
        payments.types
            .map { list -> list.filter { it.systemKey == null && it.accountingKind != PaymentAccountingKinds.CREDIT } }
            .stateIn(viewModelScope, sharing, emptyList<PaymentType>())

    /** المتبقي لكل فاتورة آجلة: معرّف الفاتورة ← القرش. غير الموجودة = لا دين عليها. */
    val remaining =
        payments.ledgers
            .map { ledgers -> ledgers.values.flatMap { it.state.remaining.entries }.associate { it.key to it.value } }
            .stateIn(viewModelScope, sharing, emptyMap<Long, Long>())

    val ledgers = payments.ledgers.stateIn(viewModelScope, sharing, emptyMap())

    fun allowed(): Boolean = permissions.isAdmin()

    fun addType(
        name: String,
        kind: String,
        onResult: (Boolean) -> Unit,
    ) {
        if (!allowed()) return onResult(false)
        viewModelScope.launch { onResult(payments.addType(name, kind)) }
    }

    fun setActive(
        id: Long,
        active: Boolean,
    ) {
        if (!allowed()) return
        viewModelScope.launch { payments.setTypeActive(id, active) }
    }
}
