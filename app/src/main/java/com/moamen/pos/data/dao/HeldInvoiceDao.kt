package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.TableNumbers
import kotlinx.coroutines.flow.Flow

/** الفواتير المعلّقة. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface HeldInvoiceDao {
    // --- Held / Suspended Invoices ---
    @Query("SELECT * FROM held_invoices ORDER BY createdAt DESC")
    fun getAllHeldInvoices(): Flow<List<HeldInvoice>>

    @Query("SELECT * FROM held_invoices ORDER BY createdAt DESC")
    suspend fun getAllHeldInvoicesSync(): List<HeldInvoice>

    @Query("SELECT * FROM held_invoices WHERE id = :id")
    suspend fun getHeldInvoiceById(id: Long): HeldInvoice?

    @Query("SELECT * FROM held_invoice_items WHERE heldInvoiceId = :heldInvoiceId")
    suspend fun getHeldInvoiceItems(heldInvoiceId: Long): List<HeldInvoiceItem>

    @Query("SELECT * FROM held_invoice_items")
    suspend fun getAllHeldInvoiceItemsSync(): List<HeldInvoiceItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHeldInvoice(heldInvoice: HeldInvoice): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHeldInvoiceItems(items: List<HeldInvoiceItem>): List<Long>

    @Transaction
    suspend fun insertHeldInvoiceWithItems(
        heldInvoice: HeldInvoice,
        items: List<HeldInvoiceItem>,
    ): Long {
        val heldInvoiceId = insertHeldInvoice(heldInvoice)
        insertHeldInvoiceItems(items.map { it.copy(heldInvoiceId = heldInvoiceId) })
        return heldInvoiceId
    }

    /** أرقام الطاولات اللي عليها طلبات مفتوحة دلوقتي. */
    @Query("SELECT tableNumber FROM held_invoices WHERE tableNumber IS NOT NULL")
    suspend fun getHeldTableNumbers(): List<String>

    /**
     * بيحفظ الفاتورة المعلقة لو رقم طاولتها (إن وُجد) مش مأخوذ بطلب مفتوح تاني، وإلا بيرجع
     * [TableNumbers.HELD_TABLE_TAKEN] من غير ما يكتب حاجة. الفحص والحفظ في معاملة واحدة.
     */
    @Transaction
    suspend fun insertHeldInvoiceWithItemsIfTableFree(
        heldInvoice: HeldInvoice,
        items: List<HeldInvoiceItem>,
    ): Long {
        val table = heldInvoice.tableNumber
        if (table != null && TableNumbers.isTaken(table, getHeldTableNumbers())) return TableNumbers.HELD_TABLE_TAKEN
        return insertHeldInvoiceWithItems(heldInvoice, items)
    }

    @Query("DELETE FROM held_invoices WHERE id = :id")
    suspend fun deleteHeldInvoice(id: Long)

    @Query("DELETE FROM held_invoices")
    suspend fun deleteAllHeldInvoices()

    @Query("DELETE FROM held_invoice_items WHERE heldInvoiceId = :heldInvoiceId")
    suspend fun deleteHeldInvoiceItems(heldInvoiceId: Long)

    @Query("DELETE FROM held_invoice_items")
    suspend fun deleteAllHeldInvoiceItems()
}
