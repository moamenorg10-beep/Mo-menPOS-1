package com.moamen.pos.data.dao

import com.moamen.pos.data.model.GapPlanTables

/**
 * جداول خطة Aronium التي لا تتبع الطلبات: آباؤها ثم أبناؤها التي تتبع المنتجات والتصنيفات والعملاء (أُدرجوا قبلها).
 * ما أبوه أو هدفه الإلزامي مفقود يُهمل، فلا يتسع خصم بفقدان هدفه ولا تبقى مراجع يتيمة.
 */
internal suspend fun BackupDao.restoreGapPlanBeforeOrders(
    g: GapPlanTables,
    productIds: Set<Long>,
    categoryIds: Set<Long>,
    customerIds: Set<Long>,
) {
    insertGapPlanParents(g)
    insertKeptPromotionItems(g, productIds, categoryIds)
    val priceListIds = g.priceLists.map { it.id }.toSet()
    val priceListItems = g.priceListItems.filter { it.priceListId in priceListIds && it.productId in productIds }
    if (priceListItems.isNotEmpty()) insertPriceListItems(priceListItems)
    insertKeptCustomerDiscounts(g, productIds, categoryIds, customerIds)
}

private suspend fun BackupDao.insertGapPlanParents(g: GapPlanTables) {
    if (g.customerGroups.isNotEmpty()) insertCustomerGroups(g.customerGroups)
    if (g.loyaltyTiers.isNotEmpty()) insertLoyaltyTiers(g.loyaltyTiers)
    if (g.priceLists.isNotEmpty()) insertPriceLists(g.priceLists)
    if (g.promotions.isNotEmpty()) insertPromotions(g.promotions)
    if (g.paymentTypes.isNotEmpty()) insertPaymentTypes(g.paymentTypes)
    if (g.tableClaims.isNotEmpty()) insertTableClaims(g.tableClaims)
}

private suspend fun BackupDao.insertKeptPromotionItems(
    g: GapPlanTables,
    productIds: Set<Long>,
    categoryIds: Set<Long>,
) {
    val promotionIds = g.promotions.map { it.id }.toSet()
    val promotionItems =
        g.promotionItems
            .filter { it.promotionId in promotionIds }
            .mapNotNull { item ->
                val productId = item.productId?.takeIf { it in productIds }
                val categoryId = item.categoryId?.takeIf { it in categoryIds }
                if (productId == null && categoryId == null) null else item.copy(productId = productId, categoryId = categoryId)
            }
    if (promotionItems.isNotEmpty()) insertPromotionItems(promotionItems)
}

private suspend fun BackupDao.insertKeptCustomerDiscounts(
    g: GapPlanTables,
    productIds: Set<Long>,
    categoryIds: Set<Long>,
    customerIds: Set<Long>,
) {
    val groupIds = g.customerGroups.map { it.id }.toSet()
    val discounts =
        g.customerDiscounts.mapNotNull { d ->
            val customerId = d.customerId?.takeIf { it in customerIds }
            val groupId = d.groupId?.takeIf { it in groupIds }
            val targetKept = (d.productId?.let { it in productIds } ?: true) && (d.categoryId?.let { it in categoryIds } ?: true)
            if (!targetKept || (customerId == null && groupId == null)) null else d.copy(customerId = customerId, groupId = groupId)
        }
    if (discounts.isNotEmpty()) insertCustomerDiscounts(discounts)
}

/** دفعات الفواتير وتوزيعات السداد: تتبع الطلبات (ودفعات العملاء) وأنواع الدفع، فتُدرج بعد الطلبات. */
internal suspend fun BackupDao.restoreGapPlanAfterOrders(
    g: GapPlanTables,
    orderIds: Set<Long>,
    customerPaymentIds: Set<Long>,
) {
    val typeIds = g.paymentTypes.map { it.id }.toSet()
    val orderPayments =
        g.orderPayments
            .filter { it.orderId in orderIds }
            .map { it.copy(paymentTypeId = it.paymentTypeId?.takeIf { id -> id in typeIds }) }
    if (orderPayments.isNotEmpty()) insertOrderPayments(orderPayments)
    val allocations = g.customerPaymentAllocations.filter { it.orderId in orderIds && it.customerPaymentId in customerPaymentIds }
    if (allocations.isNotEmpty()) insertCustomerPaymentAllocations(allocations)
}
