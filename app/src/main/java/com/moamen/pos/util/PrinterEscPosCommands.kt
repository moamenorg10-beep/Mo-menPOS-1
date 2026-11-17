package com.moamen.pos.util


/** ثوابت أوامر ESC/POS (مقتطعة من PrinterConfigManager دون تغيير سلوك). */
open class PrinterEscPosCommands() {
    // =========================================================================
    // ESC/POS COMMAND GENERATION WITH CUSTOMIZED PREFERENCES
    // =========================================================================

    internal val ESC: Byte = 0x1B

    internal val GS: Byte = 0x1D

    internal val LF: Byte = 0x0A

    internal val SPACE = " "

    internal val CMD_INIT = byteArrayOf(ESC, 0x40)

    internal val CMD_ALIGN_LEFT = byteArrayOf(ESC, 0x61, 0x00)

    internal val CMD_ALIGN_CENTER = byteArrayOf(ESC, 0x61, 0x01)

    internal val CMD_ALIGN_RIGHT = byteArrayOf(ESC, 0x61, 0x02)

    internal val CMD_BOLD_ON = byteArrayOf(ESC, 0x45, 0x01)

    internal val CMD_BOLD_OFF = byteArrayOf(ESC, 0x45, 0x00)

    internal val CMD_DOUBLE_SIZE_ON = byteArrayOf(GS, 0x21, 0x11)

    internal val CMD_DOUBLE_SIZE_OFF = byteArrayOf(GS, 0x21, 0x00)

    internal val CMD_KICK_DRAWER = byteArrayOf(ESC, 0x70, 0x00, 0x19, (0xFA).toByte())

    internal val CMD_CUT_PAPER = byteArrayOf(GS, 0x56, 0x42, 0x00)

    internal val CMD_SELECT_CODEPAGE_W1256 = byteArrayOf(ESC, 0x74, 70) // Windows-1256 (Arabic)

    internal val CMD_SELECT_CODEPAGE_CP864 = byteArrayOf(ESC, 0x74, 22) // CP864 (Arabic)
}
