package com.moamen.pos

import com.moamen.pos.domain.printing.BluetoothScanPlan
import com.moamen.pos.domain.printing.DiscoveryMerge
import com.moamen.pos.domain.printing.DiscoveryPermissions
import com.moamen.pos.domain.printing.DiscoverySource
import com.moamen.pos.domain.printing.GuessConfidence
import com.moamen.pos.domain.printing.NetworkEvidence
import com.moamen.pos.domain.printing.PrinterCandidate
import com.moamen.pos.domain.printing.PrinterGuess
import com.moamen.pos.domain.printing.PrinterGuesser
import com.moamen.pos.domain.printing.PrinterKind
import com.moamen.pos.domain.printing.PrinterTestPage
import com.moamen.pos.domain.printing.SubnetPlan
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** منطق اكتشاف الطابعات (المرحلة 9): تخمين النوع، فحص الشبكة، الدمج، الأذونات، صفحة التجربة. كله نقي من غير Android. */
class PrinterDiscoveryLogicTest {
    // ---------------------------------------------------------------- عرض الورق من الاسم

    @Test
    fun paperFromName_readsOnlyExplicitWidths() {
        assertEquals(58, PrinterGuesser.paperFromName("POS-58"))
        assertEquals(80, PrinterGuesser.paperFromName("XP-80C"))
        assertEquals(58, PrinterGuesser.paperFromName("58mm Thermal"))
        // لاحقة عنوان بلوتوث الست خانات (80A1) مش عرض ورق، ولا رقم أطول (5800)
        assertNull(PrinterGuesser.paperFromName("Printer_80A1"))
        assertNull(PrinterGuesser.paperFromName("BT-5800"))
        assertNull(PrinterGuesser.paperFromName(null))
    }

    // ---------------------------------------------------------------- بلوتوث

    private val printerClass = 0x0680
    private val headphonesClass = 0x0414
    private val uncategorized = 0x1F00

    @Test
    fun bluetooth_printerClassWithThermalName_isHighConfidenceThermal() {
        val guess = PrinterGuesser.bluetooth("XP-58", printerClass)
        assertEquals(PrinterKind.THERMAL, guess.kind)
        assertEquals(GuessConfidence.HIGH, guess.confidence)
        assertEquals(58, guess.paperWidth)
    }

    @Test
    fun bluetooth_printerClassAlone_isMediumThermal_defaultingTo58() {
        val guess = PrinterGuesser.bluetooth("MyDevice", printerClass)
        assertEquals(PrinterKind.THERMAL, guess.kind)
        assertEquals(GuessConfidence.MEDIUM, guess.confidence)
        assertEquals(58, guess.paperWidth)
    }

    @Test
    fun bluetooth_weakNameHintWithoutClass_isLowThermal() {
        val guess = PrinterGuesser.bluetooth("Printer_80A1", null)
        assertEquals(PrinterKind.THERMAL, guess.kind)
        assertEquals(GuessConfidence.LOW, guess.confidence)
        assertEquals(58, guess.paperWidth)
    }

    @Test
    fun bluetooth_officePrinterName_isRegularWithA4Paper() {
        val guess = PrinterGuesser.bluetooth("HP DeskJet 2700", printerClass)
        assertEquals(PrinterKind.REGULAR, guess.kind)
        assertEquals(GuessConfidence.HIGH, guess.confidence)
        assertEquals(PrintStation.PAPER_A4, guess.paperWidth)
    }

    @Test
    fun bluetooth_headphonesAndPhones_areNotPrinters() {
        assertEquals(PrinterKind.NOT_PRINTER, PrinterGuesser.bluetooth("JBL Go", headphonesClass).kind)
        assertEquals(PrinterKind.NOT_PRINTER, PrinterGuesser.bluetooth("Galaxy", 0x0204).kind)
        // كاميرا (تصوير من غير بت الطابعة) مش طابعة
        assertEquals(PrinterKind.NOT_PRINTER, PrinterGuesser.bluetooth("Cam", 0x0620).kind)
    }

    @Test
    fun bluetooth_unknownDevice_staysUnknownLow() {
        val guess = PrinterGuesser.bluetooth("ABC123", uncategorized)
        assertEquals(PrinterKind.UNKNOWN, guess.kind)
        assertEquals(GuessConfidence.LOW, guess.confidence)
        assertEquals(PrinterKind.UNKNOWN, PrinterGuesser.bluetooth(null, null).kind)
    }

