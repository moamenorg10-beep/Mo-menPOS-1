// أنواع الدفع وأسطر دفع الفاتورة (المرحلة 4أ). جزء من PosDao عبر OrderDao.
package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderPayment
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.domain.payments.PaymentLines
import com.moamen.pos.domain.payments.PaymentTypeInfo
import kotlinx.coroutines.flow.Flow

interface SaleMoneyDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPaymentType(type: PaymentType): Long

    @Query("SELECT * FROM payment_types WHERE deletedAt IS NULL ORDER BY sortOrder, id")
    fun observePaymentTypes(): Flow<List<PaymentType>>

    @Query("SELECT * FROM payment_types WHERE deletedAt IS NULL")
    suspend fun getLivePaymentTypes(): List<PaymentType>

    @Query("SELECT systemKey FROM payment_types WHERE systemKey IS NOT NULL")
    suspend fun getSeededPaymentKeys(): List<String>

    @Query("UPDATE payment_types SET isActive = :active, updatedAt = :now WHERE id = :id AND systemKey IS NULL")
    suspend fun setPaymentTypeActive(
        id: Long,
        active: Boolean,
        now: Long,
    )

    @Insert
    suspend fun insertOrderPayment(payment: OrderPayment)

    @Query("SELECT * FROM order_payments WHERE orderId = :orderId AND deletedAt IS NULL ORDER BY id")
    suspend fun getPaymentsForOrder(orderId: Long): List<OrderPayment>

    /** الأنواع الأساسية بمعرّف uuid ثابت فلا تتكرر بين جهازين بعد المزامنة. آمنة للتكرار. */
    suspend fun ensureSystemPaymentTypes() {
        val present = getSeededPaymentKeys().toSet()
        val defaults =
            listOf(
                Triple(PaymentLines.KEY_CASH, PaymentMethod.CASH, PaymentLines.KIND_CASH),
                Triple(PaymentLines.KEY_CARD, PaymentMethod.CARD, PaymentLines.KIND_CARD),
                Triple(PaymentLines.KEY_QR, PaymentMethod.QR, PaymentLines.KIND_WALLET),
                Triple(PaymentLines.KIND_CREDIT, PaymentMethod.CREDIT, PaymentLines.KIND_CREDIT),
            )
        defaults.forEachIndexed { index, (key, name, kind) ->
            if (key in present) return@forEachIndexed
            insertPaymentType(
                PaymentType(
                    name = name,
                    accountingKind = kind,
                    countsAsPaid = kind != PaymentLines.KIND_CREDIT,
                    allowsChange = kind == PaymentLines.KIND_CASH,
                    sortOrder = index,
                    systemKey = key,
                    updatedAt = 0L,
                    uuid = "paytype-$key",
                ),
            )
        }
    }

    /** يُستدعى داخل معاملة البيع: أي عدم اتساق يرمي استثناءً فتتراجع المعاملة كلها. */
    suspend fun recordOrderPayments(
        order: Order,
        orderId: Long,
        custom: List<CustomPayment>,
    ) {
        ensureSystemPaymentTypes()
        val types = getLivePaymentTypes().map { PaymentTypeInfo(it.id, it.name, it.accountingKind, it.systemKey, it.isActive) }
        val lines =
            checkNotNull(PaymentLines.build(types, order.cashPaid, order.cardPaid, order.qrPaid, custom)) {
                "order_payments_mismatch"
            }
        for (line in lines) {
            insertOrderPayment(
                OrderPayment(
                    orderId = orderId,
                    paymentTypeId = line.typeId,
                    amount = line.amount,
                    typeName = line.name,
                    accountingKind = line.kind,
                    createdAt = order.createdAt,
                ),
            )
        }
    }
}
