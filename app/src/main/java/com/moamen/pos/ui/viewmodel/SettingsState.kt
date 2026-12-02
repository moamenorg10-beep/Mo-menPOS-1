package com.moamen.pos.ui.viewmodel

import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.LicensePlan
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

    /**
     * خطة الترخيص الحالية. القيمة الابتدائية المتقدمة (تفتح كل الوحدات) لمن يبني الحالة بلا ترخيص كالاختبارات؛
     * في التطبيق يغذّيها `LicenseManager.onStateChecked` (يضبطه `AppModule`) عند كل فحص أو تفعيل.
     */
    val licensePlan = MutableStateFlow(LicensePlan.ADVANCED)

    /** هل المتجر مربوط بالمزامنة. تُغذّيها المزامنة عند ترحيل وحدتها (المرحلة 0، الخطوة 3). */
    val syncLinked = MutableStateFlow(false)

    /** بوابة الوحدات الاختيارية: تقرأ الإعدادات والخطة وحالة المزامنة من هذه الحالة المشتركة. */
    val features = FeatureGate({ appSettings.value }, { licensePlan.value }, { syncLinked.value })

    /** يسلسل كتابة إعدادات التطبيق على القرص بين كل من يحفظها (انظر [AppSettingsStore]). */
    internal val saveMutex = Mutex()
}
