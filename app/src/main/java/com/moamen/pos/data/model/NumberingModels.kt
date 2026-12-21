// نظام الترقيم: هوية الجهاز وعدّادات المستندات. (المرحلة 3-أ من خطة قاعدة البيانات)
package com.moamen.pos.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * هوية هذا الجهاز/الفرع. صف واحد فقط (id = 1) يُنشأ عند أول حاجة لرقم (NumberingDao.ensureDeviceInfo).
 *
 * - [deviceId]: UUID ثابت لا يتغير، يدخل في القيد الفريد (deviceId, seq).
 * - [deviceCode]: رمز قصير (حرف أو رقمان) يظهر في كل رقم مستند للمستخدم مثل `A-1042`.
 *   يجب أن يكون فريداً بين الأجهزة؛ منحه من جهة مركزية مسؤولية طبقة المزامنة (خارج هذه الخطة).
 * - [branchId]: معرّف الفرع، يملؤه تسجيل الجهاز لاحقاً.
 */
@Entity(tableName = "device_info")
data class DeviceInfo(
    @PrimaryKey val id: Long = SINGLETON_ID,
    val deviceId: String,
    val deviceCode: String,
    val branchId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val storeId: String = "",
    val lastBatchNo: Long = 0L,
    val applyingRemote: Boolean = false,
    val syncEnabled: Boolean = false,
    val hlcLast: Long = 0L,
    val clockOffsetMs: Long = 0L,
) {
    companion object {
        const val SINGLETON_ID = 1L
        const val DEFAULT_DEVICE_CODE = "A"
    }
}

/** عدّاد تسلسلي لكل نوع مستند. يُحدَّث دائماً داخل نفس الـ Transaction الذي يُدخل المستند. */
@Entity(tableName = "number_sequences")
data class NumberSequence(
    @PrimaryKey val docType: String,
    val lastValue: Long = 0L,
)

/**
 * أنواع المستندات المرقَّمة. يُخزَّن [name] في `number_sequences.docType`.
 * PURCHASE_RETURN لجدول `purchase_return_transactions` (المرحلة 5-ب). STOCK_COUNT لجدول `stock_counts` (خطة Aronium 5أ).
 */
enum class DocType { ORDER, PURCHASE, RETURN, PURCHASE_RETURN, SHIFT, STOCK_COUNT }

/** نتيجة إصدار رقم: ما يُكتب في أعمدة المستند الثلاثة. */
data class IssuedNumber(
    val deviceId: String,
    val seq: Long,
    /** الرقم الظاهر للمستخدم، مثل `A-1042`. */
    val number: String,
    /** معرّف الفرع من device_info وقت الإصدار (يُختم مع deviceId في أعمدة المستند). */
    val branchId: String? = null,
)

/** هوية مصدر السجل (الجهاز والفرع) التي تُختم على الحركات التشغيلية عند إدراجها. */
data class DeviceOrigin(
    val deviceId: String,
    val branchId: String?,
)
