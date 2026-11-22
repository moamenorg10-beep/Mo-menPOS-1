package com.moamen.pos.util

/**
 * قواعد التحقق من محطة طباعة قبل حفظها (دوال نقية بدون Android فتتختبر مباشرة).
 * بترجع سبب المشكلة كـ [Problem] علشان الشاشة تعرض نص من `strings.xml` بدل نص حرفي هنا.
 */
object PrintStationRules {
    /** أقصى عدد محطات إضافية (غير الافتراضية). */
    const val MAX_EXTRA_STATIONS = 8

    /** بلوتوث وشبكة وUSB حراري، وطابعة النظام ([PrintStation.CONNECTION_SYSTEM]) لمحطة A4. */
    val SUPPORTED_CONNECTIONS: Set<String> = setOf("BLUETOOTH", "NETWORK", "USB", PrintStation.CONNECTION_SYSTEM)

    /** عرض الورق الحراري: 58 و80 مم. A4 ليه رمز لوحده ([PrintStation.PAPER_A4]) ومربوط بطابعة النظام. */
    val SUPPORTED_PAPER_WIDTHS: Set<Int> = setOf(58, 80)

    /**
     * عرض الورق الصح لنوع الاتصال: طابعة النظام دايماً A4، والحراري 58 أو 80 (القيمة الحالية لو سليمة وإلا 80).
     * الشاشة بتستخدمها لما المستخدم يغيّر نوع الاتصال، فما يفضلش ورق A4 مع اتصال حراري أو العكس.
     */
    fun paperFor(
        connectionType: String,
        currentPaper: Int,
    ): Int =
        when {
            connectionType == PrintStation.CONNECTION_SYSTEM -> PrintStation.PAPER_A4
            currentPaper in SUPPORTED_PAPER_WIDTHS -> currentPaper
            else -> DEFAULT_THERMAL_PAPER
        }

    private const val DEFAULT_THERMAL_PAPER = 80

    enum class Problem {
        BLANK_NAME,
        DUPLICATE_NAME,
        BAD_CONNECTION,
        MISSING_BLUETOOTH_ADDRESS,
        BAD_NETWORK_ADDRESS,
        BAD_PORT,
        BAD_PAPER_WIDTH,

        /** فرع USB في الإرسال ما بياخدش معرّف جهاز، فمحطتين USB مش هيتفرقوا (خطر موثّق في الخطة). */
        USB_ALREADY_USED,
    }

    /**
     * أول مشكلة في [candidate] أو null لو سليمة.
     * [others] = كل المحطات التانية (المحطة الافتراضية + الإضافية) من غير المحطة اللي بتتعدّل.
     */
    fun validate(
        candidate: PrintStation,
        others: List<PrintStation>,
    ): Problem? {
        val name = candidate.name.trim()
        if (name.isEmpty()) return Problem.BLANK_NAME
        if (others.any { it.name.trim().equals(name, ignoreCase = true) }) return Problem.DUPLICATE_NAME
        if (candidate.connectionType !in SUPPORTED_CONNECTIONS) return Problem.BAD_CONNECTION
        if (candidate.paperWidth != paperFor(candidate.connectionType, candidate.paperWidth)) return Problem.BAD_PAPER_WIDTH
        return when (candidate.connectionType) {
            PrintStation.CONNECTION_SYSTEM -> null
            "BLUETOOTH" -> if (candidate.bluetoothMacAddress.isBlank()) Problem.MISSING_BLUETOOTH_ADDRESS else null
            "NETWORK" -> networkProblem(candidate)
            "USB" -> if (others.any { it.connectionType == "USB" }) Problem.USB_ALREADY_USED else null
            else -> Problem.BAD_CONNECTION
        }
    }

    private fun networkProblem(candidate: PrintStation): Problem? {
        val ipInvalid = candidate.networkIpAddress.isBlank() || candidate.networkIpAddress.any { it.isWhitespace() }
        return when {
            ipInvalid -> Problem.BAD_NETWORK_ADDRESS
            candidate.networkPort !in 1..65535 -> Problem.BAD_PORT
            else -> null
        }
    }
}
