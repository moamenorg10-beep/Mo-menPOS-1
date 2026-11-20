package com.moamen.pos

import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules
import com.moamen.pos.util.PrintStationRules.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** قواعد التحقق من المحطة: دوال نقية بدون Android. */
class PrintStationRulesTest {
    private val default = PrintStation(PrintStation.DEFAULT_ID, "BLUETOOTH", "XP-58", "AA:BB", "192.168.1.100", 9100, 58)

    private fun network(
        name: String = "مطبخ",
        ip: String = "192.168.1.60",
        port: Int = 9100,
        paper: Int = 80,
    ) = PrintStation("st_1", "NETWORK", "", "", ip, port, paper, name)

    @Test
    fun validNetworkStation_hasNoProblem() {
        assertNull(PrintStationRules.validate(network(), listOf(default)))
    }

    @Test
    fun blankName_isRejected() {
        assertEquals(Problem.BLANK_NAME, PrintStationRules.validate(network(name = "  "), listOf(default)))
    }

    @Test
    fun duplicateName_isRejected_ignoringCaseAndSpaces() {
        val other = network(name = "Bar").copy(id = "st_2")
        assertEquals(Problem.DUPLICATE_NAME, PrintStationRules.validate(network(name = " bar "), listOf(default, other)))
    }

    @Test
    fun paperWidth_onlyAcceptsFiftyEightOrEighty() {
        assertEquals(Problem.BAD_PAPER_WIDTH, PrintStationRules.validate(network(paper = 72), listOf(default)))
        assertNull(PrintStationRules.validate(network(paper = 58), listOf(default)))
    }

    @Test
    fun networkAddress_andPort_areChecked() {
        assertEquals(Problem.BAD_NETWORK_ADDRESS, PrintStationRules.validate(network(ip = ""), listOf(default)))
        assertEquals(Problem.BAD_NETWORK_ADDRESS, PrintStationRules.validate(network(ip = "192.168 .1.5"), listOf(default)))
        assertEquals(Problem.BAD_PORT, PrintStationRules.validate(network(port = 70000), listOf(default)))
        assertEquals(Problem.BAD_PORT, PrintStationRules.validate(network(port = 0), listOf(default)))
    }

    @Test
    fun bluetoothStation_needsMacAddress() {
        val bt = PrintStation("st_2", "BLUETOOTH", "Bar", "", "", 9100, 58, "بار")
        assertEquals(Problem.MISSING_BLUETOOTH_ADDRESS, PrintStationRules.validate(bt, listOf(default)))
        assertNull(PrintStationRules.validate(bt.copy(bluetoothMacAddress = "11:22:33:44:55:66"), listOf(default)))
    }

    @Test
    fun unsupportedConnection_isRejected() {
        val none = network().copy(connectionType = "NONE")
        assertEquals(Problem.BAD_CONNECTION, PrintStationRules.validate(none, listOf(default)))
    }

    @Test
    fun secondUsbStation_isRejected_becauseUsbSendHasNoDeviceId() {
        val usbDefault = default.copy(connectionType = "USB")
        val usb = PrintStation("st_3", "USB", "", "", "", 9100, 80, "مخزن")
        assertEquals(Problem.USB_ALREADY_USED, PrintStationRules.validate(usb, listOf(usbDefault)))
        assertNull(PrintStationRules.validate(usb, listOf(default)))
    }
}
