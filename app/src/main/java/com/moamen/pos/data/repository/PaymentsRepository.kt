package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.CustomerLedger
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.PaymentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** أنواع الدفع (4أ) ودفتر الآجل لكل فاتورة (4ب): القراءة هنا لا تكتب شيئاً في الدفتر. */
class PaymentsRepository(
    private val dao: PosDao,
) {
    val types: Flow<List<PaymentType>> = dao.observePaymentTypes()

    /** دفاتر كل العملاء، ويُعاد حسابها مع أي تغيير في الفواتير أو المرتجعات أو السداد. */
    val ledgers: Flow<Map<Long, CustomerLedger>> = dao.observeLedgerChanges().map { dao.loadLedgers(null) }

    /** يرجع false إن كان الاسم فارغاً أو مستعملاً. */
    suspend fun addType(
        name: String,
        kind: String,
    ): Boolean {
        dao.ensureSystemPaymentTypes()
        val clean = name.trim()
        val existing = dao.getLivePaymentTypes()
        if (clean.isEmpty() || existing.any { it.name.equals(clean, ignoreCase = true) }) return false
        val order = (existing.maxOfOrNull { it.sortOrder } ?: 0) + 1
        return dao.insertPaymentType(PaymentType(name = clean, accountingKind = kind, sortOrder = order)) > 0L
    }

    suspend fun setTypeActive(
        id: Long,
        active: Boolean,
    ) = dao.setPaymentTypeActive(id, active, System.currentTimeMillis())
}
