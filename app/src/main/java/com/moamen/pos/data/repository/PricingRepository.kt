package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.pricing.PricingRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** قراءة حية لقواعد التسعير (العروض، خصومات العملاء، قوائم الأسعار). */
class PricingRepository(
    private val dao: PosDao,
) {
    val rules: Flow<PricingRules> =
        combine(
            dao.observePromotions(),
            dao.observePromotionItems(),
            dao.observeCustomerDiscounts(),
            dao.observePriceLists(),
            dao.observePriceListItems(),
        ) { promotions, items, discounts, lists, listItems ->
            PricingRules(promotions, items, discounts, lists, listItems)
        }

    suspend fun createPromotion(
        header: PromotionEntity,
        item: PromotionItemEntity,
    ) = dao.createPromotion(header, item)

    suspend fun updatePromotion(
        header: PromotionEntity,
        item: PromotionItemEntity,
    ) = dao.updatePromotion(header, item)

    suspend fun setListAllowPromotions(
        id: Long,
        allow: Boolean,
    ) = dao.setPriceListAllowPromotions(id, allow, System.currentTimeMillis())

    suspend fun setPromotionActive(
        id: Long,
        active: Boolean,
    ) = dao.setPromotionActive(id, active, System.currentTimeMillis())

    suspend fun deletePromotion(id: Long) = dao.softDeletePromotion(id, System.currentTimeMillis())

    suspend fun createPriceList(name: String) = dao.insertPriceList(PriceListEntity(name = name))

    suspend fun deletePriceList(id: Long) = dao.softDeletePriceList(id, System.currentTimeMillis())

    suspend fun setListPrice(
        listId: Long,
        productId: Long,
        unitPrice: Long?,
    ) {
        dao.softDeletePriceListItem(listId, productId, System.currentTimeMillis())
        if (unitPrice != null) {
            dao.insertPriceListItem(PriceListItemEntity(priceListId = listId, productId = productId, unitPrice = unitPrice))
        }
    }

    suspend fun addCustomerDiscount(row: CustomerDiscountEntity) = dao.insertCustomerDiscount(row)

    suspend fun deleteCustomerDiscount(id: Long) = dao.softDeleteCustomerDiscount(id, System.currentTimeMillis())
}
