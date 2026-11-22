package com.moamen.pos.domain.printing

/**
 * تخطيط فحص الشبكة المحلية (دوال نقية): العناوين اللي ينفع نفحصها حوالين عنوان الجهاز.
 * الفحص بيقتصر على شبكات خاصة (10.x و172.16-31.x و192.168.x) وعلى 254 عنوان على الأكتر (شبكة /24)،
 * فمستحيل يفحص إنترنت ولا شبكة كبيرة.
 */
object SubnetPlan {
    /** أصغر طول بادئة بنفحصه كامل (/24 = 254 عنوان). الشبكات الأكبر بنقتصر فيها على الـ /24 اللي فيها الجهاز. */
    const val MIN_PREFIX = 24
    private const val MAX_PREFIX = 30
    private const val OCTETS = 4
    private const val OCTET_MAX = 255L
    private const val BITS_PER_OCTET = 8
    private const val ADDRESS_BITS = 32
    private const val OCTET_MASK = 0xFFL
    private const val ALL_ONES = 0xFFFFFFFFL
    private const val PREFIX_10 = 10L
    private const val PREFIX_172 = 172L
    private const val PREFIX_172_LOW = 16L
    private const val PREFIX_172_HIGH = 31L
    private const val PREFIX_192 = 192L
    private const val PREFIX_192_SECOND = 168L

    /** عنوان IPv4 كرقم (أربع خانات من 0 إلى 255) أو null لو الصيغة غلط. */
    fun parseIpv4(text: String): Long? {
        val parts = text.trim().split(".")
        if (parts.size != OCTETS) return null
        var value = 0L
        for (part in parts) {
            val octet = part.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toLongOrNull() ?: return null
            if (octet > OCTET_MAX) return null
            value = (value shl BITS_PER_OCTET) or octet
        }
        return value
    }

    fun formatIpv4(value: Long): String =
        (OCTETS - 1 downTo 0).joinToString(".") { ((value shr (it * BITS_PER_OCTET)) and OCTET_MASK).toString() }

    /** هل العنوان خاص (آمن نفحصه)؟ */
    fun isPrivate(value: Long): Boolean {
        val first = (value shr (BITS_PER_OCTET * 3)) and OCTET_MASK
        val second = (value shr (BITS_PER_OCTET * 2)) and OCTET_MASK
        return first == PREFIX_10 ||
            (first == PREFIX_172 && second in PREFIX_172_LOW..PREFIX_172_HIGH) ||
            (first == PREFIX_192 && second == PREFIX_192_SECOND)
    }

    /**
     * عناوين الشبكة اللي تتفحص: كل عناوين الشبكة ما عدا عنوان الشبكة والبث وعنوان الجهاز نفسه.
     * [prefixLength] أصغر من [MIN_PREFIX] بيتقصّ على الـ /24 اللي فيها الجهاز. فاضية لو العنوان غلط أو مش خاص أو الشبكة ضيقة جداً.
     */
    fun hostsToProbe(
        localIp: String,
        prefixLength: Int,
    ): List<String> {
        val local = parseIpv4(localIp)
        val prefix = prefixLength.coerceAtLeast(MIN_PREFIX)
        if (local == null || !isPrivate(local) || prefix > MAX_PREFIX) return emptyList()
        val mask = (ALL_ONES shl (ADDRESS_BITS - prefix)) and ALL_ONES
        val network = local and mask
        val broadcast = network or (mask.inv() and ALL_ONES)
        return ((network + 1) until broadcast).filter { it != local }.map(::formatIpv4)
    }
}
