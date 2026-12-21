package com.moamen.pos.util

import com.moamen.pos.util.BackupHelper.FullBackupData
import org.json.JSONObject

object BackupRestorer {
    fun parseFullBackupJson(
        jsonString: String,
        requireAllSections: Boolean,
    ): FullBackupData {
        val root = JSONObject(jsonString)
        val version = root.optInt("version", -1) // الغياب يُرفض (لا افتراض صيغة)
        BackupValidator.requireSupportedVersion(version)
        if (requireAllSections) {
            BackupValidator.requireCompleteSections(root)
        }
        val appName = root.optString("appName", "Mo'men POS")
        val timestamp = root.optLong("timestamp", System.currentTimeMillis())
        val createdAt = root.optString("createdAt", "")

        val stockItems = readStockItems(root)
        val catalog = readCategoriesAndProducts(root)
        val recipes = readRecipes(root)
        val orders = readOrders(root)
        val orderItems = readOrderItems(root)
        val orderItemIngredients = readOrderItemIngredients(root)
        val expenses = readExpenses(root)
        val cashTx = readCashTx(root)
        val customers = readCustomers(root)
        val customerPayments = readCustomerPayments(root)
        val customerPhones = readCustomerPhones(root)
        val customerAddresses = readCustomerAddresses(root)
        val suppliers = readSuppliers(root)
        val purchaseInvoices = readPurchaseInvoices(root)
        val purchaseItems = readPurchaseItems(root)
        val returnTransactions = readReturnTransactions(root)
        val returnItems = readReturnItems(root)
        val shifts = readShifts(root)
        val users = readUsers(root)
        val heldInvoices = readHeldInvoices(root)
        val heldInvoiceItems = readHeldInvoiceItems(root)
        val productAddons = readProductAddons(root)
        val stockMovements = readStockMovements(root)
        val stockBatches = readStockBatches(root)
        val productAttributes = readProductAttributes(root)
        val productAttributeValues = readProductAttributeValues(root)
        val productVariants = readProductVariants(root)
        val variantRecipes = readVariantRecipes(root)
        val variantAttributeValues = readVariantAttributeValues(root)
        val unitConversions = readUnitConversions(root)
        val taxRates = readTaxRates(root)
        val purchaseReturnTransactions = readPurchaseReturnTransactions(root)
        val purchaseReturnItems = readPurchaseReturnItems(root)
        val auditLogs = readAuditLogs(root)
        val stockCounts = readStockCounts(root)
        val stockCountLines = readStockCountLines(root)
        val gapPlan = readGapPlanTables(root)
        val productBarcodes = readProductBarcodes(root)

        return FullBackupData(
            version = version,
            appName = appName,
            timestamp = timestamp,
            createdAtFormatted = createdAt,
            stockItems = stockItems,
            products = catalog.products,
            recipes = recipes,
            orders = orders,
            orderItems = orderItems,
            expenses = expenses,
            cashTransactions = cashTx,
            customers = customers,
            suppliers = suppliers,
            purchaseInvoices = purchaseInvoices,
            purchaseItems = purchaseItems,
            returnTransactions = returnTransactions,
            returnItems = returnItems,
            shifts = shifts,
            users = users,
            heldInvoices = heldInvoices,
            heldInvoiceItems = heldInvoiceItems,
            orderItemIngredients = orderItemIngredients,
            productAddons = productAddons,
            stockMovements = stockMovements,
            stockBatches = stockBatches,
            categories = catalog.categories,
            productAttributes = productAttributes,
            productAttributeValues = productAttributeValues,
            productVariants = productVariants,
            variantAttributeValues = variantAttributeValues,
            variantRecipes = variantRecipes,
            unitConversions = unitConversions,
            taxRates = taxRates,
            customerPayments = customerPayments,
            customerPhones = customerPhones,
            customerAddresses = customerAddresses,
            purchaseReturnTransactions = purchaseReturnTransactions,
            purchaseReturnItems = purchaseReturnItems,
            auditLogs = auditLogs,
            stockCounts = stockCounts,
            stockCountLines = stockCountLines,
            gapPlan = gapPlan,
            productBarcodes = productBarcodes,
        )
    }
}
