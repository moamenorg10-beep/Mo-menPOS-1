package com.moamen.pos.ui.viewmodel

import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * إعدادات التطبيق والطابعة المشتركة بين [SettingsPrintingOperations] وبقية [PosViewModel]: كائنات StateFlow قابلة للتعديل.
 *
 * الـViewModel يبقي أسماءه القديمة (_appSettings و_printerSettings) مراجع لهذه الكائنات نفسها، فلا تتغير
 * الواجهة العامة ولا سلوك أي دالة تقرأ هذه الحالة أو تكتبها.
 */
internal class SettingsState(
    initialAppSettings: AppSettings,
    initialPrinterSettings: PrinterSettings,
) {
    val appSettings = MutableStateFlow(initialAppSettings)
    val printerSettings = MutableStateFlow(initialPrinterSettings)
}
