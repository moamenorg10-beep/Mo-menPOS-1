// مستند الجرد (المرحلة 5أ من خطة سد فجوات Aronium). القواعد في docs/STOCK_COUNT.md.
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object StockCountStatus {
    const val DRAFT = "DRAFT"
    const val APPROVED = "APPROVED"
}

/**
 * مستند جرد. **محلي لكل جهاز** (لا يُزامَن): تسوياته حركات `ADJUSTMENT` في دفتر المخزون وهي التي تُزامَن.
 * [countDate] تاريخ الجرد: المتوقع يُحسب حتى هذا التاريخ فقط.
 */
@Entity(
    tableName = "stock_counts",
    indices = [
        Index(value = ["uuid"], unique = true), Index(value = ["countNumber"], unique = true),
        Index(value = ["deviceId", "seq"], unique = true), Index("countDate"),
    ],
)
data class StockCount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countNumber: String,
    val deviceId: String,
    val seq: Long,
    val countDate: Long,
    @ColumnInfo(defaultValue = StockCountStatus.DRAFT) val status: String = StockCountStatus.DRAFT,
    val userId: Long? = null,
    @ColumnInfo(defaultValue = "") val userName: String = "",
    @ColumnInfo(defaultValue = "") val note: String = "",
    val branchId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val approvedAt: Long? = null,
    val approvedBy: Long? = null,
    val uuid: String = newRowUuid(),
)

/**
 * سطر جرد. اسم الصنف ووحدته لقطة حتى يبقى المستند مقروءاً بعد تعديل الصنف أو حذفه.
 * [actualQty] = null: لم يُعدّ بعد فلا تسوية له. [expectedQty] و[unitCostMilli] يُثبَّتان عند الاعتماد.
 */
@Entity(
    tableName = "stock_count_lines",
    foreignKeys = [
        ForeignKey(entity = StockCount::class, parentColumns = ["id"], childColumns = ["countId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("itemId"), Index(value = ["countId", "itemId"], unique = true), Index(value = ["uuid"], unique = true)],
)
data class StockCountLine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countId: Long,
    val itemId: Long,
    val itemName: String,
    val unit: String,
    @ColumnInfo(defaultValue = "0") val expectedQty: Long = 0L,
    val actualQty: Long? = null,
    @ColumnInfo(defaultValue = "0") val unitCostMilli: Long = 0L,
    val uuid: String = newRowUuid(),
)

/** نتيجة اعتماد الجرد. [items] أسماء الأصناف المانعة. */
sealed class CountApproval {
    data class Approved(
        val adjusted: Int,
    ) : CountApproval()

    data object NotDraft : CountApproval()

    data object NothingCounted : CountApproval()

    data class ItemsMissing(
        val items: List<String>,
    ) : CountApproval()

    /** أصناف جُردت واعتُمدت بتاريخ مساوٍ أو أحدث: تسويتها هنا تحتسب الفرق مرتين. */
    data class NewerCountExists(
        val items: List<String>,
    ) : CountApproval()
}