    // ---------------------------------------------------------------- USB

    @Test
    fun usb_thermalVendorWithPrinterInterface_isHighThermal() {
        val guess = PrinterGuesser.usb(0x04B8, "TM-T20", hasPrinterInterface = true, hasOutEndpoint = true)
        assertEquals(PrinterKind.THERMAL, guess.kind)
        assertEquals(GuessConfidence.HIGH, guess.confidence)
    }

    @Test
    fun usb_officeVendor_isRegular_butOnlyWithPrinterInterface() {
        assertEquals(PrinterKind.REGULAR, PrinterGuesser.usb(0x03F0, null, hasPrinterInterface = true, hasOutEndpoint = true).kind)
        assertEquals(PrinterKind.NOT_PRINTER, PrinterGuesser.usb(0x03F0, null, hasPrinterInterface = false, hasOutEndpoint = true).kind)
    }

    @Test
    fun usb_unknownVendorWithPrinterInterface_isMediumThermal_andOthersAreNotPrinters() {
        val guess = PrinterGuesser.usb(0x1234, null, hasPrinterInterface = true, hasOutEndpoint = true)
        assertEquals(PrinterKind.THERMAL, guess.kind)
        assertEquals(GuessConfidence.MEDIUM, guess.confidence)
        val keyboard = PrinterGuesser.usb(0x046D, "Keyboard", hasPrinterInterface = false, hasOutEndpoint = false)
        assertEquals(PrinterKind.NOT_PRINTER, keyboard.kind)
        assertEquals(PrinterKind.NOT_PRINTER, PrinterGuesser.usb(0x1234, "Gadget", hasPrinterInterface = false, hasOutEndpoint = true).kind)
    }

    @Test
    fun usb_genericChipVendorWithoutPrinterClass_isLowThermal() {
        val guess = PrinterGuesser.usb(0x0416, null, hasPrinterInterface = false, hasOutEndpoint = true)
        assertEquals(PrinterKind.THERMAL, guess.kind)
        assertEquals(GuessConfidence.LOW, guess.confidence)
        assertTrue(PrinterGuesser.isPrinterInterfaceClass(7))
        assertFalse(PrinterGuesser.isPrinterInterfaceClass(3))
    }

    // ---------------------------------------------------------------- الشبكة

    @Test
    fun network_rawPortOnly_isMediumThermal_defaultingTo80() {
        val guess = PrinterGuesser.network(NetworkEvidence(openPorts = setOf(9100)))
        assertEquals(PrinterKind.THERMAL, guess.kind)
        assertEquals(GuessConfidence.MEDIUM, guess.confidence)
        assertEquals(80, guess.paperWidth)
    }

    @Test
    fun network_ippMakesItARegularPrinter() {
        val byPort = PrinterGuesser.network(NetworkEvidence(openPorts = setOf(9100, 631)))
        assertEquals(PrinterKind.REGULAR, byPort.kind)
        assertEquals(GuessConfidence.MEDIUM, byPort.confidence)
        val advertised = PrinterGuesser.network(NetworkEvidence(openPorts = setOf(9100), services = setOf("_ipp._tcp.")))
        assertEquals(GuessConfidence.HIGH, advertised.confidence)
        assertEquals(PrintStation.PAPER_A4, advertised.paperWidth)
    }

    @Test
    fun network_nameBeatsPorts() {
        val thermal = PrinterGuesser.network(NetworkEvidence(openPorts = setOf(9100, 631), name = "XP-58"))
        assertEquals(PrinterKind.THERMAL, thermal.kind)
        assertEquals(GuessConfidence.HIGH, thermal.confidence)
        assertEquals(58, thermal.paperWidth)
        val office = PrinterGuesser.network(NetworkEvidence(openPorts = setOf(9100), name = "HP LaserJet Pro"))
        assertEquals(PrinterKind.REGULAR, office.kind)
        // إبسون XP-4100 (نافثة حبر) مش Xprinter XP-58
        val inkjet = PrinterGuesser.network(NetworkEvidence(openPorts = setOf(9100), name = "EPSON XP-4100 Series"))
        assertEquals(PrinterKind.REGULAR, inkjet.kind)
    }

