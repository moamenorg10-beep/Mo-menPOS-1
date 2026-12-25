package com.moamen.pos.util

import android.content.Context
import android.net.Uri
import com.moamen.pos.data.model.AuditLog
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.GapPlanTables
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.VariantAttributeValue
import com.moamen.pos.data.model.VariantRecipe
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.Date
import java.util.Locale

/**
 * Helper utility for:
 * 1. Full Database JSON Backup & Restore (Internal Storage, SD Card, Google Drive)
 * 2. Excel / CSV (Comma/Tab separated with UTF-8 BOM) Export & Import for:
 *    - Customers (العملاء)
 *    - Products (المنتجات)
 *    - Inventory / Raw Materials (المخزون والمواد الخام)
 *    - Suppliers (الموردين)
 *    - Orders & Expenses (المبيعات والمصروفات)
 */
object BackupHelper {
    internal const val UTF8_BOM = "\uFEFF"

    /**
     * صيغة النسخة الاحتياطية. التطبيق وقاعدته يُبنيان من الصفر، فالصيغة تبدأ من **1** ولا توجد صيغ سابقة تُدعم.
     * أي ملف بصيغة غير هذه يُرفض برسالة واضحة (لا تحويل ولا ترميم صامت). عند أول تغيير لاحق في الصيغة بعد
     * إغلاق المخطط: ارفع الرقم وأضف محوّلاً صريحاً ومُختبراً من الصيغة السابقة.
     *
     * تحمل النسخة كل جداول البيانات (بما فيها `uuid` و`deletedAt` و`updatedAt` وبيانات الإلغاء ومرتجع المشتريات
     * وسجل التدقيق). لا تُنسخ `device_info` و`number_sequences` و`sync_state` و`sync_queue`: هي هوية الجهاز الحالي
     * وحالة مزامنته، واستعادتها على جهاز آخر تنسخ هويته (والعدّاد يُرمَّم ذاتياً من أعلى `seq` موجود).
     */
    const val FORMAT_VERSION = 1

    /** الصيغة الوحيدة المقبولة عند الاستعادة (= [FORMAT_VERSION]). */
    const val MIN_SUPPORTED_FORMAT_VERSION = 1

