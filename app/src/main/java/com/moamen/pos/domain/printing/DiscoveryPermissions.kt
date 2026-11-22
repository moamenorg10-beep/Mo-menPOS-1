package com.moamen.pos.domain.printing

/** اللي ينفع الفحص يعمله في البلوتوث حسب الأذونات الممنوحة. */
enum class BluetoothScanPlan {
    /** قائمة المقترنة + البحث عن الأجهزة القريبة غير المقترنة. */
    FULL,

    /** المقترنة بس (إذن البحث ناقص). */
    PAIRED_ONLY,

    /** مفيش وصول للبلوتوث خالص (إذن الاتصال مرفوض). */
    UNAVAILABLE,
}

/**
 * أذونات اكتشاف الطابعات (دوال نقية بـ [sdkInt] مرّر، فتتختبر من غير جهاز).
 * أندرويد 12 (API 31) وأحدث: `BLUETOOTH_CONNECT` لقراءة المقترنة و`BLUETOOTH_SCAN` للبحث. أندرويد 11 وأقدم: قراءة المقترنة من غير
 * إذن وقت التشغيل، والبحث عن القريبة بيحتاج إذن الموقع (قيد أندرويد مش بنقرأ الموقع). الشبكة وUSB مالهمش أذونات وقت تشغيل
 * هنا (إذن USB بيتطلب لكل جهاز وقت الاستخدام).
 */
object DiscoveryPermissions {
    const val BLUETOOTH_CONNECT = "android.permission.BLUETOOTH_CONNECT"
    const val BLUETOOTH_SCAN = "android.permission.BLUETOOTH_SCAN"
    const val LOCATION = "android.permission.ACCESS_COARSE_LOCATION"
    private const val API_S = 31

    /** الأذونات اللي بتتطلب وقت التشغيل لفحص البلوتوث الكامل على إصدار [sdkInt]. */
    fun requestable(sdkInt: Int): List<String> = if (sdkInt >= API_S) listOf(BLUETOOTH_CONNECT, BLUETOOTH_SCAN) else listOf(LOCATION)

    /** الأذونات الناقصة من [granted] (فاضية = مفيش حاجة تتطلب). */
    fun missing(
        sdkInt: Int,
        granted: Set<String>,
    ): List<String> = requestable(sdkInt).filter { it !in granted }

    fun plan(
        sdkInt: Int,
        granted: Set<String>,
    ): BluetoothScanPlan =
        if (sdkInt >= API_S) {
            when {
                BLUETOOTH_CONNECT !in granted -> BluetoothScanPlan.UNAVAILABLE
                BLUETOOTH_SCAN in granted -> BluetoothScanPlan.FULL
                else -> BluetoothScanPlan.PAIRED_ONLY
            }
        } else if (LOCATION in granted) {
            BluetoothScanPlan.FULL
        } else {
            BluetoothScanPlan.PAIRED_ONLY
        }
}
