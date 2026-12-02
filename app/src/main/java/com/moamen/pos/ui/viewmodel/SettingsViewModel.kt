package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrinterSettings

/** إعدادات التطبيق والطابعة وطباعة الاختبار وملصق الباركود. المنطق في [AppSettingsStore] و[SettingsPrintingOperations]. */
class SettingsViewModel(
    application: Application,
    private val repository: PosRepository,
    private val lookups: LookupRepository,
    private val sessionState: SessionState,
    settingsState: SettingsState,
    checkoutState: CheckoutState,
) : AndroidViewModel(application) {
    /** بوابة الوحدات الاختيارية المشتركة، لشاشة «الوحدات» في الإعدادات. */
    val features: FeatureGate = settingsState.features

    private val permissions = PermissionGate { sessionState.currentUser.value }

    private val settingsStore =
        AppSettingsStore(viewModelScope, application, settingsState, permissions) { sessionState.currentUser.value }

    private val settingsPrinting =
        SettingsPrintingOperations(
            scope = viewModelScope,
            repository = repository,
            lookups = lookups,
            context = application,
            settingsState = settingsState,
            checkoutState = checkoutState,
            currentUser = { sessionState.currentUser.value },
            store = settingsStore,
        )

    fun updateAppSettings(settings: AppSettings) = settingsPrinting.updateAppSettings(settings)

    fun toggleDarkMode() = settingsPrinting.toggleDarkMode()

    fun resetAppSettings() = settingsPrinting.resetAppSettings()

    fun updatePrinterSettings(settings: PrinterSettings) = settingsPrinting.updatePrinterSettings(settings)

    fun testPrint(
        settings: PrinterSettings,
        onResult: (Boolean, String) -> Unit,
    ) = settingsPrinting.testPrint(settings, onResult)

    /** طباعة تجريبية لبون المطبخ بالإعدادات الحالية (قبل الحفظ). */
    fun testKitchenPrint(
        settings: PrinterSettings,
        onResult: (Boolean, String) -> Unit,
    ) = settingsPrinting.testKitchenPrint(settings, onResult)

    fun printProductBarcodeLabel(
        product: Product,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = settingsPrinting.printProductBarcodeLabel(product, onResult)
}
