package com.moamen.pos.util

import com.moamen.pos.data.model.CustomerGroup
import com.moamen.pos.data.model.CustomerPaymentAllocation
import com.moamen.pos.data.model.DbValues
import com.moamen.pos.data.model.GapPlanTables
import com.moamen.pos.data.model.LoyaltyTier
import com.moamen.pos.data.model.OrderPayment
import com.moamen.pos.data.model.PaymentAccountingKinds
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.data.model.TableClaim
import org.json.JSONObject

private const val DEFAULT_LOYALTY_EARN_MULTIPLIER = 10000L

/** نسخ جداول خطة سد فجوات Aronium (انظر [GapPlanTables]). الأقسام اختيارية في النسخ القديمة فتُقرأ فارغة. */
internal fun appendGapPlanTablesSections(
    root: JSONObject,
    data: GapPlanTables,
) {
    root.put("promotions", promotionsToJson(data.promotions))
    root.put("promotionItems", promotionItemsToJson(data.promotionItems))
    root.put("customerDiscounts", customerDiscountsToJson(data.customerDiscounts))
    root.put("priceLists", priceListsToJson(data.priceLists))
    root.put("priceListItems", priceListItemsToJson(data.priceListItems))
    root.put("paymentTypes", paymentTypesToJson(data.paymentTypes))
    root.put("orderPayments", orderPaymentsToJson(data.orderPayments))
    root.put("customerPaymentAllocations", customerPaymentAllocationsToJson(data.customerPaymentAllocations))
    root.put("customerGroups", customerGroupsToJson(data.customerGroups))
    root.put("loyaltyTiers", loyaltyTiersToJson(data.loyaltyTiers))
    root.put("tableClaims", tableClaimsToJson(data.tableClaims))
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
