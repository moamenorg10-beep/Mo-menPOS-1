package com.moamen.pos.data.model

/**
 * جداول خطة سد فجوات Aronium التي أُضيفت مخططاً (التسعير والدفع والمجموعات والولاء وحجز الطاولات)، مجمّعة في حامل
 * واحد لتمر عبر النسخ الاحتياطي والاستعادة بمعامل واحد. تُستعاد بترتيب الآباء قبل الأبناء في `BackupDao`.
 * الصفوف المحذوفة منطقياً تُنسخ كما هي (tombstones) حتى لا تعود بعد المزامنة.
 */
data class GapPlanTables(
    val promotions: List<PromotionEntity> = emptyList(),
    val promotionItems: List<PromotionItemEntity> = emptyList(),
    val customerDiscounts: List<CustomerDiscountEntity> = emptyList(),
    val priceLists: List<PriceListEntity> = emptyList(),
    val priceListItems: List<PriceListItemEntity> = emptyList(),
    val paymentTypes: List<PaymentType> = emptyList(),
    val orderPayments: List<OrderPayment> = emptyList(),
    val customerPaymentAllocations: List<CustomerPaymentAllocation> = emptyList(),
    val customerGroups: List<CustomerGroup> = emptyList(),
    val loyaltyTiers: List<LoyaltyTier> = emptyList(),
    val tableClaims: List<TableClaim> = emptyList(),
)