    data class FullBackupData(
        val version: Int = FORMAT_VERSION,
        val appName: String = "Mo'menPOS",
        val timestamp: Long = System.currentTimeMillis(),
        val createdAtFormatted: String = AppDateFormatter("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()),
        val stockItems: List<StockItem> = emptyList(),
        val products: List<Product> = emptyList(),
        val recipes: List<Recipe> = emptyList(),
        val orders: List<Order> = emptyList(),
        val orderItems: List<OrderItem> = emptyList(),
        val expenses: List<Expense> = emptyList(),
        val cashTransactions: List<CashTransaction> = emptyList(),
        val customers: List<Customer> = emptyList(),
        val suppliers: List<Supplier> = emptyList(),
        val purchaseInvoices: List<PurchaseInvoice> = emptyList(),
        val purchaseItems: List<PurchaseItem> = emptyList(),
        val returnTransactions: List<ReturnTransaction> = emptyList(),
        val returnItems: List<ReturnItem> = emptyList(),
        val shifts: List<Shift> = emptyList(),
        val users: List<User> = emptyList(),
        val heldInvoices: List<HeldInvoice> = emptyList(),
        val heldInvoiceItems: List<HeldInvoiceItem> = emptyList(),
        val orderItemIngredients: List<OrderItemIngredient> = emptyList(),
        val productAddons: List<ProductAddon> = emptyList(),
        val stockMovements: List<StockMovement> = emptyList(),
        val stockBatches: List<StockBatch> = emptyList(),
        val categories: List<Category> = emptyList(),
        val productAttributes: List<ProductAttribute> = emptyList(),
        val productAttributeValues: List<ProductAttributeValue> = emptyList(),
        val productVariants: List<ProductVariant> = emptyList(),
        val variantAttributeValues: List<VariantAttributeValue> = emptyList(),
        val variantRecipes: List<VariantRecipe> = emptyList(),
        val unitConversions: List<UnitConversion> = emptyList(),
        val taxRates: List<TaxRate> = emptyList(),
        val customerPayments: List<CustomerPayment> = emptyList(),
        val customerPhones: List<CustomerPhone> = emptyList(),
        val customerAddresses: List<CustomerAddress> = emptyList(),
        val purchaseReturnTransactions: List<PurchaseReturnTransaction> = emptyList(),
        val purchaseReturnItems: List<PurchaseReturnItem> = emptyList(),
        val auditLogs: List<AuditLog> = emptyList(),
        val stockCounts: List<StockCount> = emptyList(),
        val stockCountLines: List<StockCountLine> = emptyList(),
        val gapPlan: GapPlanTables = GapPlanTables(),
        val productBarcodes: List<ProductBarcode> = emptyList(),
    ) {
        val ingredients: List<StockItem> get() = stockItems
    }

    internal const val JSON_STOCK_ITEMS = "stockItems"

    // =========================================================================
    // JSON FULL BACKUP & RESTORE
    // =========================================================================
    fun createFullBackupJson(data: FullBackupData): String = BackupSerializer.createFullBackupJson(data)

    /**
     * @param requireAllSections عند true يُرفض أي ملف تنقصه أقسام النسخة الكاملة. استعمله دائماً قبل
     * الاستعادة الفعلية: الاستعادة تمسح الجداول أولاً، وقسم غائب كان يُقرأ كقائمة فارغة فيُمحى بصمت.
     */
    fun parseFullBackupJson(
        jsonString: String,
        requireAllSections: Boolean = false,
    ): FullBackupData = BackupRestorer.parseFullBackupJson(jsonString, requireAllSections)

    // --- 1. Customers (العملاء) ---
    fun exportCustomersToCsv(customers: List<Customer>): String = BackupCsv.exportCustomersToCsv(customers)

    fun importCustomersFromCsv(csvText: String): List<Customer> = BackupCsv.importCustomersFromCsv(csvText)

    // --- 2. Products (المنتجات) ---
    fun exportProductsToCsv(
        products: List<Product>,
        categoryNameById: Map<Long, String> = emptyMap(),
    ): String = BackupCsv.exportProductsToCsv(products, categoryNameById)

    fun importProductsFromCsv(csvText: String): List<BackupCsv.ImportedProduct> = BackupCsv.importProductsFromCsv(csvText)

    // --- 3. Inventory / Stock Items (المخزون والمواد الخام) ---
    fun exportInventoryToCsv(items: List<StockItem>): String = BackupCsv.exportInventoryToCsv(items)

    fun importInventoryFromCsv(csvText: String): List<StockItem> = BackupCsv.importInventoryFromCsv(csvText)

    // --- 4. Suppliers (الموردين) ---
    fun exportSuppliersToCsv(suppliers: List<Supplier>): String = BackupCsv.exportSuppliersToCsv(suppliers)

    fun importSuppliersFromCsv(csvText: String): List<Supplier> = BackupCsv.importSuppliersFromCsv(csvText)

    // --- 5. Orders History (سجل المبيعات) ---
    fun exportOrdersToCsv(orders: List<Order>): String = BackupCsv.exportOrdersToCsv(orders)

    // --- 6. Expenses (المصروفات) ---
    fun exportExpensesToCsv(expenses: List<Expense>): String = BackupCsv.exportExpensesToCsv(expenses)

    // =========================================================================
    // URI STREAM READ / WRITE HELPERS (SAF Document Provider / Google Drive)
    // =========================================================================
    fun writeTextToUri(
        context: Context,
        uri: Uri,
        content: String,
    ): Boolean =
        try {
            context.contentResolver.openOutputStream(uri)?.use { os ->
                OutputStreamWriter(os, Charsets.UTF_8).use { writer ->
                    writer.write(content)
                    writer.flush()
                }
            }
            true
        } catch (e: java.io.IOException) {
            AppLog.w("BackupHelper", "file operation failed: ${e.javaClass.simpleName}")
            false
        } catch (e: SecurityException) {
            AppLog.w("BackupHelper", "file operation failed: ${e.javaClass.simpleName}")
            false
        }

    fun readTextFromUri(
        context: Context,
        uri: Uri,
    ): String? =
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                // ملف بغير UTF-8 (مثل Windows-1256) يُرفض بدل أن يُستورد مشوهاً
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8.newDecoder())).use { reader ->
                    reader.readText()
                }
            }
        } catch (e: java.io.IOException) {
            AppLog.w("BackupHelper", "file operation failed: ${e.javaClass.simpleName}")
            null
        } catch (e: SecurityException) {
            AppLog.w("BackupHelper", "file operation failed: ${e.javaClass.simpleName}")
            null
        }
}
