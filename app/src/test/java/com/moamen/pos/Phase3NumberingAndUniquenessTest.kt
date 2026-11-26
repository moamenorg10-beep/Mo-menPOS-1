package com.moamen.pos

import android.database.sqlite.SQLiteConstraintException
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DocType
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * المرحلة 3 من خطة قاعدة البيانات: نظام الترقيم (3-أ) والقيود الفريدة (3-ب).
 * معيار القبول: رقم/اسم مستخدم/باركود مكرر يرفضه SQLite، وفتح وردية ثانية يفشل،
 * وتوليد أرقام متتالية ومتزامنة ينتج تسلسلاً بلا تكرار.
 */
class Phase3NumberingAndUniquenessTest : StockTestBase() {
    private val repo by lazy { PosRepository(dao) }

    private suspend fun sale(): Long {
        val product = newSimpleProduct("منتج-${System.nanoTime()}", opening = 100.0)
        return repo.checkoutPaid(listOf(CartItem(product = product, quantity = q(1.0))))
    }

    private suspend fun purchase(
        supplierId: Long,
        stockItemId: Long,
    ): Long =
        dao.executePurchaseTransaction(
            PurchaseInvoice(
                invoiceNumber = "تُتجاهل",
                supplierId = supplierId,
                supplierName = "مورد",
                totalAmount = m(50.0),
                paidAmount = m(50.0),
                paymentType = "CASH",
                paymentStatus = "PAID",
            ),
            listOf(
                PurchaseItem(
                    purchaseInvoiceId = 0,
                    stockItemId = stockItemId,
                    itemName = "صنف",
                    unit = "pcs",
                    quantity = q(10.0),
                    unitCostMilli = c(5.0),
                    totalCost = m(50.0),
                ),
            ),
        )

    private inline fun assertConstraintViolation(
        message: String,
        block: () -> Unit,
    ) {
        try {
            block()
            fail(message)
        } catch (_: SQLiteConstraintException) {
        }
    }

    // ---------------------------------------------------------------- 3-أ: الترقيم

    @Test
    fun orderNumbers_areSequentialWithDevicePrefix_andCarryDeviceIdAndSeq() =
        runBlocking {
            val ids = listOf(sale(), sale(), sale())
            assertTrue(ids.all { it > 0L })

            val orders = ids.map { dao.getOrderById(it)!! }
            assertEquals(listOf("A-1", "A-2", "A-3"), orders.map { it.orderNumber })
            assertEquals(listOf(1L, 2L, 3L), orders.map { it.seq })
            val deviceId = dao.getDeviceInfo()!!.deviceId
            assertTrue(orders.all { it.deviceId == deviceId })
            assertEquals("A", dao.getDeviceInfo()!!.deviceCode)
        }

