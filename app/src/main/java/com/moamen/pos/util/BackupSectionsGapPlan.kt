package com.moamen.pos.util

import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.CustomerGroup
import com.moamen.pos.data.model.CustomerPaymentAllocation
import com.moamen.pos.data.model.DbValues
import com.moamen.pos.data.model.GapPlanTables
import com.moamen.pos.data.model.LoyaltyTier
import com.moamen.pos.data.model.OrderPayment
import com.moamen.pos.data.model.PaymentAccountingKinds
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEffectKinds
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import com.moamen.pos.data.model.TableClaim
import org.json.JSONArray
import org.json.JSONObject

private const val ALL_WEEK_DAYS_MASK = 127
private const val DEFAULT_LOYALTY_EARN_MULTIPLIER = 10000L

/** نسخ جداول خطة سد فجوات Aronium (انظر [GapPlanTables]). الأقسام اختيارية في النسخ القديمة فتُقرأ فارغة. */
internal fun appendGapPlanTablesSections(
    root: JSONObject,
    data: GapPlanTables,
) {
    val promotionsArr = JSONArray()
    for (r in data.promotions) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("name", r.name)
        obj.put("isActive", r.isActive)
        obj.put("startAt", r.startAt ?: JSONObject.NULL)
        obj.put("endAt", r.endAt ?: JSONObject.NULL)
        obj.put("daysMask", r.daysMask)
        obj.put("dailyStartMinute", r.dailyStartMinute ?: JSONObject.NULL)
        obj.put("dailyEndMinute", r.dailyEndMinute ?: JSONObject.NULL)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        promotionsArr.put(obj)
    }
    root.put("promotions", promotionsArr)

    val promotionItemsArr = JSONArray()
    for (r in data.promotionItems) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("promotionId", r.promotionId)
        obj.put("productId", r.productId ?: JSONObject.NULL)
        obj.put("categoryId", r.categoryId ?: JSONObject.NULL)
        obj.put("effectKind", r.effectKind)
        obj.put("effectValue", r.effectValue)
        obj.put("quantityMode", r.quantityMode)
        obj.put("minQtyMilli", r.minQtyMilli)
        obj.put("buyQtyMilli", r.buyQtyMilli)
        obj.put("getQtyMilli", r.getQtyMilli)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        promotionItemsArr.put(obj)
    }
    root.put("promotionItems", promotionItemsArr)

    val customerDiscountsArr = JSONArray()
    for (r in data.customerDiscounts) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("customerId", r.customerId ?: JSONObject.NULL)
        obj.put("groupId", r.groupId ?: JSONObject.NULL)
        obj.put("productId", r.productId ?: JSONObject.NULL)
        obj.put("categoryId", r.categoryId ?: JSONObject.NULL)
        obj.put("percentBasisPoints", r.percentBasisPoints)
        obj.put("isActive", r.isActive)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        customerDiscountsArr.put(obj)
    }
    root.put("customerDiscounts", customerDiscountsArr)

    val priceListsArr = JSONArray()
    for (r in data.priceLists) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("name", r.name)
        obj.put("allowPromotions", r.allowPromotions)
        obj.put("isActive", r.isActive)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        priceListsArr.put(obj)
    }
    root.put("priceLists", priceListsArr)

    val priceListItemsArr = JSONArray()
    for (r in data.priceListItems) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("priceListId", r.priceListId)
        obj.put("productId", r.productId)
        obj.put("unitPrice", r.unitPrice)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        priceListItemsArr.put(obj)
    }
    root.put("priceListItems", priceListItemsArr)

    val paymentTypesArr = JSONArray()
    for (r in data.paymentTypes) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("name", r.name)
        obj.put("iconKey", r.iconKey)
        obj.put("accountingKind", r.accountingKind)
        obj.put("countsAsPaid", r.countsAsPaid)
        obj.put("allowsChange", r.allowsChange)
        obj.put("sortOrder", r.sortOrder)
        obj.put("isActive", r.isActive)
        obj.put("systemKey", r.systemKey ?: JSONObject.NULL)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        paymentTypesArr.put(obj)
    }
    root.put("paymentTypes", paymentTypesArr)

    val orderPaymentsArr = JSONArray()
    for (r in data.orderPayments) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("orderId", r.orderId)
        obj.put("paymentTypeId", r.paymentTypeId ?: JSONObject.NULL)
        obj.put("amount", r.amount)
        obj.put("typeName", r.typeName)
        obj.put("accountingKind", r.accountingKind)
        obj.put("countsAsPaid", r.countsAsPaid)
        obj.put("createdAt", r.createdAt)
        obj.put("uuid", r.uuid)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        orderPaymentsArr.put(obj)
    }
    root.put("orderPayments", orderPaymentsArr)

    val customerPaymentAllocationsArr = JSONArray()
    for (r in data.customerPaymentAllocations) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("customerPaymentId", r.customerPaymentId)
        obj.put("orderId", r.orderId)
        obj.put("amount", r.amount)
        obj.put("createdAt", r.createdAt)
        obj.put("uuid", r.uuid)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        customerPaymentAllocationsArr.put(obj)
    }
    root.put("customerPaymentAllocations", customerPaymentAllocationsArr)

    val customerGroupsArr = JSONArray()
    for (r in data.customerGroups) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("name", r.name)
        obj.put("isActive", r.isActive)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        customerGroupsArr.put(obj)
    }
    root.put("customerGroups", customerGroupsArr)

    val loyaltyTiersArr = JSONArray()
    for (r in data.loyaltyTiers) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("name", r.name)
        obj.put("minPoints", r.minPoints)
        obj.put("earnMultiplierBasisPoints", r.earnMultiplierBasisPoints)
        obj.put("isActive", r.isActive)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        loyaltyTiersArr.put(obj)
    }
    root.put("loyaltyTiers", loyaltyTiersArr)

    val tableClaimsArr = JSONArray()
    for (r in data.tableClaims) {
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("tableNumber", r.tableNumber)
        obj.put("deviceId", r.deviceId)
        obj.put("claimedAt", r.claimedAt)
        obj.put("expiresAt", r.expiresAt)
        obj.put("releasedAt", r.releasedAt ?: JSONObject.NULL)
        obj.put("deletedAt", r.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", r.updatedAt)
        obj.put("uuid", r.uuid)
        tableClaimsArr.put(obj)
    }
    root.put("tableClaims", tableClaimsArr)
}

