package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.ExportRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.kitchen.PrepTimeInput
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ترويسة ملف المنتجات CSV. العمود الأخير (PrepTimeMinutes) اختياري عند الاستيراد، فالملفات القديمة بتتقري عادي. */
private const val PRODUCTS_CSV_HEADER =
    "ID,Name,Category,Price,CostPrice,WholesalePrice,StockQuantity,MinStockAlert,Unit,Barcode,TrackingMode," +
        "PrepTimeMinutes"

/**
 * تصدير البيانات (منتجات ومخزون وعملاء وموردون وطلبات ومصروفات) واستيراد العملاء والموردين من CSV.
 * استيراد المنتجات والمخزون انتقل إلى معالج الاستيراد ([ImportViewModel]).
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (لا توجد أصلاً في هذه الدوال).
 *
 * @param allCustomers وallProducts وallIngredients وallSuppliers وallExpenses تُستدعى وقت التصدير
 *   لقراءة القوائم الحالية من تدفقات الـViewModel (لا تُحفظ نتيجتها)، فإن كانت فارغة تُقرأ من القاعدة.
 */
@Suppress("LongParameterList") // تبعيات تُحقن من PosViewModel (دوال قراءة/كتابة)، لا حالة متراكمة
internal class DataTransferOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val exports: ExportRepository,
    private val permissions: PermissionGate,
    private val allCustomers: () -> List<Customer>,
    private val allProducts: () -> List<Product>,
    private val allIngredients: () -> List<StockItem>,
    private val allSuppliers: () -> List<Supplier>,
    private val allExpenses: () -> List<Expense>,
) {
    fun exportProductsCsv(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch(AppDispatchers.io) {
            val productViews = repository.getAllProductViewsSync()
            val categoryNameById = repository.getAllCategoriesSync().associate { it.id to it.name }
            val sb = java.lang.StringBuilder()
            sb.appendLine(PRODUCTS_CSV_HEADER)
            for (pv in productViews) {
                val p = pv.product
                val cleanName = p.name.replace(",", " ")
                val cleanCat =
                    p.categoryId
                        ?.let { categoryNameById[it] }
                        .orEmpty()
                        .replace(",", " ")
                val fields =
                    listOf(
                        p.id,
                        cleanName,
                        cleanCat,
                        p.price,
                        pv.costPrice,
                        p.wholesalePrice,
                        pv.stockQuantity,
                        pv.minStockAlert,
                        p.unit,
                        p.barcode.orEmpty(),
                        p.trackingMode,
                        PrepTimeInput.toMinutesText(p.prepTimeSeconds),
                    )
                sb.appendLine(fields.joinToString(","))
            }
            withContext(Dispatchers.Main) {
                onReady(sb.toString())
            }
        }
    }

    fun exportCustomersExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.POS)) return
        scope.launch(AppDispatchers.io) {
            val customers = allCustomers().ifEmpty { exports.getAllCustomersSync() }
            val csv = BackupHelper.exportCustomersToCsv(customers)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun importCustomersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.POS)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val parsed = BackupHelper.importCustomersFromCsv(csvText)
                if (parsed.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "لم يتم العثور على بيانات صالحة في ملف الإكسيل")
                    }
                    return@launch
                }
                // المطابقة بالهاتف حتى لا يتكرر العميل مع كل استيراد
                val knownPhones =
                    repository.allCustomers
                        .first()
                        .map { it.phone.trim() }
                        .filter { it.isNotEmpty() }
                        .toSet()
                val fresh = parsed.filter { it.phone.isBlank() || it.phone.trim() !in knownPhones }.distinctByPhone { it.phone }
                repository.insertCustomers(fresh)
                withContext(Dispatchers.Main) {
                    onResult(true, "تم استيراد ${fresh.size} عميل بنجاح!")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                AppLog.w("PosViewModel", "Customer import failed: ${e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    onResult(false, "تعذر استيراد العملاء. تحقق من الملف وحاول مرة أخرى.")
                }
            }
        }
    }

    fun exportProductsExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch(AppDispatchers.io) {
            val products = allProducts().ifEmpty { repository.getAllProductsSync() }
            val categoryNameById = repository.getAllCategoriesSync().associate { it.id to it.name }
            val csv = BackupHelper.exportProductsToCsv(products, categoryNameById)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun exportInventoryExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch(AppDispatchers.io) {
            val ingredients = allIngredients().ifEmpty { repository.getAllStockItemsSync() }
            val csv = BackupHelper.exportInventoryToCsv(ingredients)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun exportSuppliersExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.PURCHASES)) return
        scope.launch(AppDispatchers.io) {
            val suppliers = allSuppliers().ifEmpty { exports.getAllSuppliersSync() }
            val csv = BackupHelper.exportSuppliersToCsv(suppliers)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun importSuppliersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.PURCHASES)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val parsed = BackupHelper.importSuppliersFromCsv(csvText)
                if (parsed.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "لم يتم العثور على موردين صالحين في الملف")
                    }
                    return@launch
                }
                val knownPhones =
                    exports
                        .getAllSuppliersSync()
                        .map { it.phone.trim() }
                        .filter { it.isNotEmpty() }
                        .toSet()
                val fresh = parsed.filter { it.phone.isBlank() || it.phone.trim() !in knownPhones }.distinctByPhone { it.phone }
                repository.insertSuppliers(fresh)
                withContext(Dispatchers.Main) {
                    onResult(true, "تم استيراد ${fresh.size} مورد بنجاح!")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                AppLog.w("PosViewModel", "Supplier import failed: ${e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    onResult(false, "تعذر استيراد الموردين. تحقق من الملف وحاول مرة أخرى.")
                }
            }
        }
    }

    fun exportOrdersExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.REPORTS) || !permissions.authorize(ActionPermission.REPORTS_EXPORT)) return
        scope.launch(AppDispatchers.io) {
            val orders = exports.getAllOrdersSync()
            val csv = BackupHelper.exportOrdersToCsv(orders)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun exportExpensesExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.EXPENSES) || !permissions.authorize(ActionPermission.REPORTS_EXPORT)) return
        scope.launch(AppDispatchers.io) {
            val expenses = allExpenses().ifEmpty { exports.getAllExpensesSync() }
            val csv = BackupHelper.exportExpensesToCsv(expenses)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }
}

/** يحذف التكرار داخل الملف نفسه بالهاتف؛ الصفوف بلا هاتف تبقى كلها. */
private fun <T> List<T>.distinctByPhone(phone: (T) -> String): List<T> {
    val seen = mutableSetOf<String>()
    return filter { phone(it).isBlank() || seen.add(phone(it).trim()) }
}
