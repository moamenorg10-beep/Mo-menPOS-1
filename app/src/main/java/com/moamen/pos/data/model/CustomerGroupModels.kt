// مجموعات العملاء ومستويات الولاء (المرحلة 7) وحجز الطاولات بين الأجهزة (المرحلة 9). مخطط فقط.
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** مجموعة عملاء. خصوماتها في `customer_discounts.groupId` (جدول خصوم العميل نفسه). */
@Entity(
    tableName = "customer_groups",
    indices = [Index(value = ["uuid"], unique = true)],
)
data class CustomerGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)

/**
 * مستوى ولاء. المستوى **يُشتق** من نقاط العميل ولا يُخزَّن عليه (لا عمود في `customers`).
 * [minPoints] الحد الأدنى للنقاط، و[earnMultiplierBasisPoints] مضاعف الكسب بأجزاء من عشرة آلاف (10000 = ×1).
 */
@Entity(
    tableName = "loyalty_tiers",
    indices = [Index(value = ["uuid"], unique = true)],
)
data class LoyaltyTier(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "0") val minPoints: Int = 0,
    @ColumnInfo(defaultValue = "10000") val earnMultiplierBasisPoints: Long = 10000L,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)

/**
 * حجز طاولة لجهاز واحد في اللحظة (خيار أ في المرحلة 9). [tableNumber] نفس نص `orders.tableNumber`.
 * ينتهي الحجز بـ [expiresAt] ليتفادى الحجز المعلّق عند انقطاع جهاز، ويحسم التعارض بآخر تعديل (`updatedAt`)
 * ثم الأصغر uuid. [releasedAt] غير فارغ = حُرّرت الطاولة. منطق الحجز في المرحلة 9.
 */
@Entity(
    tableName = "table_claims",
    indices = [Index("tableNumber"), Index("expiresAt"), Index(value = ["uuid"], unique = true)],
)
data class TableClaim(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableNumber: String,
    val deviceId: String,
    val claimedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long,
    val releasedAt: Long? = null,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)
