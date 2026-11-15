package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Supplier

/**
 * قراءة الجداول كاملة لمرة واحدة لأغراض التصدير (CSV وExcel) بدل أن تستورد طبقة الواجهة الـ Dao مباشرة (خطة 3.3).
 * القراءة فقط؛ الجداول التي يملك [PosRepository] دالة لها (المنتجات والفئات والمخزون) تُقرأ منه.
 */
class ExportRepository(
    private val dao: PosDao,
) {
    suspend fun getAllOrdersSync(): List<Order> = dao.getAllOrdersSync()

    suspend fun getAllCustomersSync(): List<Customer> = dao.getAllCustomersSync()

    suspend fun getAllSuppliersSync(): List<Supplier> = dao.getAllSuppliersSync()

    suspend fun getAllExpensesSync(): List<Expense> = dao.getAllExpensesSync()
}
