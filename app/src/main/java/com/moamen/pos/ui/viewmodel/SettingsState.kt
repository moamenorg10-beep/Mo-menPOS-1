package com.moamen.pos.ui.viewmodel

import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex

/**
 * إعدادات التطبيق والطابعة المشتركة بين [SettingsPrintingOperations] وبقية [PosViewModel]: كائنات StateFlow قابلة للتعديل.
 *
 * الـViewModel يبقي أسماءه القديمة (_appSettings و_printerSettings) مراجع لهذه الكائنات نفسها، فلا تتغير
 * الواجهة العامة ولا سلوك أي دالة تقرأ هذه الحالة أو تكتبها.
 */
class SettingsState(
    initialAppSettings: AppSettings,
    initialPrinterSettings: PrinterSettings,
) {
    val appSettings = MutableStateFlow(initialAppSettings)
    val printerSettings = MutableStateFlow(initialPrinterSettings)

    /** يسلسل كتابة إعدادات التطبيق على القرص بين كل من يحفظها (انظر [AppSettingsStore]). */
    internal val saveMutex = Mutex()
}
