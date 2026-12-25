package com.moamen.pos.util

import com.moamen.pos.util.BackupHelper.FullBackupData
import org.json.JSONArray
import org.json.JSONObject

internal fun appendCatalogPeopleBackupSections(
    root: JSONObject,
    data: FullBackupData,
) {
    val usersArr = JSONArray()
    for (item in data.users) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("username", item.username)
        obj.put("displayName", item.displayName)
        obj.put(
            "password",
            if (PasswordHasher.isHashed(item.passwordHash)) item.passwordHash else PasswordHasher.hash(item.passwordHash),
        )
        obj.put("role", item.role)
        obj.put("canAccessPos", item.canAccessPos)
        obj.put("canAccessInventory", item.canAccessInventory)
        obj.put("canAccessReports", item.canAccessReports)
        obj.put("canAccessPurchases", item.canAccessPurchases)
        obj.put("canAccessExpenses", item.canAccessExpenses)
        obj.put("canAccessCashSafe", item.canAccessCashSafe)
        obj.put("canAccessReturns", item.canAccessReturns)
        obj.put("canAccessRecipes", item.canAccessRecipes)
        obj.put("canAccessShifts", item.canAccessShifts)
        obj.put("canAccessSettings", item.canAccessSettings)
        obj.put("canManageUsers", item.canManageUsers)
        obj.put("canSellOnCredit", item.canSellOnCredit)
        obj.put("isActive", item.isActive)
        obj.put("createdAt", item.createdAt)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        obj.put("hlc", item.hlc)
        obj.put("actionPermissions", item.actionPermissions ?: JSONObject.NULL)
        usersArr.put(obj)
    }
    root.put("users", usersArr)

    val heldInvoicesArr = JSONArray()
    for (item in data.heldInvoices) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("referenceNote", item.referenceNote)
        obj.put("orderType", item.orderType)
        obj.put("deliveryFee", item.deliveryFee)
        obj.put("discountType", item.discountType)
        obj.put("discountValue", item.discountValue)
        obj.put("customerId", item.customerId ?: JSONObject.NULL)
        obj.put("customerName", item.customerName)
        obj.put("customerPhone", item.customerPhone)
        obj.put("customerAddress", item.customerAddress)
        obj.put("createdAt", item.createdAt)
        obj.put("tableNumber", item.tableNumber ?: JSONObject.NULL)
        obj.put("prepSecondsOverride", item.prepSecondsOverride ?: JSONObject.NULL)
        obj.put("isWholesale", item.isWholesale)
        heldInvoicesArr.put(obj)
    }
    root.put("heldInvoices", heldInvoicesArr)

    val heldInvoiceItemsArr = JSONArray()
    for (item in data.heldInvoiceItems) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("heldInvoiceId", item.heldInvoiceId)
        obj.put("productId", item.productId)
        obj.put("quantity", item.quantity)
        obj.put("itemDiscountType", item.itemDiscountType)
        obj.put("itemDiscountValue", item.itemDiscountValue)
        obj.put("itemNote", item.itemNote)
        obj.put("addonIds", item.addonIds)
        obj.put("variantId", item.variantId ?: JSONObject.NULL)
        obj.put("variantName", item.variantName)
        obj.put("kitchenBatch", item.kitchenBatch)
        obj.put("kitchenStatus", item.kitchenStatus)
        obj.put("kitchenSentAt", item.kitchenSentAt ?: JSONObject.NULL)
        obj.put("kitchenReadyAt", item.kitchenReadyAt ?: JSONObject.NULL)
        obj.put("kitchenCancelledAt", item.kitchenCancelledAt ?: JSONObject.NULL)
        obj.put("manualUnitPrice", item.manualUnitPrice ?: JSONObject.NULL)
        heldInvoiceItemsArr.put(obj)
    }
    root.put("heldInvoiceItems", heldInvoiceItemsArr)

    val productAddonsArr = JSONArray()
    for (item in data.productAddons) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("name", item.name)
        obj.put("categoryName", item.categoryName)
        obj.put("price", item.price)
        obj.put("costPrice", item.costPrice)
        obj.put("isAvailable", item.isAvailable)
        obj.put("linkedStockItemId", item.linkedStockItemId ?: JSONObject.NULL)
        obj.put("linkedStockItemQty", item.linkedStockItemQty)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        productAddonsArr.put(obj)
    }
    root.put("productAddons", productAddonsArr)

    val productAttributesArr = JSONArray()
    for (item in data.productAttributes) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("name", item.name)
        obj.put("sortOrder", item.sortOrder)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        productAttributesArr.put(obj)
    }
    root.put("productAttributes", productAttributesArr)

    val productAttributeValuesArr = JSONArray()
    for (item in data.productAttributeValues) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("attributeId", item.attributeId)
        obj.put("value", item.value)
        obj.put("sortOrder", item.sortOrder)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        productAttributeValuesArr.put(obj)
    }
    root.put("productAttributeValues", productAttributeValuesArr)

    val productVariantsArr = JSONArray()
    for (item in data.productVariants) {
        productVariantsArr.put(
            JSONObject()
                .put("id", item.id)
                .put("productId", item.productId)
                .put("name", item.name)
                .put("combinationKey", item.combinationKey)
                .put("barcode", item.barcode)
                .put("price", item.price ?: JSONObject.NULL)
                .put("wholesalePrice", item.wholesalePrice ?: JSONObject.NULL)
                .put("stockItemId", item.stockItemId ?: JSONObject.NULL)
                .put("isActive", item.isActive)
                .put("sortOrder", item.sortOrder)
                .put("stockMode", item.stockMode)
                .put("linkedStockItemId", item.linkedStockItemId ?: JSONObject.NULL)
                .put("linkedStockItemQty", item.linkedStockItemQty)
                .put("uuid", item.uuid)
                .put("deletedAt", item.deletedAt ?: JSONObject.NULL)
                .put("updatedAt", item.updatedAt)
                .put("hlc", item.hlc),
        )
    }
    root.put("productVariants", productVariantsArr)

    val variantRecipesArr = JSONArray()
    for (item in data.variantRecipes) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("variantId", item.variantId)
        obj.put("stockItemId", item.stockItemId)
        obj.put("quantityRequired", item.quantityRequired)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        variantRecipesArr.put(obj)
    }
    root.put("variantRecipes", variantRecipesArr)

    val variantAttributeValuesArr = JSONArray()
    for (item in data.variantAttributeValues) {
        val obj = JSONObject()
        obj.put("variantId", item.variantId)
        obj.put("valueId", item.valueId)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        variantAttributeValuesArr.put(obj)
    }
    root.put("variantAttributeValues", variantAttributeValuesArr)
}