    @Test
    fun network_lpdAloneIsUnknown_andNothingIsNotAPrinter() {
        assertEquals(PrinterKind.UNKNOWN, PrinterGuesser.network(NetworkEvidence(openPorts = setOf(515))).kind)
        assertEquals(PrinterKind.NOT_PRINTER, PrinterGuesser.network(NetworkEvidence()).kind)
    }

    // ---------------------------------------------------------------- تخطيط فحص الشبكة

    @Test
    fun ipv4_parseAndFormat_roundTrip_andRejectBadInput() {
        assertEquals("192.168.1.50", SubnetPlan.parseIpv4("192.168.1.50")?.let(SubnetPlan::formatIpv4))
        listOf("", "1.2.3", "1.2.3.256", "a.b.c.d", "1.2.3.4.5", "1..3.4", "-1.2.3.4").forEach { assertNull(it, SubnetPlan.parseIpv4(it)) }
    }

    @Test
    fun hosts_fullSlash24_excludesNetworkBroadcastAndSelf() {
        val hosts = SubnetPlan.hostsToProbe("192.168.1.50", 24)
        assertEquals(253, hosts.size)
        assertFalse(hosts.contains("192.168.1.0"))
        assertFalse(hosts.contains("192.168.1.255"))
        assertFalse(hosts.contains("192.168.1.50"))
        assertTrue(hosts.contains("192.168.1.1"))
        assertTrue(hosts.contains("192.168.1.254"))
    }

    @Test
    fun hosts_widerThanSlash24_isClampedToTheDevicesOwnSlash24() {
        val hosts = SubnetPlan.hostsToProbe("10.1.2.3", 16)
        assertEquals(253, hosts.size)
        assertTrue(hosts.all { it.startsWith("10.1.2.") })
    }

    @Test
    fun hosts_narrowerSubnet_staysInsideIt() {
        val hosts = SubnetPlan.hostsToProbe("192.168.1.70", 26) // 192.168.1.64 - .127
        assertEquals(61, hosts.size)
        assertEquals("192.168.1.65", hosts.first())
        assertEquals("192.168.1.126", hosts.last())
        assertFalse(hosts.contains("192.168.1.70"))
    }

    @Test
    fun hosts_neverScansPublicOrBadNetworks() {
        assertTrue(SubnetPlan.hostsToProbe("8.8.8.8", 24).isEmpty())
        assertTrue(SubnetPlan.hostsToProbe("172.32.0.5", 24).isEmpty())
        assertTrue(SubnetPlan.hostsToProbe("not-an-ip", 24).isEmpty())
        assertTrue(SubnetPlan.hostsToProbe("192.168.1.5", 31).isEmpty())
        assertFalse(SubnetPlan.hostsToProbe("172.16.5.5", 24).isEmpty())
        assertFalse(SubnetPlan.hostsToProbe("172.31.5.5", 24).isEmpty())
    }

    // ---------------------------------------------------------------- الدمج

    private fun guess(
        kind: PrinterKind,
        confidence: GuessConfidence = GuessConfidence.MEDIUM,
        paper: Int = 80,
    ) = PrinterGuess(kind, confidence, paper)

    private fun bt(
        name: String,
        mac: String,
        kind: PrinterKind = PrinterKind.THERMAL,
        confidence: GuessConfidence = GuessConfidence.MEDIUM,
        paired: Boolean = false,
    ) = PrinterCandidate(DiscoverySource.BLUETOOTH, name, mac, 9100, guess(kind, confidence, 58), paired)

    private fun net(
        ip: String,
        name: String = "",
        kind: PrinterKind = PrinterKind.THERMAL,
    ) = PrinterCandidate(DiscoverySource.NETWORK, name, ip, 9100, guess(kind))

    private val usb = PrinterCandidate(DiscoverySource.USB, "TM-T20", "04B8:0E15", 9100, guess(PrinterKind.THERMAL, GuessConfidence.HIGH))

    @Test
    fun merge_dedupesSamePrinter_keepsStrongestGuess_andFillsNameAndPairing() {
        val fromBonded = bt("", "AA:BB:CC:DD:EE:FF", confidence = GuessConfidence.LOW, paired = true)
        val fromScan = bt("XP-58", "aa:bb:cc:dd:ee:ff", confidence = GuessConfidence.HIGH)
        val merged = DiscoveryMerge.merge(listOf(fromBonded, fromScan), emptyList())
        assertEquals(1, merged.size)
        val only = merged.single().candidate
        assertEquals("XP-58", only.name)
        assertEquals(GuessConfidence.HIGH, only.guess.confidence)
        assertTrue(only.paired)
    }

