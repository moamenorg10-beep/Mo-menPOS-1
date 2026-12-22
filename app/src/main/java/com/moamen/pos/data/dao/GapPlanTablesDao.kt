package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.CustomerGroup
import com.moamen.pos.data.model.CustomerPaymentAllocation
import com.moamen.pos.data.model.LoyaltyTier
import com.moamen.pos.data.model.OrderPayment
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.TableClaim
import kotlinx.coroutines.flow.Flow

interface GapPlanPricingEditsDao {
    @Insert
    suspend fun insertPriceList(row: PriceListEntity)

    @Query("UPDATE price_lists SET allowPromotions = :allow, updatedAt = :now WHERE id = :id")
    suspend fun setPriceListAllowPromotions(
        id: Long,
        allow: Boolean,
        now: Long,
    )

    @Insert
    suspend fun insertPriceListItem(row: PriceListItemEntity)

    @Insert
    suspend fun insertCustomerDiscount(row: CustomerDiscountEntity)

    @Query("UPDATE price_lists SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeletePriceList(
        id: Long,
        now: Long,
    )

    @Query("UPDATE price_list_items SET deletedAt = :now, updatedAt = :now WHERE priceListId = :listId AND productId = :productId")
    suspend fun softDeletePriceListItem(
        listId: Long,
        productId: Long,
        now: Long,
    )

    @Query("UPDATE customer_discounts SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteCustomerDiscount(
        id: Long,
        now: Long,
    )
}

interface GapPlanPromotionEditsDao {
    @Insert
    suspend fun insertPromotion(row: PromotionEntity): Long

    @Insert
    suspend fun insertPromotionItem(row: PromotionItemEntity)

    @Update
    suspend fun updatePromotionHeader(header: PromotionEntity)

    @Query("UPDATE promotion_items SET deletedAt = :now, updatedAt = :now WHERE promotionId = :promotionId AND deletedAt IS NULL")
    suspend fun softDeletePromotionItems(
        promotionId: Long,
        now: Long,
    )

    @Transaction
    suspend fun updatePromotion(
        header: PromotionEntity,
        item: PromotionItemEntity,
    ) {
        updatePromotionHeader(header)
        softDeletePromotionItems(header.id, header.updatedAt)
        insertPromotionItem(item.copy(promotionId = header.id))
    }

    @Transaction
    suspend fun createPromotion(
        header: PromotionEntity,
        item: PromotionItemEntity,
    ) {
        insertPromotionItem(item.copy(promotionId = insertPromotion(header)))
    }

    @Query("UPDATE promotions SET isActive = :active, updatedAt = :now WHERE id = :id")
    suspend fun setPromotionActive(
        id: Long,
        active: Boolean,
        now: Long,
    )

    @Query("UPDATE promotions SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDeletePromotion(
        id: Long,
        now: Long,
    )
}

interface GapPlanDiscountsDao {
    @Query("SELECT * FROM customer_discounts ORDER BY id ASC")
    suspend fun getAllCustomerDiscountsSync(): List<CustomerDiscountEntity>

    @Query("SELECT * FROM customer_discounts")
    fun observeCustomerDiscounts(): Flow<List<CustomerDiscountEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomerDiscounts(rows: List<CustomerDiscountEntity>)

    @Query("DELETE FROM customer_discounts")
    suspend fun deleteAllCustomerDiscounts()
}

interface GapPlanPromotionsDao {
    @Query("SELECT * FROM promotions ORDER BY id ASC")
    suspend fun getAllPromotionsSync(): List<PromotionEntity>

    @Query("SELECT * FROM promotions")
    fun observePromotions(): Flow<List<PromotionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPromotions(rows: List<PromotionEntity>)

    @Query("DELETE FROM promotions")
    suspend fun deleteAllPromotions()

    @Query("SELECT * FROM promotion_items ORDER BY id ASC")
    suspend fun getAllPromotionItemsSync(): List<PromotionItemEntity>

