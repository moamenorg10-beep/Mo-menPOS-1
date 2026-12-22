// نماذج الوردية وإحصاءاتها اللحظية. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.data.AppDatabase

/**
 * Cashier Shifts.
 *
 * وردية واحدة مفتوحة فقط: تُفرض بمشغّلات SQLite في [AppDatabase.installTriggers]
 * (Room لا يدعم الفهرس الجزئي)، ويُفحص بالكود أيضاً داخل ShiftDao.startShiftTransaction.
 */
@Entity(
    tableName = "shifts",
    indices = [
        Index(value = ["shiftNumber"], unique = true),
        Index(value = ["deviceId", "seq"], unique = true),
        // المرحلة 4: status يخدم getActiveShift ومشغّلَي الوردية الواحدة، وstartTime للترتيب
        Index("status"),
        Index("startTime"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class Shift(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** الرقم الظاهر (مثل `A-12`). تُسنده المعاملة وتتجاهل أي قيمة يمررها المستدعي. */
    val shiftNumber: String,
    val cashierName: String,
    val startTime: Long = System.currentTimeMillis(),
    val endTime: Long? = null,
    val openingCash: Long = 0L, // In Qirsh
    val expectedCash: Long = 0L, // In Qirsh
    val actualCash: Long? = null, // In Qirsh
    val cashDifference: Long = 0L, // In Qirsh
    val totalCashSales: Long = 0L, // In Qirsh
    val totalCardSales: Long = 0L, // In Qirsh
    val totalQrSales: Long = 0L, // In Qirsh
    val totalSales: Long = 0L, // In Qirsh
    val totalReturns: Long = 0L, // In Qirsh
    val totalExpenses: Long = 0L, // In Qirsh
    val totalTax: Long = 0L, // In Qirsh
    val totalDiscounts: Long = 0L, // In Qirsh
    val orderCount: Int = 0,
    val status: String = ShiftStatus.OPEN,
    val notes: String = "",
    val closingNotes: String = "",
    val deviceId: String? = null, // انظر Order.deviceId
    val seq: Long? = null, // انظر Order.seq
    val branchId: String? = null,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val hlc: Long = 0L,
)

data class ShiftLiveStats(
    val shift: Shift? = null,
    val currentExpectedCash: Long = 0L, // In Qirsh
    val currentTotalSales: Long = 0L, // In Qirsh
    val currentCashSales: Long = 0L, // In Qirsh
    val currentCardSales: Long = 0L, // In Qirsh
    val currentQrSales: Long = 0L, // In Qirsh
    val currentCreditSales: Long = 0L, // In Qirsh (مبيعات آجلة غير محصّلة)
    /** صافي فروق التقريب في فواتير الوردية، وعنوانها كما يُطبع. */
    val currentRounding: Long = 0L,
    val roundingLabel: String = "",
    val currentReturns: Long = 0L, // In Qirsh
    val currentExpenses: Long = 0L, // In Qirsh
    val currentTax: Long = 0L, // In Qirsh
    val currentOrdersCount: Int = 0,
    val durationFormatted: String = "",
)