    @Test
    fun merge_dropsNotPrinters() {
        val headset = bt("JBL", "11:22:33:44:55:66", kind = PrinterKind.NOT_PRINTER)
        assertTrue(DiscoveryMerge.merge(listOf(headset), emptyList()).isEmpty())
    }

    @Test
    fun merge_marksPrintersAlreadyUsedByAStation() {
        val btStation = PrintStation("st_1", "BLUETOOTH", "XP-58", "AA:BB:CC:DD:EE:FF", "", 9100, 58, "بار")
        val netStation = PrintStation("st_2", "NETWORK", "", "", "192.168.1.60", 9100, 80, "مطبخ")
        val usbStation = PrintStation("st_3", "USB", "", "", "", 9100, 80, "مخزن")
        val found = listOf(bt("XP-58", "aa:bb:cc:dd:ee:ff"), net("192.168.1.60"), net("192.168.1.61"), usb)
        val merged = DiscoveryMerge.merge(found, listOf(btStation, netStation, usbStation))
        val matched = merged.filter { it.matched != null }.map { it.matched?.id }.toSet()
        assertEquals(setOf("st_1", "st_2", "st_3"), matched)
        // اللي لسه مش مضاف بيطلع الأول
        assertEquals("192.168.1.61", merged.first().candidate.address)
    }

    @Test
    fun merge_ordersThermalBeforeRegularBeforeUnknown_thenByConfidence() {
        val regular = net("192.168.1.70", kind = PrinterKind.REGULAR)
        val unknown = net("192.168.1.71", kind = PrinterKind.UNKNOWN)
        val strong = bt("A", "00:00:00:00:00:01", confidence = GuessConfidence.HIGH)
        val weak = bt("B", "00:00:00:00:00:02", confidence = GuessConfidence.LOW)
        val order = DiscoveryMerge.merge(listOf(unknown, regular, weak, strong), emptyList()).map { it.candidate.address }
        assertEquals(listOf("00:00:00:00:00:01", "00:00:00:00:00:02", "192.168.1.70", "192.168.1.71"), order)
    }

    // ---------------------------------------------------------------- المحطة المقترحة

    private val defaultStation = PrintStation(PrintStation.DEFAULT_ID, "NETWORK", "", "", "192.168.1.100", 9100, 80)

    @Test
    fun suggestedStation_buildsEachConnectionType_andPassesTheRules() {
        val bluetooth = DiscoveryMerge.suggestedStation(bt("XP-58", "AA:BB:CC:DD:EE:FF"), "st_a", PrinterKind.THERMAL, 58)
        assertNotNull(bluetooth)
        assertEquals("BLUETOOTH", bluetooth?.connectionType)
        assertEquals("AA:BB:CC:DD:EE:FF", bluetooth?.bluetoothMacAddress)
        assertEquals("XP-58", bluetooth?.bluetoothDeviceName)
        assertEquals(58, bluetooth?.paperWidth)

        val network = DiscoveryMerge.suggestedStation(net("192.168.1.60"), "st_b", PrinterKind.THERMAL, 80)
        assertEquals("NETWORK", network?.connectionType)
        assertEquals("192.168.1.60", network?.networkIpAddress)
        assertEquals(9100, network?.networkPort)

        val usbStation = DiscoveryMerge.suggestedStation(usb, "st_c", PrinterKind.THERMAL, 80)
        assertEquals("USB", usbStation?.connectionType)

        listOfNotNull(bluetooth, network, usbStation).forEach {
            assertNull(PrintStationRules.validate(it.copy(name = "محطة ${it.id}"), listOf(defaultStation)))
        }
    }

    @Test
    fun suggestedStation_regularPrinterBecomesTheA4SystemStation_andBadPaperFallsBackTo80() {
        val a4 = DiscoveryMerge.suggestedStation(net("192.168.1.70", kind = PrinterKind.REGULAR), "st_d", PrinterKind.REGULAR, 80)
        assertEquals(PrintStation.CONNECTION_SYSTEM, a4?.connectionType)
        assertEquals(PrintStation.PAPER_A4, a4?.paperWidth)
        assertTrue(a4?.isA4 == true)
        assertEquals(80, DiscoveryMerge.suggestedStation(net("192.168.1.60"), "st_e", PrinterKind.THERMAL, 72)?.paperWidth)
        assertNull(DiscoveryMerge.suggestedStation(net("192.168.1.60"), "st_f", PrinterKind.NOT_PRINTER, 80))
    }

