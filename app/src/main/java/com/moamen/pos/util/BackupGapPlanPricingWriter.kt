package com.moamen.pos.util

import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import org.json.JSONArray

internal fun promotionsToJson(rows: List<PromotionEntity>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("name", r.name)
        put("isActive", r.isActive)
        putNullable("startAt", r.startAt)
        putNullable("endAt", r.endAt)
        put("daysMask", r.daysMask)
        putNullable("dailyStartMinute", r.dailyStartMinute)
        putNullable("dailyEndMinute", r.dailyEndMinute)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }

internal fun promotionItemsToJson(rows: List<PromotionItemEntity>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("promotionId", r.promotionId)
        putNullable("productId", r.productId)
        putNullable("categoryId", r.categoryId)
        put("effectKind", r.effectKind)
        put("effectValue", r.effectValue)
        put("quantityMode", r.quantityMode)
        put("minQtyMilli", r.minQtyMilli)
        put("buyQtyMilli", r.buyQtyMilli)
        put("getQtyMilli", r.getQtyMilli)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }

internal fun customerDiscountsToJson(rows: List<CustomerDiscountEntity>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        putNullable("customerId", r.customerId)
        putNullable("groupId", r.groupId)
        putNullable("productId", r.productId)
        putNullable("categoryId", r.categoryId)
        put("percentBasisPoints", r.percentBasisPoints)
        put("isActive", r.isActive)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }

internal fun priceListsToJson(rows: List<PriceListEntity>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("name", r.name)
        put("allowPromotions", r.allowPromotions)
        put("isActive", r.isActive)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }

internal fun priceListItemsToJson(rows: List<PriceListItemEntity>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("priceListId", r.priceListId)
        put("productId", r.productId)
        put("unitPrice", r.unitPrice)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }
