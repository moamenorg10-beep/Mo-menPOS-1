package com.moamen.pos.domain.printing

import com.moamen.pos.util.PrintStation

/** الأدلة اللي اتجمعت عن عنوان IP في الشبكة: المنافذ المفتوحة والخدمات المعلنة (mDNS) والاسم المعلن. */
data class NetworkEvidence(
    val openPorts: Set<Int> = emptySet(),
    val services: Set<String> = emptySet(),
    val name: String? = null,
)

/**
 * تخمين نوع الطابعة (حراري ولا عادية) وعرض ورقها من اللي نعرفه عنها (دوال نقية من غير Android).
 * التخمين **ترجيح مش ضمان** (راجع [PrinterKind]): بيتأكد بطباعة تجريبية ويتعدّل يدوي.
 */
object PrinterGuesser {
    const val PAPER_58 = 58
    const val PAPER_80 = 80

    const val PORT_RAW = 9100
    const val PORT_IPP = 631
    const val PORT_LPD = 515

    /** المنافذ اللي بيفحصها الماسح على كل عنوان في الشبكة. */
    val PROBE_PORTS: List<Int> = listOf(PORT_RAW, PORT_IPP, PORT_LPD)

    // فئات بلوتوث (android.bluetooth.BluetoothClass): الفئة الرئيسية = deviceClass & 0x1F00، وبت الطابعة 0x0080 في فئة التصوير
    private const val BT_MAJOR_MASK = 0x1F00
    private const val BT_MAJOR_IMAGING = 0x0600
    private const val BT_PRINTER_BIT = 0x0080
    private val BT_NON_PRINTER_MAJORS = setOf(0x0100, 0x0200, 0x0300, 0x0400, 0x0500, 0x0700, 0x0800, 0x0900)

    private const val CLASS_PRINTER_USB = 7
    private const val SERVICE_RAW = "_pdl-datastream"
    private const val SERVICE_IPP = "_ipp"
    private const val SERVICE_LPD = "_printer"

    // معرّفات شركات USB: طابعات الإيصالات (إبسون وستار وستيزن وبيكسولون وكستم وشرايح الطابعات الصينية الشائعة)
    private val USB_THERMAL_VENDORS =
        setOf(0x04B8, 0x0519, 0x1D90, 0x1504, 0x0DD4, 0x154F, 0x0416, 0x0483, 0x0FE6, 0x28E9, 0x1FC9, 0x6868, 0x20D1)

    // معرّفات شركات USB للطابعات المكتبية (HP وCanon وBrother وSamsung وLexmark وRicoh وKyocera وXerox وOki وKonica وSharp)
    private val USB_REGULAR_VENDORS =
        setOf(0x03F0, 0x04A9, 0x04F9, 0x04E8, 0x043D, 0x05CA, 0x0482, 0x0924, 0x06BC, 0x132B, 0x04DD)

    private val THERMAL_STRONG =
        listOf(
            "xprinter",
            "gprinter",
            "bixolon",
            "rongta",
            "munbyn",
            "hprt",
            "zjiang",
            "sunmi",
            "citizen",
            "thermal",
            "receipt",
            "tm-t",
            "tm-m",
            "tm-p",
            "tm-u",
            "tsp1",
            "tsp6",
            "tsp7",
            "tsp8",
            "srp-",
            "ct-s",
            "pos-",
            "pos5",
            "pos8",
            "xp-58",
            "xp-80",
            "xp-n",
            "xp-q",
            "xp-t",
            "xp-c",
            "xp58",
            "xp80",
            "mtp-",
            "mpt-",
            "rpp",
            "pt-210",
            "pt210",
            "spp-r",
            "gp-5",
            "gp-l",
            "gp-u",
            "gp58",
            "gp80",
            "58mm",
            "80mm",
        )

    private val REGULAR_CONTAINS =
        listOf(
            "laserjet",
            "deskjet",
            "officejet",
            "designjet",
            "photosmart",
            "pixma",
            "ecotank",
            "inkjet",
            "laser",
            "canon",
            "brother",
            "lexmark",
            "kyocera",
            "ricoh",
            "xerox",
            "konica",
            "dcp-",
            "mfc-",
            "hl-l",
            "epson l",
            "epson et-",
            "epson wf-",
            "epson xp-",
            "epson ec-",
            "epson workforce",
            "epson expression",
        )

    private val REGULAR_TOKENS = setOf("hp", "envy")
    private val WEAK_THERMAL_TOKENS = setOf("printer", "pos")
    private val TOKEN_SPLIT = Regex("[^a-z0-9]+")
    private val PAPER_IN_NAME = Regex("(?<![0-9])(58|80)(?:mm|[a-z]{0,2})?(?![0-9a-z])")

    private enum class NameHint { THERMAL_STRONG, THERMAL_WEAK, REGULAR, NONE }

    private fun nameHint(name: String?): NameHint {
        val lower = name?.lowercase().orEmpty()
        if (lower.isBlank()) return NameHint.NONE
        val tokens = lower.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
        return when {
            REGULAR_CONTAINS.any { lower.contains(it) } || tokens.any { it in REGULAR_TOKENS } -> NameHint.REGULAR
            THERMAL_STRONG.any { lower.contains(it) } -> NameHint.THERMAL_STRONG
            tokens.any { it in WEAK_THERMAL_TOKENS } -> NameHint.THERMAL_WEAK
            else -> NameHint.NONE
        }
    }

    /** عرض الورق المذكور صراحة في الاسم (58 أو 80، زي «POS-58» و«XP-80C»)، أو null لو مش مذكور. */
    fun paperFromName(name: String?): Int? =
        name
            ?.lowercase()
            ?.let { PAPER_IN_NAME.find(it) }
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()

    private fun regular(confidence: GuessConfidence) = PrinterGuess(PrinterKind.REGULAR, confidence, PrintStation.PAPER_A4)

    private fun thermal(
        confidence: GuessConfidence,
        paper: Int,
    ) = PrinterGuess(PrinterKind.THERMAL, confidence, paper)

    private fun notPrinter() = PrinterGuess(PrinterKind.NOT_PRINTER, GuessConfidence.HIGH, PAPER_80)

    private fun isBluetoothPrinterClass(deviceClass: Int) = deviceClass and BT_MAJOR_MASK == BT_MAJOR_IMAGING && deviceClass and BT_PRINTER_BIT != 0

    /**
     * طابعة بلوتوث: [deviceClass] هو `BluetoothClass.deviceClass` (null لو مش متاح). طابعات الإيصالات المحمولة غالباً 58 مم.
     */
    @Suppress("CyclomaticComplexMethod")
    fun bluetooth(
        name: String?,
        deviceClass: Int?,
    ): PrinterGuess {
        val hint = nameHint(name)
        val printerClass = deviceClass != null && isBluetoothPrinterClass(deviceClass)
        val paper = paperFromName(name) ?: PAPER_58
        val major = deviceClass?.let { it and BT_MAJOR_MASK }
        return when {
            hint == NameHint.REGULAR -> regular(if (printerClass) GuessConfidence.HIGH else GuessConfidence.MEDIUM)
            hint == NameHint.THERMAL_STRONG -> thermal(if (printerClass) GuessConfidence.HIGH else GuessConfidence.MEDIUM, paper)
            printerClass -> thermal(if (hint == NameHint.THERMAL_WEAK) GuessConfidence.HIGH else GuessConfidence.MEDIUM, paper)
            hint == NameHint.THERMAL_WEAK -> thermal(GuessConfidence.LOW, paper)
            major != null && (major in BT_NON_PRINTER_MAJORS || major == BT_MAJOR_IMAGING) -> notPrinter()
            else -> PrinterGuess(PrinterKind.UNKNOWN, GuessConfidence.LOW, paper)
        }
    }

    /**
     * جهاز USB: [hasPrinterInterface] لو فيه واجهة فئة الطابعات (7)، و[hasOutEndpoint] لو فيه نقطة إرسال (الإرسال الحالي
     * بيقبل أي جهاز بنقطة إرسال). من غير أي منهم مش طابعة.
     */
    @Suppress("CyclomaticComplexMethod")
    fun usb(
        vendorId: Int,
        productName: String?,
        hasPrinterInterface: Boolean,
        hasOutEndpoint: Boolean,
    ): PrinterGuess {
        val hint = nameHint(productName)
        val paper = paperFromName(productName) ?: PAPER_80
        val vendorThermal = vendorId in USB_THERMAL_VENDORS
        val vendorRegular = vendorId in USB_REGULAR_VENDORS
        return when {
            !hasPrinterInterface && !hasOutEndpoint -> notPrinter()
            !hasPrinterInterface && (hint == NameHint.REGULAR || vendorRegular) -> notPrinter()
            hint == NameHint.REGULAR || vendorRegular -> regular(GuessConfidence.HIGH)
            hasPrinterInterface && (hint == NameHint.THERMAL_STRONG || vendorThermal) -> thermal(GuessConfidence.HIGH, paper)
            hasPrinterInterface -> thermal(GuessConfidence.MEDIUM, paper)
            hint == NameHint.THERMAL_STRONG -> thermal(GuessConfidence.MEDIUM, paper)
            vendorThermal -> thermal(GuessConfidence.LOW, paper)
            else -> notPrinter()
        }
    }

    /** هل فئة واجهة USB دي فئة الطابعات؟ (علشان الماسح ما يحطش الرقم 7 حرفي). */
    fun isPrinterInterfaceClass(interfaceClass: Int) = interfaceClass == CLASS_PRINTER_USB

    /**
     * طابعة شبكة من الأدلة: منفذ 9100 (طباعة خام) من غير IPP = حراري غالباً. IPP (منفذ 631 أو إعلان `_ipp`) = طابعة مكتبية
     * (محطة A4 بطابعة النظام) إلا لو الاسم واضح إنه حراري. LPD لوحده مش بيتطبع عليه ESC/POS فبيبقى غير مؤكد.
     */
    @Suppress("CyclomaticComplexMethod")
    fun network(evidence: NetworkEvidence): PrinterGuess {
        val hasRaw = PORT_RAW in evidence.openPorts || evidence.services.any { it.startsWith(SERVICE_RAW) }
        val hasIpp = PORT_IPP in evidence.openPorts || evidence.services.any { it.startsWith(SERVICE_IPP) }
        val hasLpd = PORT_LPD in evidence.openPorts || evidence.services.any { it.startsWith(SERVICE_LPD) }
        val hint = nameHint(evidence.name)
        val paper = paperFromName(evidence.name) ?: PAPER_80
        return when {
            !hasRaw && !hasIpp && !hasLpd -> notPrinter()
            hint == NameHint.THERMAL_STRONG && hasRaw -> thermal(GuessConfidence.HIGH, paper)
            hint == NameHint.REGULAR -> regular(GuessConfidence.HIGH)
            hasIpp -> regular(if (evidence.services.any { it.startsWith(SERVICE_IPP) }) GuessConfidence.HIGH else GuessConfidence.MEDIUM)
            hasRaw -> thermal(GuessConfidence.MEDIUM, paper)
            else -> PrinterGuess(PrinterKind.UNKNOWN, GuessConfidence.LOW, paper)
        }
    }
}
