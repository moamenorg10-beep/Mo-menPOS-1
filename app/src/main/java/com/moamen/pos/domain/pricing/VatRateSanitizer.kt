package com.moamen.pos.domain.pricing

/**
 * ينظّف نسبة الضريبة المخزنة. دالة نقية (بلا Android) كي تُختبر مباشرة.
 *
 * الأولوية: النص الدقيق [exactText] إن كان رقمًا محدودًا، ثم القيمة القديمة [legacyValue]،
 * ثم الافتراضي 14.0. أي قيمة تُحصر بين 0 و100. NaN وInfinity تُعامل كقيمة تالفة.
 */
internal fun sanitizeStoredVatRate(
    exactText: String?,
    legacyValue: Double?,
): Double {
    val exact = exactText?.toDoubleOrNull()
    if (exact != null && exact.isFinite()) return exact.coerceIn(0.0, 100.0)
    if (legacyValue != null && legacyValue.isFinite()) return legacyValue.coerceIn(0.0, 100.0)
    return 14.0
}
