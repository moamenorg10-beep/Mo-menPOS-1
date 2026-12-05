package com.moamen.pos.util

import com.moamen.pos.data.Barcodes
import org.json.JSONObject

// قراءة حقول JSON المشتركة بين أقسام النسخة الاحتياطية (نقلٌ حرفي من BackupRestorer).
internal fun optMoney(
    obj: JSONObject,
    key: String,
    default: Long = 0L,
): Long {
    if (!obj.has(key)) return default
    return obj.optLong(key, default)
}

internal fun optQty(
    obj: JSONObject,
    key: String,
    default: Long = 0L,
): Long {
    if (!obj.has(key)) return default
    return obj.optLong(key, default)
}

// المرحلة 3-ب: الباركود الفارغ أو الغائب أو null يصير NULL (القيد الفريد يرفض "" المتكرر).
internal fun optBarcode(obj: JSONObject): String? = if (obj.isNull("barcode")) null else Barcodes.normalize(obj.optString("barcode", ""))

// أعمدة الترقيم (deviceId, seq): قابلة لـ null (صفوف بلا ترقيم).
internal fun optDeviceId(obj: JSONObject): String? = if (obj.isNull("deviceId")) null else obj.optString("deviceId", "").ifBlank { null }

internal fun optSeq(obj: JSONObject): Long? = if (obj.isNull("seq")) null else obj.optLong("seq")

// رقم المستند الفارغ/الغائب في نسخة قديمة يأخذ بديلاً مشتقاً من المعرّف كي لا يتكرر "" أو "ORD-000" (القيد الفريد).
internal fun numberOr(
    obj: JSONObject,
    key: String,
    prefix: String,
): String = obj.optString(key, "").ifBlank { "$prefix-${obj.optLong("id", 0)}" }

// المرحلة 7-ب: أعمدة المرحلة 5 (uuid وdeletedAt...). الغائب أو null يصير null؛ والـ uuid الغائب يُولَّد جديداً.
internal fun optLongOrNull(
    obj: JSONObject,
    key: String,
): Long? = if (!obj.has(key) || obj.isNull(key)) null else obj.optLong(key)

// المرحلة 3 (المطبخ): أعمدة رقمية اختيارية (وقت التحضير بالثواني). الغائب أو null أو السالب يصير null.
internal fun optNonNegativeIntOrNull(
    obj: JSONObject,
    key: String,
): Int? = if (!obj.has(key) || obj.isNull(key)) null else obj.optInt(key, -1).takeIf { it >= 0 }

internal fun optStringOrNull(
    obj: JSONObject,
    key: String,
): String? = if (!obj.has(key) || obj.isNull(key)) null else obj.optString(key, "").ifBlank { null }

internal fun optUuid(obj: JSONObject): String =
    optStringOrNull(obj, "uuid") ?: java.util.UUID
        .randomUUID()
        .toString()

internal fun optUnitCost(
    obj: JSONObject,
    key: String,
    default: Long = 0L,
): Long {
    if (!obj.has(key)) return default
    return obj.optLong(key, default)
}

private const val LEGACY_POINT_UNIT = 1000L

/** نقاط الولاء لفاتورة نسخة قديمة بلا حقل النقاط: نقطة لكل 10 جنيه من صافي الفاتورة، ولعميل مسجل فقط. */
internal fun legacyEarnedPoints(obj: JSONObject): Int =
    if (obj.has("customerId") && !obj.isNull("customerId") && obj.optLong("customerId") > 0L) {
        (
            (obj.optLong("totalAmount", 0L) - obj.optLong("taxAmount", 0L) - obj.optLong("deliveryFee", 0L))
                .coerceAtLeast(0L) / LEGACY_POINT_UNIT
        ).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    } else {
        0
    }
