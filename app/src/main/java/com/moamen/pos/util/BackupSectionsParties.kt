@file:Suppress("TooManyFunctions")

package com.moamen.pos.util

import com.moamen.pos.data.model.AuditLog
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import org.json.JSONObject

/** قراءة أقسام العملاء والموردين والمشتريات والمستخدمين من JSON النسخة الاحتياطية (انظر [BackupRestorer.parseFullBackupJson]). */
internal fun readCustomers(root: JSONObject): MutableList<Customer> {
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
                    priceListId = optLongOrNull(obj, "priceListId"),
                    groupId = optLongOrNull(obj, "groupId"),
                    cardNumber = optStringOrNull(obj, "cardNumber"),
                    email = obj.optString("email", ""),
                    birthDate = optLongOrNull(obj, "birthDate"),
                ),
            )
        }
    }
    return customers
}

internal fun readCustomerPayments(root: JSONObject): MutableList<CustomerPayment> {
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
    return customerPayments
}

internal fun readCustomerPhones(root: JSONObject): MutableList<CustomerPhone> {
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
    return customerPhones
}

internal fun readCustomerAddresses(root: JSONObject): MutableList<CustomerAddress> {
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
    return customerAddresses
}

internal fun readSuppliers(root: JSONObject): MutableList<Supplier> {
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
    return suppliers
}

internal fun readPurchaseInvoices(root: JSONObject): MutableList<PurchaseInvoice> {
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
    return purchaseInvoices
}

internal fun readPurchaseItems(root: JSONObject): MutableList<PurchaseItem> {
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
    return purchaseItems
}

internal fun readUsers(root: JSONObject): MutableList<User> {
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
                    // مفتاح غائب أو null = اتبع قالب الدور (نسخ ما قبل المرحلة 2)
                    actionPermissions = if (obj.isNull("actionPermissions")) null else obj.optString("actionPermissions", ""),
                ),
            )
        }
    }
    return users
}

internal fun readPurchaseReturnTransactions(root: JSONObject): MutableList<PurchaseReturnTransaction> {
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
    return purchaseReturnTransactions
}

internal fun readPurchaseReturnItems(root: JSONObject): MutableList<PurchaseReturnItem> {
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
    return purchaseReturnItems
}

internal fun readAuditLogs(root: JSONObject): MutableList<AuditLog> {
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
    return auditLogs
}
