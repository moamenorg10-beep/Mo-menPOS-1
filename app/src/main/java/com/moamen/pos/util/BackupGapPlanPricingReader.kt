package com.moamen.pos.util

import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.DbValues
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEffectKinds
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import org.json.JSONObject

private const val ALL_WEEK_DAYS_MASK = 127

internal fun readPromotions(root: JSONObject): List<PromotionEntity> {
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

internal fun readPromotionItems(root: JSONObject): List<PromotionItemEntity> {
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

internal fun readCustomerDiscounts(root: JSONObject): List<CustomerDiscountEntity> {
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

internal fun readPriceLists(root: JSONObject): List<PriceListEntity> {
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

internal fun readPriceListItems(root: JSONObject): List<PriceListItemEntity> {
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