    @Test
    fun callerSuppliedNumberIsIgnored_numberComesFromTheTransaction() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 10.0)
            val orderId = repo.checkoutPaid(listOf(CartItem(product = product, quantity = q(1.0))))
            assertEquals("A-1", dao.getOrderById(orderId)!!.orderNumber)
        }

    @Test
    fun failedCheckout_doesNotConsumeANumber() =
        runBlocking {
            val scarce = newSimpleProduct("نادر", opening = 1.0)
            val failed = repo.checkoutPaid(listOf(CartItem(product = scarce, quantity = q(2.0))), paymentMethod = "CARD")
            assertEquals(-1L, failed)

            val okId = sale()
            assertEquals("A-1", dao.getOrderById(okId)!!.orderNumber)
        }

    @Test
    fun thousandSequentialNumbers_haveNoDuplicatesAndNoGaps() =
        runBlocking {
            val issued = (1..1000).map { dao.nextNumber(DocType.ORDER) }
            assertEquals((1L..1000L).toList(), issued.map { it.seq })
            assertEquals(1000, issued.map { it.number }.toSet().size)
            assertEquals("A-1000", issued.last().number)
        }

    @Test
    fun concurrentNumberIssuing_fromManyThreads_hasNoDuplicatesOrGaps() =
        runBlocking {
            val seqs =
                (1..8)
                    .map {
                        async(Dispatchers.Default) { (1..25).map { dao.nextNumber(DocType.ORDER).seq } }
                    }.awaitAll()
                    .flatten()
            assertEquals((1L..200L).toList(), seqs.sorted())
        }

    @Test
    fun eachDocType_hasItsOwnCounter() =
        runBlocking {
            assertEquals("A-1", dao.nextNumber(DocType.ORDER).number)
            assertEquals("A-2", dao.nextNumber(DocType.ORDER).number)
            assertEquals("A-1", dao.nextNumber(DocType.RETURN).number)
            assertEquals("A-1", dao.nextNumber(DocType.PURCHASE).number)
            assertEquals("A-1", dao.nextNumber(DocType.SHIFT).number)
        }

    @Test
    fun changingDeviceCode_affectsOnlyNewNumbers_andRejectsInvalidCodes() =
        runBlocking {
            assertEquals("A-1", dao.nextNumber(DocType.ORDER).number)
            assertTrue(dao.changeDeviceCode(" b2 "))
            assertEquals("B2-2", dao.nextNumber(DocType.ORDER).number)
            assertEquals(false, dao.changeDeviceCode("ABC"))
            assertEquals(false, dao.changeDeviceCode(""))
            assertEquals(false, dao.changeDeviceCode("A-"))
            assertEquals("B2", dao.getDeviceInfo()!!.deviceCode)
        }

    @Test
    fun twoDevices_withDifferentCodes_issueSameSeqButDifferentVisibleNumbers() =
        runBlocking {
            val first = dao.nextNumber(DocType.ORDER)
            // محاكاة جهاز آخر: صف طلب من جهاز مختلف له نفس التسلسل ورمز مختلف
            dao.insertOrder(newOrder().copy(orderNumber = "B-1", deviceId = "other-device-uuid", seq = 1L))
            assertEquals("A-1", first.number)
            assertEquals(1L, first.seq)
            // طلب الجهاز الآخر (seq = 1) لا يتعارض مع طلب هذا الجهاز بنفس التسلسل
            dao.insertOrder(newOrder().copy(orderNumber = first.number, deviceId = first.deviceId, seq = first.seq))
            assertEquals(2, count("orders"))
        }

    @Test
    fun counterSelfHeals_afterRestoreOfRowsOutsideTheCounter() =
        runBlocking {
            val device = dao.ensureDeviceInfo()
            // صف مستعاد برقم 5 لنفس الجهاز بينما العدّاد صفر
            dao.insertOrder(newOrder().copy(orderNumber = "A-5", deviceId = device.deviceId, seq = 5L))
            assertEquals("A-6", dao.nextNumber(DocType.ORDER).number)
        }

    @Test
    fun numberAlreadyUsedByLegacyRow_isSkipped_soASaleNeverFailsOnTheUniqueIndex() =
        runBlocking {
            // صف قديم بلا deviceId/seq يحمل الرقم A-1 (مثلاً بعد استعادة وإعادة إنشاء device_info)
            dao.insertOrder(newOrder().copy(orderNumber = "A-1"))
            val id = sale()
            assertTrue(id > 0L)
            assertEquals("A-2", dao.getOrderById(id)!!.orderNumber)
        }

    @Test
    fun returnsPurchasesAndShifts_getNumbersFromTheirOwnSequences() =
        runBlocking {
            val orderId = sale()
            val order = dao.getOrderById(orderId)!!
            val item = dao.getOrderItemsForOrderSync(orderId).first()
            val returnId = repo.processReturn(order, listOf(item to item.quantity), "سبب", "نقدي")
            assertTrue(returnId > 0L)
            val ret = dao.getReturnTransactionById(returnId)!!
            assertEquals("A-1", ret.returnNumber)
            assertEquals(1L, ret.seq)
            assertEquals(dao.getDeviceInfo()!!.deviceId, ret.deviceId)
            assertEquals(order.orderNumber, ret.orderNumber)

            val supplierId = dao.insertSupplier(Supplier(name = "مورد"))
            val stockItemId =
                dao.insertStockItemNew(
                    StockItem(name = "صنف", unit = "pcs", costPerUnitMilli = c(5.0), stockQuantity = 0L, minStockAlert = 0L),
                )
            val purchaseId = purchase(supplierId, stockItemId)
            assertEquals("A-1", dao.getPurchaseInvoiceById(purchaseId)!!.invoiceNumber)

            val shiftId = dao.startShiftTransaction(Shift(shiftNumber = "", cashierName = "ك", openingCash = m(10.0)))
            val shift = dao.getShiftById(shiftId)!!
            assertEquals("A-1", shift.shiftNumber)
            assertEquals(1L, shift.seq)
            // سبب كاش العهدة يحمل الرقم الصادر لا الفارغ
            assertTrue(dao.getAllCashTransactionsSync().any { it.category == "OPENING_FLOAT" && it.reason.contains("A-1") })
        }

    @Test
    fun editingAPurchaseInvoice_issuesANewNumber_andKeepsTheCancelledOne() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "مورد"))
            val stockItemId =
                dao.insertStockItemNew(
                    StockItem(name = "صنف", unit = "pcs", costPerUnitMilli = c(5.0), stockQuantity = 0L, minStockAlert = 0L),
                )
            val oldId = purchase(supplierId, stockItemId)
            val old = dao.getPurchaseInvoiceById(oldId)!!

            val newId =
                dao.executeUpdatePurchaseInvoiceTransaction(
                    oldId,
                    old.copy(id = 0L),
                    listOf(
                        PurchaseItem(
                            purchaseInvoiceId = 0,
                            stockItemId = stockItemId,
                            itemName = "صنف",
                            unit = "pcs",
                            quantity = q(10.0),
                            unitCostMilli = c(5.0),
                            totalCost = m(50.0),
                        ),
                    ),
                )
            assertTrue(newId > 0L)
            assertEquals("A-1", dao.getPurchaseInvoiceById(oldId)!!.invoiceNumber)
            assertEquals("CANCELLED", dao.getPurchaseInvoiceById(oldId)!!.paymentStatus)
            assertEquals("A-2", dao.getPurchaseInvoiceById(newId)!!.invoiceNumber)
        }

    @Test
    fun closingAShift_withAStaleObject_keepsTheIssuedNumberAndSeq() =
        runBlocking {
            val id = dao.startShiftTransaction(Shift(shiftNumber = "", cashierName = "ك"))
            val stale = Shift(id = id, shiftNumber = "", cashierName = "ك", status = "CLOSED", actualCash = 0L)
            assertTrue(dao.closeShiftTransaction(stale, null))
            val stored = dao.getShiftById(id)!!
            assertEquals("A-1", stored.shiftNumber)
            assertEquals(1L, stored.seq)
            assertNotNull(stored.deviceId)
            assertEquals("CLOSED", stored.status)
        }

    // ---------------------------------------------------------------- 3-ب: القيود الفريدة

    @Test
    fun duplicateOrderNumber_isRejected_andTheOriginalOrderSurvives() =
        runBlocking {
            val first = newOrder().copy(orderNumber = "X-1")
            val firstId = dao.insertOrder(first)
            assertConstraintViolation("رقم طلب مكرر يجب أن يُرفض") { runBlocking { dao.insertOrder(first.copy(totalAmount = m(1.0))) } }
            // ABORT لا REPLACE: الطلب الأصلي لم يُستبدل
            assertEquals(1, count("orders"))
            assertEquals(first.totalAmount, dao.getOrderById(firstId)!!.totalAmount)
        }

    @Test
    fun duplicateDeviceIdAndSeq_isRejected_evenWithDifferentVisibleNumbers() =
        runBlocking {
            dao.insertOrder(newOrder().copy(orderNumber = "X-1", deviceId = "dev", seq = 7L))
            assertConstraintViolation("(deviceId, seq) مكرر يجب أن يُرفض") {
                runBlocking { dao.insertOrder(newOrder().copy(orderNumber = "X-2", deviceId = "dev", seq = 7L)) }
            }
            // الأجهزة المختلفة بنفس التسلسل مسموحة
            dao.insertOrder(newOrder().copy(orderNumber = "Y-7", deviceId = "dev2", seq = 7L))
            assertEquals(2, count("orders"))
        }

    @Test
    fun rowsWithoutNumbering_neverCollideOnTheDeviceSeqIndex() =
        runBlocking {
            dao.insertOrder(newOrder().copy(orderNumber = "OLD-1"))
            dao.insertOrder(newOrder().copy(orderNumber = "OLD-2"))
            assertEquals(2, count("orders"))
        }

    @Test
    fun duplicateReturnPurchaseAndShiftNumbers_areRejected() =
        runBlocking {
            val orderId = dao.insertOrder(newOrder().copy(orderNumber = "O-1"))
            val supplierId = dao.insertSupplier(Supplier(name = "مورد"))
            val shift = Shift(shiftNumber = "S-1", cashierName = "ك", status = "CLOSED")
            dao.insertShift(shift)
            assertConstraintViolation("رقم وردية مكرر") { runBlocking { dao.insertShift(shift) } }

            val invoice =
                PurchaseInvoice(
                    invoiceNumber = "P-1",
                    supplierId = supplierId,
                    supplierName = "مورد",
                    totalAmount = 0L,
                    paidAmount = 0L,
                    paymentStatus = "UNPAID",
                )
            dao.insertPurchaseInvoice(invoice)
            assertConstraintViolation("رقم فاتورة توريد مكرر") { runBlocking { dao.insertPurchaseInvoice(invoice) } }

            val ret =
                ReturnTransaction(
                    returnNumber = "R-1",
                    orderId = orderId,
                    orderNumber = "O-1",
                    totalRefundAmount = 0L,
                )
            dao.insertReturnTransaction(ret)
            assertConstraintViolation("رقم مرتجع مكرر") { runBlocking { dao.insertReturnTransaction(ret) } }
        }

    @Test
    fun username_isUnique_caseInsensitively_andLoginLookupIgnoresCase() =
        runBlocking {
            dao.insertUser(User(username = "Admin", displayName = "م", passwordHash = "x"))
            assertConstraintViolation("اسم مستخدم مكرر") {
                runBlocking { dao.insertUser(User(username = "admin", displayName = "ن", passwordHash = "y")) }
            }
            assertEquals(1, count("users"))
            assertEquals("Admin", dao.getUserByUsername("ADMIN")?.username)
        }

    @Test
    fun blankBarcodes_areStoredAsNull_andNeverCollide() =
        runBlocking {
            val a =
                dao.createProductWithStock(
                    Product(name = "أ", price = m(1.0), barcode = ""),
                    StockItem(name = "أ", unit = "قطعة", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                    emptyList(),
                )
            val b =
                dao.createProductWithStock(
                    Product(name = "ب", price = m(1.0), barcode = "   "),
                    StockItem(name = "ب", unit = "قطعة", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                    emptyList(),
                )
            assertTrue(a > 0L && b > 0L)
            assertNull(dao.getProductById(a)!!.barcode)
            assertNull(dao.getProductById(b)!!.barcode)
            assertEquals(2, count("products"))
        }

    @Test
    fun duplicateProductBarcode_isRejectedByCodeCheck_andByTheIndex() =
        runBlocking {
            fun stock(name: String) = StockItem(name = name, unit = "قطعة", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L)
            val first = dao.createProductWithStock(Product(name = "أ", price = m(1.0), barcode = " 111 "), stock("أ"), 0L, emptyList())
            assertTrue(first > 0L)
            assertEquals("111", dao.getProductById(first)!!.barcode)

            // فحص الكود: يرجع -1 قبل أي كتابة (لا صنف مخزون يتيم)
            val stockItemsBefore = count("stock_items")
            assertEquals(-1L, dao.createProductWithStock(Product(name = "ب", price = m(1.0), barcode = "111"), stock("ب"), 0L, emptyList()))
            assertEquals(stockItemsBefore, count("stock_items"))

            // الفهرس الفريد: طبقة ثانية لو تجاوز أحدهم فحص الكود
            assertConstraintViolation("باركود منتج مكرر") {
                runBlocking { dao.insertProductNew(Product(name = "ج", price = m(1.0), barcode = "111")) }
            }
        }

    @Test
    fun barcodeUniqueness_acrossProductsVariantsAndUnitConversions() =
        runBlocking {
            val product =
                dao.createProductWithStock(
                    Product(name = "منتج", price = m(1.0), barcode = "P-1"),
                    StockItem(name = "منتج", unit = "قطعة", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                    emptyList(),
                )
            val stockItemId = dao.getProductById(product)!!.stockItemId!!
            dao.insertUnitConversion(
                UnitConversion(stockItemId = stockItemId, unitName = "كرتونة", conversionFactor = q(12.0), barcode = "U-1"),
            )

            assertTrue(dao.isBarcodeTaken("P-1"))
            assertTrue(dao.isBarcodeTaken(" U-1 "))
            assertEquals(false, dao.isBarcodeTaken("FREE-1"))
            assertEquals(false, dao.isBarcodeTaken(""))
            assertEquals(false, dao.isBarcodeTaken(null))
            // السجل الجاري تعديله ومادته المرتبطة (نفس الصنف، أخذت باركوده عند الإنشاء) مستثنيان من الفحص
            assertEquals(false, dao.isBarcodeTaken("P-1", exceptProductId = product, exceptStockItemId = stockItemId))
            // باركود وحدة يطابق باركود منتج: يُرفض بالكود عند إنشاء منتج جديد
            assertEquals(
                -1L,
                dao.createProductWithStock(
                    Product(name = "آخر", price = m(1.0), barcode = "U-1"),
                    StockItem(name = "آخر", unit = "قطعة", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                    emptyList(),
                ),
            )
            // ووحدتان بالباركود نفسه مرفوضتان بالفهرس
            assertConstraintViolation("باركود وحدة مكرر") {
                runBlocking {
                    dao.insertUnitConversion(
                        UnitConversion(stockItemId = stockItemId, unitName = "علبة", conversionFactor = q(6.0), barcode = "U-1"),
                    )
                }
            }
            // وحدتان بلا باركود لا تتعارضان
            dao.insertUnitConversion(UnitConversion(stockItemId = stockItemId, unitName = "نصف", conversionFactor = q(6.0)))
            dao.insertUnitConversion(UnitConversion(stockItemId = stockItemId, unitName = "ربع", conversionFactor = q(3.0)))
            assertEquals(3, count("unit_conversions"))
        }

    @Test
    fun generatedBarcodes_areUnique() =
        runBlocking {
            val codes = (1..50).map { dao.generateUniqueBarcode() }
            assertEquals(50, codes.toSet().size)
            assertTrue(codes.all { it.startsWith("BR") })
        }

    @Test
    fun singleOpenShift_isEnforcedByTriggers_onInsertAndOnUpdate() =
        runBlocking {
            AppDatabase.installTriggers(db.openHelper.writableDatabase)

            val open1 = dao.insertShift(Shift(shiftNumber = "T-1", cashierName = "ك", status = "OPEN"))
            assertConstraintViolation("وردية OPEN ثانية يجب أن تُرفض") {
                runBlocking { dao.insertShift(Shift(shiftNumber = "T-2", cashierName = "ك", status = "OPEN")) }
            }
            // وردية مغلقة جديدة مسموحة
            val closed = dao.insertShift(Shift(shiftNumber = "T-3", cashierName = "ك", status = "CLOSED"))
            // إعادة فتح المغلقة وهناك مفتوحة أخرى مرفوضة
            assertConstraintViolation("تحويل وردية إلى OPEN وهناك مفتوحة") {
                runBlocking { dao.updateShift(dao.getShiftById(closed)!!.copy(status = "OPEN")) }
            }
            // تحديث الوردية المفتوحة نفسها (بقاؤها OPEN) لا يُعدّ تعارضاً
            dao.updateShift(dao.getShiftById(open1)!!.copy(notes = "ملاحظة"))
            // بعد إغلاقها تُفتح غيرها
            dao.updateShift(dao.getShiftById(open1)!!.copy(status = "CLOSED"))
            dao.insertShift(Shift(shiftNumber = "T-4", cashierName = "ك", status = "OPEN"))
            assertEquals(
                1,
                db.openHelper.readableDatabase
                    .query("SELECT COUNT(*) FROM shifts WHERE status = 'OPEN'")
                    .use {
                        it.moveToFirst()
                        it.getInt(0)
                    },
            )
        }

    @Test
    fun installingTriggersTwice_isHarmless() =
        runBlocking {
            AppDatabase.installTriggers(db.openHelper.writableDatabase)
            AppDatabase.installTriggers(db.openHelper.writableDatabase)
            dao.insertShift(Shift(shiftNumber = "T-1", cashierName = "ك", status = "OPEN"))
            assertEquals(1, count("shifts"))
        }

    // ---------------------------------------------------------------- النسخ الاحتياطي

    @Test
    fun backup_roundTripsDeviceIdAndSeq_andLegacyBackupsLeaveThemNull() {
        val backup =
            BackupHelper.FullBackupData(
                version = BackupHelper.FORMAT_VERSION,
                orders =
                    listOf(
                        Order(id = 1, orderNumber = "A-9", deviceId = "dev-1", seq = 9L),
                        Order(id = 2, orderNumber = "ORD-OLD"),
                    ),
                shifts = listOf(Shift(id = 3, shiftNumber = "A-2", cashierName = "ك", deviceId = "dev-1", seq = 2L)),
            )
        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(backup))
        val byId = restored.orders.associateBy { it.id }
        assertEquals("dev-1", byId.getValue(1L).deviceId)
        assertEquals(9L, byId.getValue(1L).seq)
        assertNull(byId.getValue(2L).deviceId)
        assertNull(byId.getValue(2L).seq)
        assertEquals(2L, restored.shifts.single().seq)

        val legacy =
            BackupHelper.parseFullBackupJson(
                """{"version":1,"orders":[{"id":5,"orderNumber":"ORD-5","totalAmount":1000}]}""",
            )
        assertNull(legacy.orders.single().deviceId)
        assertNull(legacy.orders.single().seq)
    }

    @Test
    fun backup_restoreTurnsBlankBarcodesIntoNull_andMissingNumbersIntoUniqueFallbacks() {
        val parsed =
            BackupHelper.parseFullBackupJson(
                """{"version":1,
               "products":[{"id":1,"name":"أ","barcode":""},{"id":2,"name":"ب"},{"id":3,"name":"ج","barcode":" 77 "}],
               "orders":[{"id":8,"orderNumber":""},{"id":9}]}""",
            )
        assertEquals(listOf(null, null, "77"), parsed.products.map { it.barcode })
        assertEquals(listOf("ORD-8", "ORD-9"), parsed.orders.map { it.orderNumber })
    }

    @Test
    fun restore_ofLegacyData_withDuplicateBarcodesAndTwoOpenShifts_doesNotFail() =
        runBlocking {
            AppDatabase.installTriggers(db.openHelper.writableDatabase)
            val backup =
                BackupHelper.FullBackupData(
                    version = BackupHelper.FORMAT_VERSION,
                    products =
                        listOf(
                            Product(id = 1, name = "أ", price = 100L, barcode = "DUP"),
                            Product(id = 2, name = "ب", price = 100L, barcode = "DUP"),
                        ),
                    shifts =
                        listOf(
                            Shift(id = 1, shiftNumber = "S-1", cashierName = "ك", startTime = 1_000L, status = "OPEN"),
                            Shift(id = 2, shiftNumber = "S-2", cashierName = "ك", startTime = 2_000L, status = "OPEN"),
                        ),
                )
            dao.restoreFullDatabase(
                ingredients = emptyList(),
                products = backup.products,
                recipes = emptyList(),
                orders = emptyList(),
                orderItems = emptyList(),
                expenses = emptyList(),
                cashTransactions = emptyList(),
                customers = emptyList(),
                suppliers = emptyList(),
                shifts = backup.shifts,
                restoreExtendedData = true,
            )
            val products = dao.getAllProductsSync().sortedBy { it.id }
            assertEquals("DUP", products[0].barcode)
            assertNull(products[1].barcode)
            val shifts = dao.getAllShiftsSync().associateBy { it.id }
            assertEquals("CLOSED", shifts.getValue(1L).status)
            assertEquals("OPEN", shifts.getValue(2L).status)
        }

    // ---------------------------------------------------------------- DocumentNumbers / Barcodes

    @Test
    fun documentNumbers_formatSearchAndScanMatching() {
        assertEquals("A-1042", DocumentNumbers.format("A", 1042L))
        assertTrue(DocumentNumbers.isValidDeviceCode("A"))
        assertTrue(DocumentNumbers.isValidDeviceCode("07"))
        assertEquals(false, DocumentNumbers.isValidDeviceCode("ABC"))
        assertEquals(false, DocumentNumbers.isValidDeviceCode("a"))
        assertEquals("B2", DocumentNumbers.normalizeDeviceCode(" b2 "))

        // البحث: 1042 أو A-1042 أو #A-1042 أو جزء منها
        assertTrue(DocumentNumbers.matches("A-1042", "1042"))
        assertTrue(DocumentNumbers.matches("A-1042", "a-1042"))
        assertTrue(DocumentNumbers.matches("A-1042", "#A-1042"))
        assertTrue(DocumentNumbers.matches("A-1042", ""))
        assertEquals(false, DocumentNumbers.matches("A-1042", "B-1042"))

        // المسح: تطابق كامل فقط، والتسلسل وحده إن لم يكن ملتبساً
        assertTrue(DocumentNumbers.sameNumber("A-1042", "A-1042"))
        assertTrue(DocumentNumbers.sameNumber("A-1042", "1042"))
        assertEquals(false, DocumentNumbers.sameNumber("A-10420", "1042"))
        val numbers = listOf("A-1042", "A-7", "B-7")
        assertEquals("A-1042", DocumentNumbers.findUnique(numbers, "1042") { it })
        assertEquals("A-7", DocumentNumbers.findUnique(numbers, "A-7") { it })
        assertNull(DocumentNumbers.findUnique(numbers, "7") { it })
        assertNull(DocumentNumbers.findUnique(numbers, "999") { it })
    }

    @Test
    fun barcodes_normalize() {
        assertNull(Barcodes.normalize(null))
        assertNull(Barcodes.normalize(""))
        assertNull(Barcodes.normalize("   "))
        assertEquals("123", Barcodes.normalize(" 123 "))
        assertNotEquals("", Barcodes.normalize("x"))
    }
}
