package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * مستند جرد (المرحلة 5أ). **محلي لكل جهاز** (LOCAL_ONLY): الجرد عمل ميداني على جهاز بعينه، وما يتزامن هو أثره،
 * أي حركات التسوية `ADJUSTMENT` في `stock_movements` عند الاعتماد.
 *
 * [countDate] لحظة الجرد: المتوقع لكل صنف = رصيده في دفتر الحركات حتى هذه اللحظة فقط (لا تؤثر فيه مبيعات لاحقة).
 */
@Entity(
    tableName = "stock_counts",
    indices = [Index("status"), Index("createdAt")],
)
data class StockCount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countDate: Long,
    @ColumnInfo(defaultValue = "DRAFT") val status: String = StockCountStatus.DRAFT,
    @ColumnInfo(defaultValue = "") val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val approvedAt: Long? = null,
    val userId: Long? = null,
)

/**
 * سطر في مستند الجرد: [expectedQty] لقطة المتوقع وقت الإنشاء (ميلي-وحدة)، و[countedQty] الفعلي المعدود
 * (null = لم يُعدّ بعد فلا تُولَّد له تسوية).
 */
@Entity(
    tableName = "stock_count_lines",
    foreignKeys = [
        ForeignKey(
            entity = StockCount::class,
            parentColumns = ["id"],
            childColumns = ["countId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("countId"), Index(value = ["countId", "itemId"], unique = true)],
)
data class StockCountLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countId: Long,
    val itemId: Long,
    val expectedQty: Long,
    val countedQty: Long? = null,
)

/** صف عرض لسطر الجرد مع اسم الصنف ووحدته. */
data class StockCountRow(
    val lineId: Long,
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val expectedQty: Long,
    val countedQty: Long?,
)

/** المتوقع لصنف عند تاريخ جرد (لقطة تُحسب من دفتر الحركات). */
data class StockCountExpectedRow(
    val itemId: Long,
    val expected: Long,
)

/** نتيجة الاعتماد: [adjusted] تسويات طُبّقت، و[failed] أصناف تعذّرت تسويتها (محذوف مثلاً)، و[uncounted] أسطر لم تُعدّ. */
data class StockCountApproval(
    val adjusted: Int,
    val failed: Int,
    val uncounted: Int,
)
