package com.moamen.pos.util

import com.moamen.pos.data.model.CustomerGroup
import com.moamen.pos.data.model.CustomerPaymentAllocation
import com.moamen.pos.data.model.LoyaltyTier
import com.moamen.pos.data.model.OrderPayment
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.data.model.TableClaim
import org.json.JSONArray

internal fun paymentTypesToJson(rows: List<PaymentType>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("name", r.name)
        put("iconKey", r.iconKey)
        put("accountingKind", r.accountingKind)
        put("countsAsPaid", r.countsAsPaid)
        put("allowsChange", r.allowsChange)
        put("sortOrder", r.sortOrder)
        put("isActive", r.isActive)
        putNullable("systemKey", r.systemKey)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }

internal fun orderPaymentsToJson(rows: List<OrderPayment>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("orderId", r.orderId)
        putNullable("paymentTypeId", r.paymentTypeId)
        put("amount", r.amount)
        put("typeName", r.typeName)
        put("accountingKind", r.accountingKind)
        put("countsAsPaid", r.countsAsPaid)
        put("createdAt", r.createdAt)
        put("uuid", r.uuid)
        putNullable("deletedAt", r.deletedAt)
    }

internal fun customerPaymentAllocationsToJson(rows: List<CustomerPaymentAllocation>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("customerPaymentId", r.customerPaymentId)
        put("orderId", r.orderId)
        put("amount", r.amount)
        put("createdAt", r.createdAt)
        put("uuid", r.uuid)
        putNullable("deletedAt", r.deletedAt)
    }

internal fun customerGroupsToJson(rows: List<CustomerGroup>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("name", r.name)
        put("isActive", r.isActive)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }

internal fun loyaltyTiersToJson(rows: List<LoyaltyTier>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("name", r.name)
        put("minPoints", r.minPoints)
        put("earnMultiplierBasisPoints", r.earnMultiplierBasisPoints)
        put("isActive", r.isActive)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }

internal fun tableClaimsToJson(rows: List<TableClaim>): JSONArray =
    rows.toJsonArray { r ->
        put("id", r.id)
        put("tableNumber", r.tableNumber)
        put("deviceId", r.deviceId)
        put("claimedAt", r.claimedAt)
        put("expiresAt", r.expiresAt)
        putNullable("releasedAt", r.releasedAt)
        putNullable("deletedAt", r.deletedAt)
        put("updatedAt", r.updatedAt)
        put("uuid", r.uuid)
    }