internal fun readGapPlanTables(root: JSONObject): GapPlanTables =
    GapPlanTables(
        promotions = readPromotions(root),
        promotionItems = readPromotionItems(root),
        customerDiscounts = readCustomerDiscounts(root),
        priceLists = readPriceLists(root),
        priceListItems = readPriceListItems(root),
        paymentTypes = readPaymentTypes(root),
        orderPayments = readOrderPayments(root),
        customerPaymentAllocations = readCustomerPaymentAllocations(root),
        customerGroups = readCustomerGroups(root),
        loyaltyTiers = readLoyaltyTiers(root),
        tableClaims = readTableClaims(root),
    )

private fun readPromotions(root: JSONObject): List<PromotionEntity> {
    val arr = root.optJSONArray("promotions") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        PromotionEntity(
            id = obj.optLong("id", 0L),
            name = obj.optString("name", ""),
            isActive = obj.optBoolean("isActive", true),
            startAt = optLongOrNull(obj, "startAt"),
            endAt = optLongOrNull(obj, "endAt"),
            daysMask = obj.optInt("daysMask", ALL_WEEK_DAYS_MASK),
            dailyStartMinute = optNonNegativeIntOrNull(obj, "dailyStartMinute"),
            dailyEndMinute = optNonNegativeIntOrNull(obj, "dailyEndMinute"),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readPromotionItems(root: JSONObject): List<PromotionItemEntity> {
    val arr = root.optJSONArray("promotionItems") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        PromotionItemEntity(
            id = obj.optLong("id", 0L),
            promotionId = obj.optLong("promotionId", 0L),
            productId = optLongOrNull(obj, "productId"),
            categoryId = optLongOrNull(obj, "categoryId"),
            effectKind = DbValues.matchOrFallback(obj.optString("effectKind", ""), PromotionEffectKinds.ALL, PromotionEffectKinds.PERCENT),
            effectValue = obj.optLong("effectValue", 0L),
            quantityMode =
                DbValues.matchOrFallback(obj.optString("quantityMode", ""), PromotionQuantityModes.ALL, PromotionQuantityModes.NONE),
            minQtyMilli = obj.optLong("minQtyMilli", 0L),
            buyQtyMilli = obj.optLong("buyQtyMilli", 0L),
            getQtyMilli = obj.optLong("getQtyMilli", 0L),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readCustomerDiscounts(root: JSONObject): List<CustomerDiscountEntity> {
    val arr = root.optJSONArray("customerDiscounts") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        CustomerDiscountEntity(
            id = obj.optLong("id", 0L),
            customerId = optLongOrNull(obj, "customerId"),
            groupId = optLongOrNull(obj, "groupId"),
            productId = optLongOrNull(obj, "productId"),
            categoryId = optLongOrNull(obj, "categoryId"),
            percentBasisPoints = obj.optLong("percentBasisPoints", 0L),
            isActive = obj.optBoolean("isActive", true),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readPriceLists(root: JSONObject): List<PriceListEntity> {
    val arr = root.optJSONArray("priceLists") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        PriceListEntity(
            id = obj.optLong("id", 0L),
            name = obj.optString("name", ""),
            allowPromotions = obj.optBoolean("allowPromotions", true),
            isActive = obj.optBoolean("isActive", true),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readPriceListItems(root: JSONObject): List<PriceListItemEntity> {
    val arr = root.optJSONArray("priceListItems") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        PriceListItemEntity(
            id = obj.optLong("id", 0L),
            priceListId = obj.optLong("priceListId", 0L),
            productId = obj.optLong("productId", 0L),
            unitPrice = obj.optLong("unitPrice", 0L),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readPaymentTypes(root: JSONObject): List<PaymentType> {
    val arr = root.optJSONArray("paymentTypes") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        PaymentType(
            id = obj.optLong("id", 0L),
            name = obj.optString("name", ""),
            iconKey = obj.optString("iconKey", ""),
            accountingKind =
                DbValues.matchOrFallback(obj.optString("accountingKind", ""), PaymentAccountingKinds.ALL, PaymentAccountingKinds.OTHER),
            countsAsPaid = obj.optBoolean("countsAsPaid", true),
            allowsChange = obj.optBoolean("allowsChange", false),
            sortOrder = obj.optInt("sortOrder", 0),
            isActive = obj.optBoolean("isActive", true),
            systemKey = optStringOrNull(obj, "systemKey"),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readOrderPayments(root: JSONObject): List<OrderPayment> {
    val arr = root.optJSONArray("orderPayments") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        OrderPayment(
            id = obj.optLong("id", 0L),
            orderId = obj.optLong("orderId", 0L),
            paymentTypeId = optLongOrNull(obj, "paymentTypeId"),
            amount = obj.optLong("amount", 0L),
            typeName = obj.optString("typeName", ""),
            accountingKind =
                DbValues.matchOrFallback(obj.optString("accountingKind", ""), PaymentAccountingKinds.ALL, PaymentAccountingKinds.OTHER),
            countsAsPaid = obj.optBoolean("countsAsPaid", true),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
            deletedAt = optLongOrNull(obj, "deletedAt"),
        )
    }
}

private fun readCustomerPaymentAllocations(root: JSONObject): List<CustomerPaymentAllocation> {
    val arr = root.optJSONArray("customerPaymentAllocations") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        CustomerPaymentAllocation(
            id = obj.optLong("id", 0L),
            customerPaymentId = obj.optLong("customerPaymentId", 0L),
            orderId = obj.optLong("orderId", 0L),
            amount = obj.optLong("amount", 0L),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
            deletedAt = optLongOrNull(obj, "deletedAt"),
        )
    }
}

private fun readCustomerGroups(root: JSONObject): List<CustomerGroup> {
    val arr = root.optJSONArray("customerGroups") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        CustomerGroup(
            id = obj.optLong("id", 0L),
            name = obj.optString("name", ""),
            isActive = obj.optBoolean("isActive", true),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readLoyaltyTiers(root: JSONObject): List<LoyaltyTier> {
    val arr = root.optJSONArray("loyaltyTiers") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        LoyaltyTier(
            id = obj.optLong("id", 0L),
            name = obj.optString("name", ""),
            minPoints = obj.optInt("minPoints", 0),
            earnMultiplierBasisPoints =
                obj.optLong("earnMultiplierBasisPoints", DEFAULT_LOYALTY_EARN_MULTIPLIER),
            isActive = obj.optBoolean("isActive", true),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}

private fun readTableClaims(root: JSONObject): List<TableClaim> {
    val arr = root.optJSONArray("tableClaims") ?: return emptyList()
    return List(arr.length()) { i ->
        val obj = arr.getJSONObject(i)
        TableClaim(
            id = obj.optLong("id", 0L),
            tableNumber = obj.optString("tableNumber", ""),
            deviceId = obj.optString("deviceId", ""),
            claimedAt = obj.optLong("claimedAt", System.currentTimeMillis()),
            expiresAt = obj.optLong("expiresAt", 0L),
            releasedAt = optLongOrNull(obj, "releasedAt"),
            deletedAt = optLongOrNull(obj, "deletedAt"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            uuid = optUuid(obj),
        )
    }
}