    @Query("SELECT * FROM promotion_items")
    fun observePromotionItems(): Flow<List<PromotionItemEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPromotionItems(rows: List<PromotionItemEntity>)

    @Query("DELETE FROM promotion_items")
    suspend fun deleteAllPromotionItems()
}

interface GapPlanPriceListsDao {
    @Query("SELECT * FROM price_lists ORDER BY id ASC")
    suspend fun getAllPriceListsSync(): List<PriceListEntity>

    @Query("SELECT * FROM price_lists")
    fun observePriceLists(): Flow<List<PriceListEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPriceLists(rows: List<PriceListEntity>)

    @Query("DELETE FROM price_lists")
    suspend fun deleteAllPriceLists()

    @Query("SELECT * FROM price_list_items ORDER BY id ASC")
    suspend fun getAllPriceListItemsSync(): List<PriceListItemEntity>

    @Query("SELECT * FROM price_list_items")
    fun observePriceListItems(): Flow<List<PriceListItemEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPriceListItems(rows: List<PriceListItemEntity>)

    @Query("DELETE FROM price_list_items")
    suspend fun deleteAllPriceListItems()
}

interface GapPlanPaymentsDao {
    @Query("SELECT * FROM payment_types ORDER BY id ASC")
    suspend fun getAllPaymentTypesSync(): List<PaymentType>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPaymentTypes(rows: List<PaymentType>)

    @Query("DELETE FROM payment_types")
    suspend fun deleteAllPaymentTypes()

    @Query("SELECT * FROM order_payments ORDER BY id ASC")
    suspend fun getAllOrderPaymentsSync(): List<OrderPayment>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrderPayments(rows: List<OrderPayment>)

    @Query("DELETE FROM order_payments")
    suspend fun deleteAllOrderPayments()

    @Query("SELECT * FROM customer_payment_allocations ORDER BY id ASC")
    suspend fun getAllCustomerPaymentAllocationsSync(): List<CustomerPaymentAllocation>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomerPaymentAllocations(rows: List<CustomerPaymentAllocation>)

    @Query("DELETE FROM customer_payment_allocations")
    suspend fun deleteAllCustomerPaymentAllocations()
}

interface GapPlanAccountsDao {
    @Query("SELECT * FROM customer_groups ORDER BY id ASC")
    suspend fun getAllCustomerGroupsSync(): List<CustomerGroup>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomerGroups(rows: List<CustomerGroup>)

    @Query("DELETE FROM customer_groups")
    suspend fun deleteAllCustomerGroups()

    @Query("SELECT * FROM loyalty_tiers ORDER BY id ASC")
    suspend fun getAllLoyaltyTiersSync(): List<LoyaltyTier>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLoyaltyTiers(rows: List<LoyaltyTier>)

    @Query("DELETE FROM loyalty_tiers")
    suspend fun deleteAllLoyaltyTiers()

    @Query("SELECT * FROM table_claims ORDER BY id ASC")
    suspend fun getAllTableClaimsSync(): List<TableClaim>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTableClaims(rows: List<TableClaim>)

    @Query("DELETE FROM table_claims")
    suspend fun deleteAllTableClaims()
}

/**
 * جداول خطة سد فجوات Aronium التي أُضيفت مخططاً (المراحل 3 و4 و7 و9). هنا ما يلزم النسخ الاحتياطي والاستعادة فقط:
 * قراءة كل الصفوف (بما فيها المحذوفة منطقياً) وإدراجها ومسحها. استعلامات كل مرحلة تُضاف مع شاشاتها في DAO خاص بها.
 * جزء من PosDao وBackupDao.
 */
interface GapPlanTablesDao :
    GapPlanPromotionsDao,
    GapPlanPromotionEditsDao,
    GapPlanPricingEditsDao,
    GapPlanDiscountsDao,
    GapPlanPriceListsDao,
    GapPlanPaymentsDao,
    GapPlanAccountsDao