    // ---------------------------------------------------------------- الأذونات

    private val connect = DiscoveryPermissions.BLUETOOTH_CONNECT
    private val scan = DiscoveryPermissions.BLUETOOTH_SCAN
    private val location = DiscoveryPermissions.LOCATION

    @Test
    fun permissions_android12AndNewer_needConnectAndScan() {
        assertEquals(listOf(connect, scan), DiscoveryPermissions.requestable(33))
        assertEquals(listOf(connect, scan), DiscoveryPermissions.missing(31, emptySet()))
        assertEquals(listOf(scan), DiscoveryPermissions.missing(34, setOf(connect)))
        assertTrue(DiscoveryPermissions.missing(34, setOf(connect, scan)).isEmpty())
        assertEquals(BluetoothScanPlan.UNAVAILABLE, DiscoveryPermissions.plan(33, emptySet()))
        assertEquals(BluetoothScanPlan.UNAVAILABLE, DiscoveryPermissions.plan(33, setOf(scan)))
        assertEquals(BluetoothScanPlan.PAIRED_ONLY, DiscoveryPermissions.plan(33, setOf(connect)))
        assertEquals(BluetoothScanPlan.FULL, DiscoveryPermissions.plan(33, setOf(connect, scan)))
    }

    @Test
    fun permissions_android11AndOlder_needLocationOnlyForScanning() {
        assertEquals(listOf(location), DiscoveryPermissions.requestable(30))
        assertEquals(listOf(location), DiscoveryPermissions.missing(24, emptySet()))
        assertEquals(BluetoothScanPlan.PAIRED_ONLY, DiscoveryPermissions.plan(30, emptySet()))
        assertEquals(BluetoothScanPlan.FULL, DiscoveryPermissions.plan(30, setOf(location)))
        // أذونات أندرويد 12 ما بتفرقش على إصدار قديم
        assertEquals(BluetoothScanPlan.PAIRED_ONLY, DiscoveryPermissions.plan(29, setOf(connect, scan)))
    }

    // ---------------------------------------------------------------- صفحة التجربة

    private val esc = 0x1B.toByte()
    private val init = byteArrayOf(esc, 0x40)
    private val cut = byteArrayOf(0x1D, 0x56, 0x42, 0x00)

    private fun textLines(bytes: ByteArray): List<String> =
        String(bytes, Charsets.ISO_8859_1)
            .split('\n')
            .map { line -> line.filter { it.code in 0x20..0x7E } }
            .filter { it.isNotBlank() }

    @Test
    fun testPage_startsWithInit_endsWithCut_andFitsThePaper() {
        for ((paper, columns) in listOf(58 to 32, 80 to 48)) {
            val bytes = PrinterTestPage.bytes(paper, "BLUETOOTH", "AA:BB:CC:DD:EE:FF")
            assertEquals(init.toList(), bytes.take(2))
            assertEquals(cut.toList(), bytes.takeLast(4))
            assertEquals(columns, PrinterTestPage.columnsFor(paper))
            assertTrue(textLines(bytes).all { it.length <= columns + 8 })
            assertTrue(textLines(bytes).contains(PrinterTestPage.ruler(columns)))
        }
    }

    @Test
    fun testPage_ruler_isExactlyThePaperWidth_andTextIsPlainAscii() {
        assertEquals(32, PrinterTestPage.ruler(32).length)
        assertEquals("+", PrinterTestPage.ruler(32).take(1))
        assertEquals("+", PrinterTestPage.ruler(32).takeLast(1))
        assertEquals("ab?d", PrinterTestPage.ascii("abجd", 32))
        assertEquals("abc", PrinterTestPage.ascii("abcdef", 3))
        val text = textLines(PrinterTestPage.bytes(58, "USB", "04B8:0E15"))
        assertTrue(text.any { it.contains("Paper: 58 mm (32 cols)") })
        // عرض غير مدعوم بيتعامل كـ 80
        assertEquals(48, PrinterTestPage.columnsFor(72))
        assertTrue(textLines(PrinterTestPage.bytes(72, "USB", "x")).any { it.contains("Paper: 80 mm (48 cols)") })
    }
}
