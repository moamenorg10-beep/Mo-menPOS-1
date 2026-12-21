package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.DeviceInfo
import com.moamen.pos.data.model.DeviceOrigin
import com.moamen.pos.data.model.DocType
import com.moamen.pos.data.model.IssuedNumber
import com.moamen.pos.data.model.NumberSequence
import java.util.UUID

/**
 * ترقيم المستندات (المرحلة 3-أ). جزء من PosDao.
 *
 * القاعدة: [nextNumber] تُستدعى **فقط من داخل @Transaction** الذي يُدخل المستند نفسه
 * (البيع، المرتجع، التوريد، فتح الوردية). لو فشلت المعاملة يُتراجع عن زيادة العدّاد معها،
 * فلا تظهر فجوات في الأرقام بسبب عمليات فاشلة. ولأن Room ينفّذ المعاملات الكتابية تسلسلياً،
 * لا يحصل تكرار حتى لو جاء الطلب من خيوط مختلفة.
 */
interface NumberingDao {
    // --- هوية الجهاز ---
    @Query("SELECT * FROM device_info WHERE id = 1")
    suspend fun getDeviceInfo(): DeviceInfo?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDeviceInfoIfAbsent(info: DeviceInfo): Long

    @Query("UPDATE device_info SET deviceCode = :code WHERE id = 1")
    suspend fun setDeviceCode(code: String)

    // --- العدّادات ---
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSequenceIfAbsent(sequence: NumberSequence): Long

    @Query("SELECT lastValue FROM number_sequences WHERE docType = :docType")
    suspend fun getSequenceValue(docType: String): Long?

    @Query("UPDATE number_sequences SET lastValue = :value WHERE docType = :docType")
    suspend fun setSequenceValue(
        docType: String,
        value: Long,
    )

    // --- فحوص الترميم الذاتي (بعد استعادة نسخة أو إعادة إنشاء device_info) ---
    @Query("SELECT COALESCE(MAX(seq), 0) FROM orders WHERE deviceId = :deviceId")
    suspend fun maxSeqOfOrders(deviceId: String): Long

    @Query("SELECT COALESCE(MAX(seq), 0) FROM purchase_invoices WHERE deviceId = :deviceId")
    suspend fun maxSeqOfPurchaseInvoices(deviceId: String): Long

    @Query("SELECT COALESCE(MAX(seq), 0) FROM return_transactions WHERE deviceId = :deviceId")
    suspend fun maxSeqOfReturns(deviceId: String): Long

    @Query("SELECT COALESCE(MAX(seq), 0) FROM shifts WHERE deviceId = :deviceId")
    suspend fun maxSeqOfShifts(deviceId: String): Long

    @Query("SELECT COUNT(*) FROM orders WHERE orderNumber = :number")
    suspend fun countOrdersByNumber(number: String): Int

    @Query("SELECT COUNT(*) FROM purchase_invoices WHERE invoiceNumber = :number")
    suspend fun countPurchaseInvoicesByNumber(number: String): Int

    @Query("SELECT COUNT(*) FROM return_transactions WHERE returnNumber = :number")
    suspend fun countReturnsByNumber(number: String): Int

    @Query("SELECT COUNT(*) FROM shifts WHERE shiftNumber = :number")
    suspend fun countShiftsByNumber(number: String): Int

    @Query("SELECT COALESCE(MAX(seq), 0) FROM purchase_return_transactions WHERE deviceId = :deviceId")
    suspend fun maxSeqOfPurchaseReturns(deviceId: String): Long

    @Query("SELECT COUNT(*) FROM purchase_return_transactions WHERE returnNumber = :number")
    suspend fun countPurchaseReturnsByNumber(number: String): Int

    @Query("SELECT COALESCE(MAX(seq), 0) FROM stock_counts WHERE deviceId = :deviceId")
    suspend fun maxSeqOfStockCounts(deviceId: String): Long

    @Query("SELECT COUNT(*) FROM stock_counts WHERE countNumber = :number")
    suspend fun countStockCountsByNumber(number: String): Int

