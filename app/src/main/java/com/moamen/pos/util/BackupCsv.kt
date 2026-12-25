package com.moamen.pos.util

import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.util.BackupHelper.UTF8_BOM
import java.util.Date
import java.util.Locale

object BackupCsv {
    // =========================================================================
    // EXCEL / CSV EXPORT & IMPORT (UTF-8 with BOM for Excel Compatibility)
    // =========================================================================
    private fun escapeCsv(value: String): String {
        var str = neutralizeCsvFormula(value.replace("\r", " ").replace("\n", " "))
        if (str.contains(",") || str.contains("\"") || str.contains(";")) {
            str = str.replace("\"", "\"\"")
            return "\"$str\""
        }
        return str
    }

    private fun parseCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var insideQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\"') {
                if (insideQuotes && i + 1 < line.length && line[i + 1] == '\"') {
                    sb.append('\"')
                    i++
                } else {
                    insideQuotes = !insideQuotes
                }
            } else if ((c == ',' || c == ';') && !insideQuotes) {
                tokens.add(sb.toString().trim())
                sb.setLength(0)
            } else {
                sb.append(c)
            }
            i++
        }
        tokens.add(sb.toString().trim())
        return tokens
    }

    fun exportCustomersToCsv(customers: List<Customer>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append("الرقم التعريفي,اسم العميل,رقم الجوال,نقاط الولاء,إجمالي الطلبات,العنوان,ملاحظات\n")
        for (c in customers) {
            sb.append("${c.id},")
            sb.append("${escapeCsv(c.name)},")
            sb.append("${escapeCsv(c.phone)},")
            sb.append("${c.points},")
            sb.append("${c.totalOrders},")
            sb.append("${escapeCsv(c.address)},")
            sb.append("${escapeCsv(c.notes)}\n")
        }
        return sb.toString()
    }

    fun importCustomersFromCsv(csvText: String): List<Customer> {
        val list = mutableListOf<Customer>()
        val cleanText = csvText.removePrefix(UTF8_BOM)
        val lines = cleanText.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return list

        val startIndex = if (lines[0].contains("اسم") || lines[0].contains("Name", ignoreCase = true) || lines[0].contains("رقم")) 1 else 0

        for (i in startIndex until lines.size) {
            val cols = parseCsvLine(lines[i])
            if (cols.isNotEmpty()) {
                val name = cols.getOrNull(1)?.ifBlank { cols.getOrNull(0) } ?: ""
                if (name.isNotBlank()) {
                    val phone = cols.getOrNull(2) ?: ""
                    val points = cols.getOrNull(3)?.toIntOrNull() ?: 0
                    val totalOrders = cols.getOrNull(4)?.toIntOrNull() ?: 0
                    val address = cols.getOrNull(5) ?: ""
                    val notes = cols.getOrNull(6) ?: ""
                    list.add(
                        Customer(
                            name = name,
                            phone = phone,
                            points = points,
                            totalOrders = totalOrders,
                            address = address,
                            notes = notes,
                        ),
                    )
                }
            }
        }
        return list
    }

    fun exportProductsToCsv(
        products: List<Product>,
        categoryNameById: Map<Long, String> = emptyMap(),
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append("الرقم التعريفي,اسم المنتج,التصنيف,السعر (ج.م),الباركود,الوصف\n")
        for (p in products) {
            sb.append("${p.id},")
            sb.append("${escapeCsv(p.name)},")
            sb.append("${escapeCsv(p.categoryId?.let { categoryNameById[it] }.orEmpty())},")
            sb.append("${Money.format(p.price)},")
            sb.append("${escapeCsv(p.barcode.orEmpty())},")
            sb.append("${escapeCsv(p.description)}\n")
        }
        return sb.toString()
    }

    /** منتج مقروء من CSV مع اسم فئته (المنتج نفسه يحمل معرّف الفئة، ولا يُعرف قبل الحفظ). */
    data class ImportedProduct(
        val product: Product,
        val categoryName: String,
    )

    fun importProductsFromCsv(csvText: String): List<ImportedProduct> {
        val list = mutableListOf<ImportedProduct>()
        val cleanText = csvText.removePrefix(UTF8_BOM)
        val lines = cleanText.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return list

        val startIndex =
            if (lines[0].contains("اسم") || lines[0].contains("Name", ignoreCase = true) ||
                lines[0].contains("المنتج")
            ) {
                1
            } else {
                0
            }

        for (i in startIndex until lines.size) {
            val cols = parseCsvLine(lines[i])
            if (cols.isNotEmpty()) {
                val name = cols.getOrNull(1)?.ifBlank { cols.getOrNull(0) } ?: ""
                if (name.isNotBlank()) {
                    val category = CategoryNames.normalizeLegacy(cols.getOrNull(2) ?: "")
                    val price = Money.fromPounds(cols.getOrNull(3) ?: "")
                    val barcode = cols.getOrNull(4) ?: ""
                    val description = cols.getOrNull(5) ?: ""
                    list.add(
                        ImportedProduct(
                            product =
                                Product(
                                    name = name,
                                    price = price,
                                    barcode = Barcodes.normalize(barcode),
                                    description = description,
                                ),
                            categoryName = category,
                        ),
                    )
                }
            }
        }
        return list
    }

    fun exportInventoryToCsv(items: List<StockItem>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append("الرقم التعريفي,اسم المادة,وحدة القياس,تكلفة الوحدة (ج.م),الكمية المتوفرة,حد التنبيه بالنواقص,التصنيف\n")
        for (item in items) {
            sb.append("${item.id},")
            sb.append("${escapeCsv(item.name)},")
            sb.append("${escapeCsv(item.unit)},")
            sb.append("${Money.formatCost(item.costPerUnitMilli)},")
            sb.append("${item.stockQuantity.formatQty()},")
            sb.append("${item.minStockAlert.formatQty()},")
            sb.append("${escapeCsv(item.category)}\n")
        }
        return sb.toString()
    }

    fun importInventoryFromCsv(csvText: String): List<StockItem> {
        val list = mutableListOf<StockItem>()
        val cleanText = csvText.removePrefix(UTF8_BOM)
        val lines = cleanText.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return list

        val startIndex =
            if (lines[0].contains("اسم") || lines[0].contains("المادة") ||
                lines[0].contains("Name", ignoreCase = true)
            ) {
                1
            } else {
                0
            }

        for (i in startIndex until lines.size) {
            val cols = parseCsvLine(lines[i])
            if (cols.isNotEmpty()) {
                val name = cols.getOrNull(1)?.ifBlank { cols.getOrNull(0) } ?: ""
                if (name.isNotBlank()) {
                    val unit = cols.getOrNull(2)?.ifBlank { "قطعة" } ?: "قطعة"
                    val cost = Money.costFromPounds(cols.getOrNull(3) ?: "")
                    val stock = Qty.fromString(cols.getOrNull(4) ?: "")
                    val minStock = Qty.fromString(cols.getOrNull(5) ?: "")
                    // العمود السابع (التصنيف) اختياري: ملفات التصدير القديمة بلا هذا العمود
                    val category = StockCategories.clean(cols.getOrNull(6))
                    list.add(
                        StockItem(
                            name = name,
                            unit = unit,
                            costPerUnitMilli = cost,
                            stockQuantity = stock,
                            minStockAlert = minStock,
                            category = category,
                        ),
                    )
                }
            }
        }
        return list
    }

    fun exportSuppliersToCsv(suppliers: List<Supplier>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append("الرقم التعريفي,اسم المورد,تصنيف المواد,رقم الهاتف,الرصيد المستحق (ج.م),البريد الإلكتروني,العنوان\n")
        for (s in suppliers) {
            sb.append("${s.id},")
            sb.append("${escapeCsv(s.name)},")
            sb.append("${escapeCsv(s.category)},")
            sb.append("${escapeCsv(s.phone)},")
            sb.append("${Money.format(s.balance)},")
            sb.append("${escapeCsv(s.email)},")
            sb.append("${escapeCsv(s.address)}\n")
        }
        return sb.toString()
    }

    fun importSuppliersFromCsv(csvText: String): List<Supplier> {
        val list = mutableListOf<Supplier>()
        val cleanText = csvText.removePrefix(UTF8_BOM)
        val lines = cleanText.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return list

        val startIndex = if (lines[0].contains("اسم") || lines[0].contains("المورد")) 1 else 0

        for (i in startIndex until lines.size) {
            val cols = parseCsvLine(lines[i])
            if (cols.isNotEmpty()) {
                val name = cols.getOrNull(1)?.ifBlank { cols.getOrNull(0) } ?: ""
                if (name.isNotBlank()) {
                    val category = cols.getOrNull(2)?.ifBlank { "توريدات عامة" } ?: "توريدات عامة"
                    val phone = cols.getOrNull(3) ?: ""
                    val balance = Money.fromPounds(cols.getOrNull(4) ?: "")
                    val email = cols.getOrNull(5) ?: ""
                    val address = cols.getOrNull(6) ?: ""
                    list.add(
                        Supplier(
                            name = name,
                            category = category,
                            phone = phone,
                            balance = balance,
                            email = email,
                            address = address,
                        ),
                    )
                }
            }
        }
        return list
    }

    fun exportOrdersToCsv(orders: List<Order>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append("رقم الفاتورة,تاريخ الطلب,العميل,طريقة الدفع,إجمالي الفاتورة (ج.م),الضريبة (ج.م),تكلفة المواد (ج.م),الحالة\n")
        val sdf = AppDateFormatter("yyyy-MM-dd HH:mm", Locale.US)
        for (o in orders) {
            sb.append("${escapeCsv(o.orderNumber)},")
            sb.append("${escapeCsv(sdf.format(Date(o.createdAt)))},")
            sb.append("${escapeCsv(o.customerName)},")
            sb.append("${escapeCsv(o.paymentMethod)},")
            sb.append("${Money.format(o.totalAmount)},")
            sb.append("${Money.format(o.taxAmount)},")
            sb.append("${Money.format(o.totalFoodCost)},")
            sb.append("${escapeCsv(o.status)}\n")
        }
        return sb.toString()
    }

    fun exportExpensesToCsv(expenses: List<Expense>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append("الرقم التعريفي,تاريخ المصروف,بيان المصروف,المبلغ (ج.م),التصنيف,ملاحظات\n")
        val sdf = AppDateFormatter("yyyy-MM-dd HH:mm", Locale.US)
        for (e in expenses) {
            sb.append("${e.id},")
            sb.append("${escapeCsv(sdf.format(Date(e.date)))},")
            sb.append("${escapeCsv(e.title)},")
            sb.append("${Money.format(e.amount)},")
            sb.append("${escapeCsv(e.category)},")
            sb.append("${escapeCsv(e.notes)}\n")
        }
        return sb.toString()
    }
}
