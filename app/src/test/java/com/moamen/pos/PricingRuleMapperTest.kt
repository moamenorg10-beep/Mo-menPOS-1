package com.moamen.pos

import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.pricing.PricingRuleMapper
import com.moamen.pos.domain.pricing.engine.TargetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PricingRuleMapperTest {
    @Test
    fun inactiveAndInvalidPromotionsAreSkipped() {
        val headers = listOf(PromotionEntity(id = 1, name = "on"), PromotionEntity(id = 2, name = "off", isActive = false))
        val items =
            listOf(
                PromotionItemEntity(promotionId = 1, productId = 5, effectValue = 1000),
                PromotionItemEntity(promotionId = 1, productId = 5, categoryId = 3),
                PromotionItemEntity(promotionId = 2, productId = 5),
            )
        assertEquals(listOf(1L), PricingRuleMapper.promotions(headers, items).map { it.id })
    }

    @Test
    fun customerAndGroupDiscountsAreMarked() {
        val rows =
            listOf(
                CustomerDiscountEntity(customerId = 7, percentBasisPoints = 500),
                CustomerDiscountEntity(groupId = 2, productId = 5, percentBasisPoints = 900),
                CustomerDiscountEntity(customerId = 8, percentBasisPoints = 100),
            )
        val mapped = PricingRuleMapper.customerDiscounts(rows, customerId = 7, groupId = 2)
        assertEquals(listOf(false, true), mapped.map { it.fromGroup })
        assertTrue(mapped.first().target.kind == TargetKind.ALL)
    }
}
