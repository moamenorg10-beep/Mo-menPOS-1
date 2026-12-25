package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.data.model.User
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.AutoBackupManager
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * تحديث إعدادات التطبيق والطابعة وحفظها على القرص (خطة 3.2). كانت هذه الدوال داخل [SettingsPrintingOperations]؛
 * نُقلت حرفياً إلى هنا كي تستعملها أي ViewModel (الكتالوج وتسجيل الدخول والورديات) دون الاعتماد على [PosViewModel].
 *
 * الحالة نفسها في [SettingsState] المشتركة، وكتابة القرص مسلسلة بقفل واحد فيها ([SettingsState.saveMutex])
 * حتى لو أنشأ أكثر من ViewModel نسخة من هذا الكلاس.
 *
 * @param currentUser تُستدعى وقت الحاجة لقراءة المستخدم الحالي (لا تُحفظ نتيجتها).
 */
internal class AppSettingsStore(
    private val scope: CoroutineScope,
    private val context: Context,
    settingsState: SettingsState,
    private val permissions: PermissionGate,
    private val currentUser: () -> User?,
) {
    private val _appSettings = settingsState.appSettings
    private val _printerSettings = settingsState.printerSettings
    private val settingsSaveMutex = settingsState.saveMutex

    /**
     * يحفظ إعدادات التطبيق من شاشة الإعدادات. للمدير فقط.
     * @return true إذا قُبل التعديل وحُفظ، false إذا رُفض لعدم الصلاحية (كي لا تعرض الواجهة نجاحاً كاذباً).
     */
    fun updateAppSettings(settings: AppSettings): Boolean {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            return false
        }
        persistAppSettings(settings)
        return true
    }

    /** تحديث الذاكرة ثم الحفظ على القرص بدون فحص صلاحية: للتغييرات التي يطلقها النظام أو تفضيلات العرض العامة. */
    private fun persistAppSettings(settings: AppSettings) {
        _appSettings.value = settings
        scope.launch(AppDispatchers.io) {
            // كل حفظ كان يعمل في كوروتين مستقل بلا ترتيب، فقد تصل كتابة قديمة بعد أحدث منها (خصوصاً مع الكتابة
            // الحرف بحرف في حقول الضريبة والاسم) فتُفقد آخر قيمة على القرص. نسلسل الكتابة ونحفظ آخر قيمة في الذاكرة.
            settingsSaveMutex.withLock {
                AppSettingsManager.saveSettings(context, _appSettings.value)
                AutoBackupManager.schedule(context)
            }
        }
    }

    /** الوضع الداكن تفضيل عرض: يعمل لأي مستخدم مسجّل (كان يُتجاهل بصمت لغير المدير). */
    fun toggleDarkMode() {
        if (currentUser() == null) return
        val current = _appSettings.value
        persistAppSettings(current.copy(isDarkMode = !current.isDarkMode))
    }

    fun resetAppSettings() {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            return
        }
        val defaults = AppSettingsManager.resetToDefaults(context)
        _appSettings.value = defaults
    }

    fun updatePrinterSettings(settings: PrinterSettings) {
        if (!permissions.has(Permission.SETTINGS)) return
        _printerSettings.value = settings
        scope.launch(AppDispatchers.io) {
            PrinterConfigManager.saveSettings(context, settings)
        }
    }

    /**
     * يضبط اسم الكاشير الحالي عند تسجيل الدخول أو التبديل أو بدء وردية. تغيير يطلقه النظام فلا يخضع لشرط المدير
     * (كان يُرفض بصمت فيبقى اسم المدير السابق ظاهراً للكاشير).
     */
    fun setCurrentCashierName(name: String) {
        if (name.isBlank() || name == _appSettings.value.currentCashierName) return
        persistAppSettings(_appSettings.value.copy(currentCashierName = name))
    }

    fun updateCurrentCashierName(name: String) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) return
        setCurrentCashierName(name)
    }
}