    /** يرجع هوية الجهاز، وينشئها (رمز `A` افتراضياً) عند أول استدعاء. */
    @Transaction
    suspend fun ensureDeviceInfo(): DeviceInfo {
        getDeviceInfo()?.let { return it }
        insertDeviceInfoIfAbsent(
            DeviceInfo(
                deviceId = UUID.randomUUID().toString(),
                deviceCode = DeviceInfo.DEFAULT_DEVICE_CODE,
            ),
        )
        return checkNotNull(getDeviceInfo()) { "device_info_missing" }
    }

    /**
     * هوية الجهاز والفرع لختمها على حركة تشغيلية (كاش، مصروف، حركة مخزون، دفعة عميل).
     * تُنشئ device_info كسولاً مثل [nextNumber]. تُستدعى من داخل معاملة الحركة.
     */
    @Transaction
    suspend fun currentOrigin(): DeviceOrigin {
        val device = ensureDeviceInfo()
        return DeviceOrigin(deviceId = device.deviceId, branchId = device.branchId)
    }

    /**
     * يغيّر رمز الجهاز (حرف أو رقمان). يرجع false إن كان الرمز غير صالح.
     * الأرقام الصادرة سابقاً لا تتغير؛ الجديدة فقط تحمل الرمز الجديد.
     */
    @Transaction
    suspend fun changeDeviceCode(rawCode: String): Boolean {
        val code = DocumentNumbers.normalizeDeviceCode(rawCode)
        if (!DocumentNumbers.isValidDeviceCode(code)) return false
        ensureDeviceInfo()
        setDeviceCode(code)
        return true
    }

    @Transaction
    suspend fun maxIssuedSeq(
        docType: DocType,
        deviceId: String,
    ): Long =
        when (docType) {
            DocType.ORDER -> maxSeqOfOrders(deviceId)
            DocType.PURCHASE -> maxSeqOfPurchaseInvoices(deviceId)
            DocType.RETURN -> maxSeqOfReturns(deviceId)
            DocType.SHIFT -> maxSeqOfShifts(deviceId)
            DocType.PURCHASE_RETURN -> maxSeqOfPurchaseReturns(deviceId)
            DocType.STOCK_COUNT -> maxSeqOfStockCounts(deviceId)
        }

    @Transaction
    suspend fun isNumberTaken(
        docType: DocType,
        number: String,
    ): Boolean =
        when (docType) {
            DocType.ORDER -> countOrdersByNumber(number) > 0
            DocType.PURCHASE -> countPurchaseInvoicesByNumber(number) > 0
            DocType.RETURN -> countReturnsByNumber(number) > 0
            DocType.SHIFT -> countShiftsByNumber(number) > 0
            DocType.PURCHASE_RETURN -> countPurchaseReturnsByNumber(number) > 0
            DocType.STOCK_COUNT -> countStockCountsByNumber(number) > 0
        }

    /**
     * يصدر الرقم التالي للمستند ويحفظ العدّاد. لا تستدعها خارج معاملة تُدخل المستند.
     *
     * يأخذ الأكبر بين العدّاد المخزَّن وأعلى تسلسل موجود فعلاً لهذا الجهاز، فيصلح نفسه بعد
     * استعادة نسخة احتياطية. ثم يتخطى أي رقم ظاهر مستعمل (مثلاً بعد إعادة إنشاء device_info
     * بنفس الرمز مع بيانات مستعادة)، كي لا يفشل بيع صحيح بسبب القيد الفريد.
     */
    @Transaction
    suspend fun nextNumber(docType: DocType): IssuedNumber {
        val device = ensureDeviceInfo()
        insertSequenceIfAbsent(NumberSequence(docType = docType.name, lastValue = 0L))
        var next = maxOf(getSequenceValue(docType.name) ?: 0L, maxIssuedSeq(docType, device.deviceId)) + 1L
        var number = DocumentNumbers.format(device.deviceCode, next)
        while (isNumberTaken(docType, number)) {
            next += 1L
            number = DocumentNumbers.format(device.deviceCode, next)
        }
        setSequenceValue(docType.name, next)
        return IssuedNumber(deviceId = device.deviceId, seq = next, number = number, branchId = device.branchId)
    }
}