internal fun appendStockAuditBackupSections(
    root: JSONObject,
    data: FullBackupData,
) {
    val movementsArr = JSONArray()
    for (item in data.stockMovements) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("itemId", item.itemId)
        obj.put("type", item.type)
        obj.put("qtyDelta", item.qtyDelta)
        obj.put("unitCost", item.unitCostMilli)
        obj.put("balanceAfter", item.balanceAfter)
        obj.put("refType", item.refType)
        obj.put("refId", item.refId)
        obj.put("batchId", item.batchId ?: JSONObject.NULL)
        obj.put("note", item.note)
        obj.put("userId", item.userId ?: JSONObject.NULL)
        obj.put("createdAt", item.createdAt)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("refUuid", item.refUuid ?: JSONObject.NULL)
        obj.put("deviceId", item.deviceId ?: JSONObject.NULL)
        obj.put("branchId", item.branchId ?: JSONObject.NULL)
        movementsArr.put(obj)
    }
    root.put("stockMovements", movementsArr)

    val batchesArr = JSONArray()
    for (item in data.stockBatches) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("itemId", item.itemId)
        obj.put("batchNumber", item.batchNumber)
        obj.put("expiryDate", item.expiryDate)
        obj.put("qtyRemaining", item.qtyRemaining)
        obj.put("unitCost", item.unitCostMilli)
        obj.put("receivedAt", item.receivedAt)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        batchesArr.put(obj)
    }
    root.put("stockBatches", batchesArr)

    val categoriesArr = JSONArray()
    for (item in data.categories) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("uuid", item.uuid)
        obj.put("name", item.name)
        obj.put("defaultTrackingMode", item.defaultTrackingMode)
        obj.put("allowDecimalQty", item.allowDecimalQty)
        obj.put("hasAddons", item.hasAddons)
        obj.put("sortOrder", item.sortOrder)
        obj.put("parentId", item.parentId ?: JSONObject.NULL)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        obj.put("hlc", item.hlc)
        categoriesArr.put(obj)
    }
    root.put("categories", categoriesArr)

    val unitConversionsArr = JSONArray()
    for (item in data.unitConversions) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("stockItemId", item.stockItemId)
        obj.put("unitName", item.unitName)
        obj.put("conversionFactor", item.conversionFactor)
        obj.put("barcode", item.barcode)
        obj.put("defaultSalePrice", item.defaultSalePrice)
        obj.put("defaultPurchaseCost", item.defaultPurchaseCost)
        obj.put("isActive", item.isActive)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        unitConversionsArr.put(obj)
    }
    root.put("unitConversions", unitConversionsArr)

    val taxRatesArr = JSONArray()
    for (item in data.taxRates) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("name", item.name)
        obj.put("kind", item.kind)
        obj.put("rateValue", item.rateValue)
        obj.put("isDefault", item.isDefault)
        obj.put("isActive", item.isActive)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        obj.put("updatedAt", item.updatedAt)
        obj.put("uuid", item.uuid)
        taxRatesArr.put(obj)
    }
    root.put("taxRates", taxRatesArr)

    // المرحلة 7-ب: مرتجع المشتريات وسجل التدقيق
    val purchaseReturnsArr = JSONArray()
    for (item in data.purchaseReturnTransactions) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("returnNumber", item.returnNumber)
        obj.put("purchaseInvoiceId", item.purchaseInvoiceId)
        obj.put("invoiceNumber", item.invoiceNumber)
        obj.put("supplierId", item.supplierId)
        obj.put("supplierName", item.supplierName)
        obj.put("totalAmount", item.totalAmount)
        obj.put("reason", item.reason)
        obj.put("refundMethod", item.refundMethod)
        obj.put("shiftId", item.shiftId ?: JSONObject.NULL)
        obj.put("userId", item.userId ?: JSONObject.NULL)
        obj.put("createdAt", item.createdAt)
        obj.put("deviceId", item.deviceId ?: JSONObject.NULL)
        obj.put("seq", item.seq ?: JSONObject.NULL)
        obj.put("branchId", item.branchId ?: JSONObject.NULL)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        purchaseReturnsArr.put(obj)
    }
    root.put("purchaseReturnTransactions", purchaseReturnsArr)

    val purchaseReturnItemsArr = JSONArray()
    for (item in data.purchaseReturnItems) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("purchaseReturnId", item.purchaseReturnId)
        obj.put("purchaseItemId", item.purchaseItemId)
        obj.put("stockItemId", item.stockItemId)
        obj.put("itemName", item.itemName)
        obj.put("unit", item.unit)
        obj.put("quantity", item.quantity)
        obj.put("unitCost", item.unitCostMilli)
        obj.put("totalCost", item.totalCost)
        obj.put("batchNumber", item.batchNumber)
        obj.put("uuid", item.uuid)
        obj.put("deletedAt", item.deletedAt ?: JSONObject.NULL)
        purchaseReturnItemsArr.put(obj)
    }
    root.put("purchaseReturnItems", purchaseReturnItemsArr)

    val auditArr = JSONArray()
    for (item in data.auditLogs) {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("action", item.action)
        obj.put("entityType", item.entityType)
        obj.put("entityId", item.entityId ?: JSONObject.NULL)
        obj.put("userId", item.userId ?: JSONObject.NULL)
        obj.put("userName", item.userName)
        obj.put("beforeValue", item.beforeValue ?: JSONObject.NULL)
        obj.put("afterValue", item.afterValue ?: JSONObject.NULL)
        obj.put("details", item.details)
        obj.put("shiftId", item.shiftId ?: JSONObject.NULL)
        obj.put("deviceId", item.deviceId ?: JSONObject.NULL)
        obj.put("branchId", item.branchId ?: JSONObject.NULL)
        obj.put("createdAt", item.createdAt)
        obj.put("uuid", item.uuid)
        auditArr.put(obj)
    }
    root.put("auditLog", auditArr)
}
