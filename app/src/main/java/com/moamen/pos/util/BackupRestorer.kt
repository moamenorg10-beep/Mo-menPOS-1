package com.moamen.pos.util

import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.model.AuditLog
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftStatus
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.data.model.VariantAttributeValue
import com.moamen.pos.data.model.VariantRecipe
import com.moamen.pos.data.model.VariantStockMode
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

        fun optMoney(
            obj: JSONObject,
            key: String,
            default: Long = 0L,
        ): Long {
            if (!obj.has(key)) return default
            return obj.optLong(key, default)
        }

        fun optQty(
            obj: JSONObject,
            key: String,
            default: Long = 0L,
        ): Long {
            if (!obj.has(key)) return default
            return obj.optLong(key, default)
        }

        // المرحلة 3-ب: الباركود الفارغ أو الغائب أو null يصير NULL (القيد الفريد يرفض "" المتكرر).
        fun optBarcode(obj: JSONObject): String? = if (obj.isNull("barcode")) null else Barcodes.normalize(obj.optString("barcode", ""))

        // أعمدة الترقيم (deviceId, seq): قابلة لـ null (صفوف بلا ترقيم).
        fun optDeviceId(obj: JSONObject): String? = if (obj.isNull("deviceId")) null else obj.optString("deviceId", "").ifBlank { null }

        fun optSeq(obj: JSONObject): Long? = if (obj.isNull("seq")) null else obj.optLong("seq")

        // رقم المستند الفارغ/الغائب في نسخة قديمة يأخذ بديلاً مشتقاً من المعرّف كي لا يتكرر "" أو "ORD-000" (القيد الفريد).
        fun numberOr(
            obj: JSONObject,
            key: String,
            prefix: String,
        ): String = obj.optString(key, "").ifBlank { "$prefix-${obj.optLong("id", 0)}" }

        // المرحلة 7-ب: أعمدة المرحلة 5 (uuid وdeletedAt...). الغائب أو null يصير null؛ والـ uuid الغائب يُولَّد جديداً.
        fun optLongOrNull(
            obj: JSONObject,
            key: String,
        ): Long? = if (!obj.has(key) || obj.isNull(key)) null else obj.optLong(key)

        fun optStringOrNull(
            obj: JSONObject,
            key: String,
        ): String? = if (!obj.has(key) || obj.isNull(key)) null else obj.optString(key, "").ifBlank { null }

        fun optUuid(obj: JSONObject): String =
            optStringOrNull(obj, "uuid") ?: java.util.UUID
                .randomUUID()
                .toString()

        fun optUnitCost(
            obj: JSONObject,
            key: String,
            default: Long = 0L,
        ): Long {
            if (!obj.has(key)) return default
            return obj.optLong(key, default)
        }

        val stockItems = mutableListOf<StockItem>()
        val stockItemsArr = root.optJSONArray("stockItems")
        if (stockItemsArr != null) {
            for (i in 0 until stockItemsArr.length()) {
                val obj = stockItemsArr.getJSONObject(i)
                stockItems.add(
                    StockItem(
                        id = obj.optLong("id", 0),
                        name = obj.optString("name", ""),
                        unit = obj.optString("unit", "قطعة"),
                        costPerUnitMilli = optUnitCost(obj, "costPerUnit"),
                        stockQuantity = optQty(obj, "stockQuantity"),
                        minStockAlert = optQty(obj, "minStockAlert"),
                        itemType = obj.optString("itemType", "RAW"),
                        trackingMode = obj.optString("trackingMode", "SIMPLE"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        hlc = obj.optLong("hlc", 0L),
                        // نسخ قديمة بلا الحقل أو بقيمة null → «بدون تصنيف»
                        category = if (obj.isNull("category")) "" else StockCategories.clean(obj.optString("category", "")),
                    ),
                )
            }
        }

        // الفئات أولاً: المنتجات تشير إليها بالمعرّف (والنسخ القديمة بالاسم فتُحوَّل أدناه)
        val parsedCategories = mutableListOf<Category>()
        val categoriesArr = root.optJSONArray("categories")
        if (categoriesArr != null) {
            for (i in 0 until categoriesArr.length()) {
                val obj = categoriesArr.getJSONObject(i)
                val catName = CategoryNames.clean(obj.optString("name", ""))
                if (catName.isEmpty()) continue
                parsedCategories.add(
                    Category(
                        id = obj.optLong("id", 0),
                        uuid =
                            obj.optString("uuid", "").ifBlank {
                                java.util.UUID
                                    .randomUUID()
                                    .toString()
                            },
                        name = catName,
                        defaultTrackingMode = obj.optString("defaultTrackingMode", "SIMPLE"),
                        allowDecimalQty = obj.optBoolean("allowDecimalQty", false),
                        hasAddons = obj.optBoolean("hasAddons", false),
                        sortOrder = obj.optInt("sortOrder", 0),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        hlc = obj.optLong("hlc", 0L),
                    ),
                )
            }
        }
        // فرادة الاسم (غير حساسة للحالة): تبقى الأقدم (الأصغر id) ويُعاد توجيه معرّفات المكررة إليها
        val categories = mutableListOf<Category>()
        val categoryRemap = mutableMapOf<Long, Long>()
        for (c in parsedCategories.sortedBy { it.id }) {
            val existing = categories.firstOrNull { CategoryNames.key(it.name) == CategoryNames.key(c.name) }
            if (existing == null) categories.add(c) else categoryRemap[c.id] = existing.id
        }
        var nextCategoryId = (categories.maxOfOrNull { it.id } ?: 0L) + 1L

        /** يحوّل قيمة categoryId الخام: رقم (v23+) أو اسم نصي (v21-22) أو null. */
        fun resolveProductCategory(raw: Any?): Long? {
            if (raw == null || raw == JSONObject.NULL) return null
            if (raw is Number) {
                val id = raw.toLong()
                if (id <= 0L) return null
                return categoryRemap[id] ?: id
            }
            val legacyName = CategoryNames.clean(raw.toString())
            if (legacyName.isEmpty()) return null
            val found = categories.firstOrNull { CategoryNames.key(it.name) == CategoryNames.key(legacyName) }
            if (found != null) return found.id
            val created = Category(id = nextCategoryId++, name = legacyName)
            categories.add(created)
            return created.id
        }

        val products = mutableListOf<Product>()
        val prodArr = root.optJSONArray("products")
        if (prodArr != null) {
            for (i in 0 until prodArr.length()) {
                val obj = prodArr.getJSONObject(i)
                val catId = resolveProductCategory(obj.opt("categoryId"))
                products.add(
                    Product(
                        id = obj.optLong("id", 0),
                        name = obj.optString("name", ""),
                        categoryId = catId,
                        price = optMoney(obj, "price"),
                        barcode = optBarcode(obj),
                        imageUri = obj.optString("imageUri", ""),
                        description = obj.optString("description", ""),
                        wholesalePrice = optMoney(obj, "wholesalePrice"),
                        unit = obj.optString("unit", "قطعة"),
                        trackingMode = obj.optString("trackingMode", "SIMPLE"),
                        stockItemId = if (obj.has("stockItemId") && obj.getLong("stockItemId") != 0L) obj.getLong("stockItemId") else null,
                        isActive = obj.optBoolean("isActive", true),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        hlc = obj.optLong("hlc", 0L),
                    ),
                )
            }
        }

        val recipes = mutableListOf<Recipe>()
        val recArr = root.optJSONArray("recipes")
        if (recArr != null) {
            for (i in 0 until recArr.length()) {
                val obj = recArr.getJSONObject(i)
                recipes.add(
                    Recipe(
                        id = obj.optLong("id", 0),
                        productId = obj.optLong("productId", 0),
                        stockItemId = obj.optLong("stockItemId", obj.optLong("ingredientId", 0)),
                        quantityRequired = optQty(obj, "quantityRequired"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val orders = mutableListOf<Order>()
        val ordArr = root.optJSONArray("orders")
        if (ordArr != null) {
            for (i in 0 until ordArr.length()) {
                val obj = ordArr.getJSONObject(i)
                val legacyEarnedPoints =
                    if (obj.has("customerId") && !obj.isNull("customerId") && obj.optLong("customerId") > 0L) {
                        (
                            (obj.optLong("totalAmount", 0L) - obj.optLong("taxAmount", 0L) - obj.optLong("deliveryFee", 0L))
                                .coerceAtLeast(0L) / 1000L
                        ).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    } else {
                        0
                    }
                orders.add(
                    Order(
                        id = obj.optLong("id", 0),
                        orderNumber = numberOr(obj, "orderNumber", "ORD"),
                        customerId = if (obj.isNull("customerId")) null else obj.optLong("customerId"),
                        shiftId = if (obj.isNull("shiftId")) null else obj.optLong("shiftId"),
                        totalAmount = optMoney(obj, "totalAmount"),
                        taxAmount = optMoney(obj, "taxAmount"),
                        totalFoodCost = optMoney(obj, "totalFoodCost"),
                        status = OrderStatus.normalize(obj.optString("status", OrderStatus.COMPLETED)),
                        paymentMethod = PaymentMethod.normalize(obj.optString("paymentMethod", PaymentMethod.CASH)),
                        customerName = obj.optString("customerName", "عميل نقدي عام"),
                        customerPhone = obj.optString("customerPhone", ""),
                        customerAddress = obj.optString("customerAddress", ""),
                        orderType = OrderType.normalize(obj.optString("orderType", OrderType.DINE_IN)),
                        deliveryFee = optMoney(obj, "deliveryFee"),
                        discountAmount = optMoney(obj, "discountAmount"),
                        discountType = DiscountType.normalize(obj.optString("discountType", DiscountType.NONE)),
                        discountValue = obj.optDouble("discountValue", 0.0),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        userId = if (obj.isNull("userId")) null else obj.optLong("userId"),
                        pointsEarned = if (obj.has("pointsEarned")) obj.optInt("pointsEarned", 0) else legacyEarnedPoints,
                        pointsRedeemed = obj.optInt("pointsRedeemed", 0),
                        cashPaid = optMoney(obj, "cashPaid"),
                        cardPaid = optMoney(obj, "cardPaid"),
                        qrPaid = optMoney(obj, "qrPaid"),
                        creditAmount = optMoney(obj, "creditAmount"),
                        deviceId = optDeviceId(obj),
                        seq = optSeq(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        cancelledAt = optLongOrNull(obj, "cancelledAt"),
                        cancelledBy = optLongOrNull(obj, "cancelledBy"),
                        cancelReason = optStringOrNull(obj, "cancelReason"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val orderItems = mutableListOf<OrderItem>()
        val ordItemsArr = root.optJSONArray("orderItems")
        if (ordItemsArr != null) {
            for (i in 0 until ordItemsArr.length()) {
                val obj = ordItemsArr.getJSONObject(i)
                orderItems.add(
                    OrderItem(
                        id = obj.optLong("id", 0),
                        orderId = obj.optLong("orderId", 0),
                        productId = obj.optLong("productId", 0),
                        productName = obj.optString("productName", ""),
                        quantity = optQty(obj, "quantity", 1000L),
                        unitPrice = optMoney(obj, "unitPrice"),
                        unitCostQirsh = optMoney(obj, "unitCost"),
                        discountAmount = optMoney(obj, "discountAmount"),
                        discountType = DiscountType.normalize(obj.optString("discountType", DiscountType.NONE)),
                        discountValue = obj.optDouble("discountValue", 0.0),
                        itemNote = obj.optString("itemNote", ""),
                        addonsText = obj.optString("addonsText", ""),
                        variantId = if (obj.isNull("variantId")) null else obj.optLong("variantId"),
                        variantName = obj.optString("variantName", ""),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val orderItemIngredients = mutableListOf<OrderItemIngredient>()
        val orderItemIngredientsArr = root.optJSONArray("orderItemIngredients")
        if (orderItemIngredientsArr != null) {
            for (i in 0 until orderItemIngredientsArr.length()) {
                val obj = orderItemIngredientsArr.getJSONObject(i)
                orderItemIngredients.add(
                    OrderItemIngredient(
                        id = obj.optLong("id", 0),
                        orderItemId = obj.optLong("orderItemId", 0),
                        stockItemId = obj.optLong("stockItemId", obj.optLong("ingredientId", 0)),
                        quantityPerUnit = optQty(obj, "quantityPerUnit"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val expenses = mutableListOf<Expense>()
        val expArr = root.optJSONArray("expenses")
        if (expArr != null) {
            for (i in 0 until expArr.length()) {
                val obj = expArr.getJSONObject(i)
                expenses.add(
                    Expense(
                        id = obj.optLong("id", 0),
                        title = obj.optString("title", ""),
                        amount = optMoney(obj, "amount"),
                        category = obj.optString("category", "عام"),
                        date = obj.optLong("date", System.currentTimeMillis()),
                        notes = obj.optString("notes", ""),
                        shiftId = optLongOrNull(obj, "shiftId"),
                        userId = optLongOrNull(obj, "userId"),
                        supplierId = optLongOrNull(obj, "supplierId"),
                        deviceId = optDeviceId(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val cashTx = mutableListOf<CashTransaction>()
        val cashArr = root.optJSONArray("cashTransactions")
        if (cashArr != null) {
            for (i in 0 until cashArr.length()) {
                val obj = cashArr.getJSONObject(i)
                cashTx.add(
                    CashTransaction(
                        id = obj.optLong("id", 0),
                        type = CashTxType.normalize(obj.optString("type", CashTxType.IN)),
                        amount = optMoney(obj, "amount"),
                        reason = obj.optString("reason", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        category =
                            CashCategory.normalize(
                                optStringOrNull(obj, "category"),
                                // الغائب (ملف مُعدَّل يدوياً): حركة SALE تُصنَّف SALE، والباقي MANUAL
                                if (obj.optString("type", "") == CashTxType.SALE) {
                                    CashCategory.SALE
                                } else {
                                    CashCategory.MANUAL
                                },
                            ),
                        refId = obj.optLong("refId", 0L),
                        shiftId = optLongOrNull(obj, "shiftId"),
                        userId = optLongOrNull(obj, "userId"),
                        deviceId = optDeviceId(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        refUuid = optStringOrNull(obj, "refUuid"),
                    ),
                )
            }
        }

        val customers = mutableListOf<Customer>()
        val custArr = root.optJSONArray("customers")
        if (custArr != null) {
            for (i in 0 until custArr.length()) {
                val obj = custArr.getJSONObject(i)
                customers.add(
                    Customer(
                        id = obj.optLong("id", 0),
                        name = obj.optString("name", ""),
                        phone = obj.optString("phone", ""),
                        points = obj.optInt("points", 0),
                        totalOrders = obj.optInt("totalOrders", 0),
                        address = obj.optString("address", ""),
                        notes = obj.optString("notes", ""),
                        creditBalance = optMoney(obj, "creditBalance"),
                        isActive = obj.optBoolean("isActive", true),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        hlc = obj.optLong("hlc", 0L),
                    ),
                )
            }
        }

        val customerPayments = mutableListOf<CustomerPayment>()
        val customerPaymentsArr = root.optJSONArray("customerPayments")
        if (customerPaymentsArr != null) {
            for (i in 0 until customerPaymentsArr.length()) {
                val obj = customerPaymentsArr.getJSONObject(i)
                customerPayments.add(
                    CustomerPayment(
                        id = obj.optLong("id", 0),
                        customerId = obj.optLong("customerId", 0),
                        amount = optMoney(obj, "amount"),
                        method = obj.optString("method", "نقدي"),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        shiftId = if (obj.isNull("shiftId")) null else obj.optLong("shiftId"),
                        userId = if (obj.isNull("userId")) null else obj.optLong("userId"),
                        deviceId = optDeviceId(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val customerPhones = mutableListOf<CustomerPhone>()
        root.optJSONArray("customerPhones")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                customerPhones.add(
                    CustomerPhone(
                        id = obj.optLong("id", 0),
                        customerId = obj.optLong("customerId", 0),
                        phone = obj.optString("phone", ""),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val customerAddresses = mutableListOf<CustomerAddress>()
        root.optJSONArray("customerAddresses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                customerAddresses.add(
                    CustomerAddress(
                        id = obj.optLong("id", 0),
                        customerId = obj.optLong("customerId", 0),
                        address = obj.optString("address", ""),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val suppliers = mutableListOf<Supplier>()
        val supArr = root.optJSONArray("suppliers")
        if (supArr != null) {
            for (i in 0 until supArr.length()) {
                val obj = supArr.getJSONObject(i)
                suppliers.add(
                    Supplier(
                        id = obj.optLong("id", 0),
                        name = obj.optString("name", ""),
                        category = obj.optString("category", "توريدات عامة"),
                        phone = obj.optString("phone", ""),
                        balance = optMoney(obj, "balance"),
                        email = obj.optString("email", ""),
                        address = obj.optString("address", ""),
                        isActive = obj.optBoolean("isActive", true),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        hlc = obj.optLong("hlc", 0L),
                    ),
                )
            }
        }

        val purchaseInvoices = mutableListOf<PurchaseInvoice>()
        val purchaseInvoicesArr = root.optJSONArray("purchaseInvoices")
        if (purchaseInvoicesArr != null) {
            for (i in 0 until purchaseInvoicesArr.length()) {
                val obj = purchaseInvoicesArr.getJSONObject(i)
                purchaseInvoices.add(
                    PurchaseInvoice(
                        id = obj.optLong("id", 0),
                        invoiceNumber = numberOr(obj, "invoiceNumber", "PUR"),
                        supplierId = obj.optLong("supplierId", 0),
                        supplierName = obj.optString("supplierName", ""),
                        totalAmount = optMoney(obj, "totalAmount"),
                        paidAmount = optMoney(obj, "paidAmount"),
                        paymentType = PurchasePaymentType.normalize(obj.optString("paymentType", PurchasePaymentType.CASH)),
                        paymentStatus = PurchasePaymentStatus.normalize(obj.optString("paymentStatus", PurchasePaymentStatus.PAID)),
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        deviceId = optDeviceId(obj),
                        seq = optSeq(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        cancelledAt = optLongOrNull(obj, "cancelledAt"),
                        cancelledBy = optLongOrNull(obj, "cancelledBy"),
                        cancelReason = optStringOrNull(obj, "cancelReason"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val purchaseItems = mutableListOf<PurchaseItem>()
        val purchaseItemsArr = root.optJSONArray("purchaseItems")
        if (purchaseItemsArr != null) {
            for (i in 0 until purchaseItemsArr.length()) {
                val obj = purchaseItemsArr.getJSONObject(i)
                purchaseItems.add(
                    PurchaseItem(
                        id = obj.optLong("id", 0),
                        purchaseInvoiceId = obj.optLong("purchaseInvoiceId", 0),
                        stockItemId = obj.optLong("stockItemId", obj.optLong("ingredientId", 0)),
                        itemName = obj.optString("itemName", obj.optString("ingredientName", "")),
                        unit = obj.optString("unit", "قطعة"),
                        quantity = optQty(obj, "quantity"),
                        unitCostMilli = optUnitCost(obj, "unitCost"),
                        totalCost = optMoney(obj, "totalCost"),
                        batchNumber = obj.optString("batchNumber", ""),
                        expiryDate = obj.optString("expiryDate", ""),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val returnTransactions = mutableListOf<ReturnTransaction>()
        val returnTransactionsArr = root.optJSONArray("returnTransactions")
        if (returnTransactionsArr != null) {
            for (i in 0 until returnTransactionsArr.length()) {
                val obj = returnTransactionsArr.getJSONObject(i)
                val totalRefund = optMoney(obj, "totalRefundAmount")
                // الملف بلا الحقل = مرتجع بلا دين ملغي (الافتراضي)؛ قيمة خارج [0, المرتجع] دليل تلف فيُرفض الملف
                val settled = optMoney(obj, "settledAmount", default = totalRefund)
                require(settled in 0L..totalRefund) { "return_settled_out_of_range:${obj.optString("returnNumber")}" }
                returnTransactions.add(
                    ReturnTransaction(
                        id = obj.optLong("id", 0),
                        returnNumber = numberOr(obj, "returnNumber", "RET"),
                        orderId = obj.optLong("orderId", 0),
                        orderNumber = obj.optString("orderNumber", "ORD-000"),
                        customerName = obj.optString("customerName", "عميل نقدي عام"),
                        totalRefundAmount = totalRefund,
                        settledAmount = settled,
                        reason = obj.optString("reason", "طلب العميل"),
                        refundMethod = obj.optString("refundMethod", "نقدي"),
                        restockedToInventory = obj.optBoolean("restockedToInventory", true),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        deviceId = optDeviceId(obj),
                        seq = optSeq(obj),
                        shiftId = optLongOrNull(obj, "shiftId"),
                        userId = optLongOrNull(obj, "userId"),
                        branchId = optStringOrNull(obj, "branchId"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val returnItems = mutableListOf<ReturnItem>()
        val returnItemsArr = root.optJSONArray("returnItems")
        if (returnItemsArr != null) {
            for (i in 0 until returnItemsArr.length()) {
                val obj = returnItemsArr.getJSONObject(i)
                returnItems.add(
                    ReturnItem(
                        id = obj.optLong("id", 0),
                        returnTransactionId = obj.optLong("returnTransactionId", 0),
                        productId = obj.optLong("productId", 0),
                        productName = obj.optString("productName", ""),
                        quantityReturned = optQty(obj, "quantityReturned"),
                        unitPrice = optMoney(obj, "unitPrice"),
                        refundSubtotal = optMoney(obj, "refundSubtotal"),
                        orderItemId = if (obj.isNull("orderItemId")) null else obj.optLong("orderItemId"),
                        variantId = if (obj.isNull("variantId")) null else obj.optLong("variantId"),
                        variantName = obj.optString("variantName", ""),
                        addonsText = obj.optString("addonsText", ""),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val shifts = mutableListOf<Shift>()
        val shiftsArr = root.optJSONArray("shifts")
        if (shiftsArr != null) {
            for (i in 0 until shiftsArr.length()) {
                val obj = shiftsArr.getJSONObject(i)
                shifts.add(
                    Shift(
                        id = obj.optLong("id", 0),
                        shiftNumber = numberOr(obj, "shiftNumber", "SH"),
                        cashierName = obj.optString("cashierName", ""),
                        startTime = obj.optLong("startTime", System.currentTimeMillis()),
                        endTime = if (obj.isNull("endTime")) null else obj.optLong("endTime"),
                        openingCash = optMoney(obj, "openingCash"),
                        expectedCash = optMoney(obj, "expectedCash"),
                        actualCash = if (obj.isNull("actualCash")) null else optMoney(obj, "actualCash"),
                        cashDifference = optMoney(obj, "cashDifference"),
                        totalCashSales = optMoney(obj, "totalCashSales"),
                        totalCardSales = optMoney(obj, "totalCardSales"),
                        totalQrSales = optMoney(obj, "totalQrSales"),
                        totalSales = optMoney(obj, "totalSales"),
                        totalReturns = optMoney(obj, "totalReturns"),
                        totalExpenses = optMoney(obj, "totalExpenses"),
                        totalTax = optMoney(obj, "totalTax"),
                        totalDiscounts = optMoney(obj, "totalDiscounts"),
                        orderCount = obj.optInt("orderCount", 0),
                        status = ShiftStatus.normalize(obj.optString("status", ShiftStatus.OPEN)),
                        notes = obj.optString("notes", ""),
                        closingNotes = obj.optString("closingNotes", ""),
                        deviceId = optDeviceId(obj),
                        seq = optSeq(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        hlc = obj.optLong("hlc", 0L),
                    ),
                )
            }
        }

        val users = mutableListOf<User>()
        val usersArr = root.optJSONArray("users")
        if (usersArr != null) {
            for (i in 0 until usersArr.length()) {
                val obj = usersArr.getJSONObject(i)
                // المرحلة 7-ج: لا مسار لكلمات مرور غير مجزّأة. المُصدِّر يجزّئ دائماً، فأي قيمة نصية هنا ملف معدَّل أو
                // قديم جداً، وقبوله ينتج مستخدماً لا يستطيع الدخول أبداً (PasswordHasher.verify يرفض غير المجزّأ).
                require(PasswordHasher.isHashed(obj.optString("password", ""))) {
                    "ملف النسخة الاحتياطية يحوي كلمة مرور غير مجزّأة للمستخدم «${obj.optString(
                        "username",
                        "",
                    )}». أنشئ النسخة من التطبيق نفسه."
                }
                users.add(
                    User(
                        id = obj.optLong("id", 0),
                        username = obj.optString("username", ""),
                        displayName = obj.optString("displayName", ""),
                        passwordHash = obj.optString("password", ""),
                        role = UserRole.normalize(obj.optString("role", UserRole.CASHIER)),
                        canAccessPos = obj.optBoolean("canAccessPos", true),
                        canAccessInventory = obj.optBoolean("canAccessInventory", true),
                        canAccessReports = obj.optBoolean("canAccessReports", true),
                        canAccessPurchases = obj.optBoolean("canAccessPurchases", true),
                        canAccessExpenses = obj.optBoolean("canAccessExpenses", true),
                        canAccessCashSafe = obj.optBoolean("canAccessCashSafe", true),
                        canAccessReturns = obj.optBoolean("canAccessReturns", true),
                        canAccessRecipes = obj.optBoolean("canAccessRecipes", true),
                        canAccessShifts = obj.optBoolean("canAccessShifts", true),
                        canAccessSettings = obj.optBoolean("canAccessSettings", true),
                        canManageUsers = obj.optBoolean("canManageUsers", true),
                        canSellOnCredit = obj.optBoolean("canSellOnCredit", true),
                        isActive = obj.optBoolean("isActive", true),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        hlc = obj.optLong("hlc", 0L),
                    ),
                )
            }
        }

        val heldInvoices = mutableListOf<HeldInvoice>()
        val heldInvoicesArr = root.optJSONArray("heldInvoices")
        if (heldInvoicesArr != null) {
            for (i in 0 until heldInvoicesArr.length()) {
                val obj = heldInvoicesArr.getJSONObject(i)
                heldInvoices.add(
                    HeldInvoice(
                        id = obj.optLong("id", 0),
                        referenceNote = obj.optString("referenceNote", ""),
                        orderType = OrderType.normalize(obj.optString("orderType", OrderType.DINE_IN)),
                        deliveryFee = optMoney(obj, "deliveryFee"),
                        discountType = DiscountType.normalize(obj.optString("discountType", DiscountType.NONE)),
                        discountValue = obj.optDouble("discountValue", 0.0),
                        customerId = if (obj.isNull("customerId")) null else obj.optLong("customerId"),
                        customerName = obj.optString("customerName", "عميل نقدي عام"),
                        customerPhone = obj.optString("customerPhone", ""),
                        customerAddress = obj.optString("customerAddress", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val heldInvoiceItems = mutableListOf<HeldInvoiceItem>()
        val heldInvoiceItemsArr = root.optJSONArray("heldInvoiceItems")
        if (heldInvoiceItemsArr != null) {
            for (i in 0 until heldInvoiceItemsArr.length()) {
                val obj = heldInvoiceItemsArr.getJSONObject(i)
                heldInvoiceItems.add(
                    HeldInvoiceItem(
                        id = obj.optLong("id", 0),
                        heldInvoiceId = obj.optLong("heldInvoiceId", 0),
                        productId = obj.optLong("productId", 0),
                        quantity = optQty(obj, "quantity", 1000L),
                        itemDiscountType = DiscountType.normalize(obj.optString("itemDiscountType", DiscountType.NONE)),
                        itemDiscountValue = obj.optDouble("itemDiscountValue", 0.0),
                        itemNote = obj.optString("itemNote", ""),
                        addonIds = obj.optString("addonIds", ""),
                        variantId = if (obj.isNull("variantId")) null else obj.optLong("variantId"),
                        variantName = obj.optString("variantName", ""),
                    ),
                )
            }
        }

        val productAddons = mutableListOf<ProductAddon>()
        val productAddonsArr = root.optJSONArray("productAddons")
        if (productAddonsArr != null) {
            for (i in 0 until productAddonsArr.length()) {
                val obj = productAddonsArr.getJSONObject(i)
                val addonCatName = obj.optString("categoryName", "")
                productAddons.add(
                    ProductAddon(
                        id = obj.optLong("id", 0),
                        name = obj.optString("name", ""),
                        categoryName = addonCatName,
                        price = optMoney(obj, "price"),
                        costPrice = optMoney(obj, "costPrice"),
                        isAvailable = obj.optBoolean("isAvailable", true),
                        linkedStockItemId = if (obj.isNull("linkedStockItemId")) null else obj.optLong("linkedStockItemId"),
                        linkedStockItemQty = optQty(obj, "linkedStockItemQty", 1000L),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val stockMovements = mutableListOf<StockMovement>()
        val stockMovementsArr = root.optJSONArray("stockMovements")
        if (stockMovementsArr != null) {
            for (i in 0 until stockMovementsArr.length()) {
                val obj = stockMovementsArr.getJSONObject(i)
                stockMovements.add(
                    StockMovement(
                        id = obj.optLong("id", 0),
                        itemId = obj.optLong("itemId", 0),
                        type = obj.optString("type", ""),
                        qtyDelta = optQty(obj, "qtyDelta"),
                        unitCostMilli = optUnitCost(obj, "unitCost"),
                        balanceAfter = optQty(obj, "balanceAfter"),
                        refType = obj.optString("refType", ""),
                        refId = obj.optLong("refId", 0),
                        batchId = if (obj.isNull("batchId")) null else obj.optLong("batchId"),
                        note = obj.optString("note", ""),
                        userId = if (obj.isNull("userId")) null else obj.optLong("userId"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        deviceId = optDeviceId(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        refUuid = optStringOrNull(obj, "refUuid"),
                    ),
                )
            }
        }

        val stockBatches = mutableListOf<StockBatch>()
        val stockBatchesArr = root.optJSONArray("stockBatches")
        if (stockBatchesArr != null) {
            for (i in 0 until stockBatchesArr.length()) {
                val obj = stockBatchesArr.getJSONObject(i)
                stockBatches.add(
                    StockBatch(
                        id = obj.optLong("id", 0),
                        itemId = obj.optLong("itemId", 0),
                        batchNumber = obj.optString("batchNumber", ""),
                        expiryDate = obj.optString("expiryDate", ""),
                        qtyRemaining = optQty(obj, "qtyRemaining"),
                        unitCostMilli = optUnitCost(obj, "unitCost"),
                        receivedAt = obj.optLong("receivedAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val productAttributes = mutableListOf<ProductAttribute>()
        root.optJSONArray("productAttributes")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                productAttributes.add(
                    ProductAttribute(
                        id = obj.optLong("id", 0),
                        name = obj.optString("name", ""),
                        sortOrder = obj.optInt("sortOrder", 0),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val productAttributeValues = mutableListOf<ProductAttributeValue>()
        root.optJSONArray("productAttributeValues")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                productAttributeValues.add(
                    ProductAttributeValue(
                        id = obj.optLong("id", 0),
                        attributeId = obj.optLong("attributeId", 0),
                        value = obj.optString("value", ""),
                        sortOrder = obj.optInt("sortOrder", 0),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val productVariants = mutableListOf<ProductVariant>()
        root.optJSONArray("productVariants")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                productVariants.add(
                    ProductVariant(
                        id = obj.optLong("id", 0),
                        productId = obj.optLong("productId", 0),
                        name = obj.optString("name", ""),
                        combinationKey = obj.optString("combinationKey", ""),
                        barcode = optBarcode(obj),
                        price = if (obj.isNull("price")) null else obj.optLong("price"),
                        wholesalePrice = if (obj.isNull("wholesalePrice")) null else obj.optLong("wholesalePrice"),
                        // نسخ ما قبل v22 لا تحمل stockMode: كلها متغيرات بصنف مخزون مستقل
                        stockItemId = if (obj.isNull("stockItemId")) null else obj.optLong("stockItemId"),
                        isActive = obj.optBoolean("isActive", true),
                        sortOrder = obj.optInt("sortOrder", 0),
                        stockMode =
                            obj
                                .optString("stockMode", VariantStockMode.OWN_ITEM)
                                .takeIf { it in VariantStockMode.ALL } ?: VariantStockMode.OWN_ITEM,
                        linkedStockItemId = if (obj.isNull("linkedStockItemId")) null else obj.optLong("linkedStockItemId"),
                        linkedStockItemQty = obj.optLong("linkedStockItemQty", 1000L),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        hlc = obj.optLong("hlc", 0L),
                    ),
                )
            }
        }

        val variantRecipes = mutableListOf<VariantRecipe>()
        root.optJSONArray("variantRecipes")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                variantRecipes.add(
                    VariantRecipe(
                        id = obj.optLong("id", 0),
                        variantId = obj.optLong("variantId", 0),
                        stockItemId = obj.optLong("stockItemId", 0),
                        quantityRequired = obj.optLong("quantityRequired", 0),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val variantAttributeValues = mutableListOf<VariantAttributeValue>()
        root.optJSONArray("variantAttributeValues")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                variantAttributeValues.add(
                    VariantAttributeValue(
                        variantId = obj.optLong("variantId", 0),
                        valueId = obj.optLong("valueId", 0),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val unitConversions = mutableListOf<UnitConversion>()
        val unitConversionsArr = root.optJSONArray("unitConversions")
        if (unitConversionsArr != null) {
            for (i in 0 until unitConversionsArr.length()) {
                val obj = unitConversionsArr.getJSONObject(i)
                unitConversions.add(
                    UnitConversion(
                        id = obj.optLong("id", 0L),
                        stockItemId = obj.getLong("stockItemId"),
                        unitName = obj.getString("unitName"),
                        conversionFactor = obj.getLong("conversionFactor"),
                        barcode = optBarcode(obj),
                        defaultSalePrice = obj.optLong("defaultSalePrice", 0L),
                        defaultPurchaseCost = obj.optLong("defaultPurchaseCost", 0L),
                        isActive = obj.optBoolean("isActive", true),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        // المرحلة 7-ب: مرتجع المشتريات وسجل التدقيق
        val purchaseReturnTransactions = mutableListOf<PurchaseReturnTransaction>()
        root.optJSONArray("purchaseReturnTransactions")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                purchaseReturnTransactions.add(
                    PurchaseReturnTransaction(
                        id = obj.optLong("id", 0),
                        returnNumber = numberOr(obj, "returnNumber", "PRET"),
                        purchaseInvoiceId = obj.optLong("purchaseInvoiceId", 0),
                        invoiceNumber = obj.optString("invoiceNumber", ""),
                        supplierId = obj.optLong("supplierId", 0),
                        supplierName = obj.optString("supplierName", ""),
                        totalAmount = optMoney(obj, "totalAmount"),
                        reason = obj.optString("reason", ""),
                        refundMethod = obj.optString("refundMethod", "CASH"),
                        shiftId = optLongOrNull(obj, "shiftId"),
                        userId = optLongOrNull(obj, "userId"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        deviceId = optDeviceId(obj),
                        seq = optSeq(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val purchaseReturnItems = mutableListOf<PurchaseReturnItem>()
        root.optJSONArray("purchaseReturnItems")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                purchaseReturnItems.add(
                    PurchaseReturnItem(
                        id = obj.optLong("id", 0),
                        purchaseReturnId = obj.optLong("purchaseReturnId", 0),
                        purchaseItemId = obj.optLong("purchaseItemId", 0),
                        stockItemId = obj.optLong("stockItemId", 0),
                        itemName = obj.optString("itemName", ""),
                        unit = obj.optString("unit", ""),
                        quantity = optQty(obj, "quantity"),
                        unitCostMilli = optUnitCost(obj, "unitCost"),
                        totalCost = optMoney(obj, "totalCost"),
                        batchNumber = obj.optString("batchNumber", ""),
                        uuid = optUuid(obj),
                        deletedAt = optLongOrNull(obj, "deletedAt"),
                    ),
                )
            }
        }

        val auditLogs = mutableListOf<AuditLog>()
        root.optJSONArray("auditLog")?.let { array ->
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                auditLogs.add(
                    AuditLog(
                        id = obj.optLong("id", 0),
                        action = obj.optString("action", ""),
                        entityType = obj.optString("entityType", ""),
                        entityId = optLongOrNull(obj, "entityId"),
                        userId = optLongOrNull(obj, "userId"),
                        userName = obj.optString("userName", ""),
                        beforeValue = optStringOrNull(obj, "beforeValue"),
                        afterValue = optStringOrNull(obj, "afterValue"),
                        details = obj.optString("details", ""),
                        shiftId = optLongOrNull(obj, "shiftId"),
                        deviceId = optDeviceId(obj),
                        branchId = optStringOrNull(obj, "branchId"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        uuid = optUuid(obj),
                    ),
                )
            }
        }

        return FullBackupData(
            version = version,
            appName = appName,
            timestamp = timestamp,
            createdAtFormatted = createdAt,
            stockItems = stockItems,
            products = products,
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
            categories = categories,
            productAttributes = productAttributes,
            productAttributeValues = productAttributeValues,
            productVariants = productVariants,
            variantAttributeValues = variantAttributeValues,
            variantRecipes = variantRecipes,
            unitConversions = unitConversions,
            customerPayments = customerPayments,
            customerPhones = customerPhones,
            customerAddresses = customerAddresses,
            purchaseReturnTransactions = purchaseReturnTransactions,
            purchaseReturnItems = purchaseReturnItems,
            auditLogs = auditLogs,
        )
    }
}
