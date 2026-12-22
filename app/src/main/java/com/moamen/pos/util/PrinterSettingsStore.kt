package com.moamen.pos.util

import android.content.Context
import androidx.core.content.edit
import com.moamen.pos.R

/**
 * قراءة وحفظ إعدادات الطابعة في SharedPreferences (`momen_pos_printer_prefs`).
 * مفصولة من [PrinterConfigManager] نقلاً حرفياً بلا تغيير سلوك (خطة محطات الطباعة، المرحلة 1: تقسيم الملف).
 * [PrinterConfigManager.getSettings] و[PrinterConfigManager.saveSettings] تفوّضان إليها فلا يتغيّر أي مستدعٍ.
 */
object PrinterSettingsStore {
    internal const val PREFS_NAME = "momen_pos_printer_prefs"
    private const val SAMPLE_TAX_NUMBER = "300987654300003"
    private const val SAMPLE_PHONE = "01000000000"

    fun getSettings(context: Context): PrinterSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultStoreName = context.getString(R.string.printer_default_store_name)
        val defaultStoreSubtitle = context.getString(R.string.printer_default_store_subtitle)
        val defaultBranchName = context.getString(R.string.printer_default_branch_name)
        val defaultWelcomeMessage = context.getString(R.string.printer_default_welcome_message)
        val defaultFooterMessage = context.getString(R.string.printer_default_footer_message)
        val legacySampleAddress = context.getString(R.string.printer_legacy_sample_address)
        val legacySampleFooterNote = context.getString(R.string.printer_legacy_sample_footer_note)
        return PrinterSettings(
            connectionType = prefs.getString("connectionType", "NONE") ?: "NONE",
            bluetoothDeviceName = prefs.getString("bluetoothDeviceName", "XP-58C Bluetooth Thermal") ?: "XP-58C Bluetooth Thermal",
            bluetoothMacAddress = prefs.getString("bluetoothMacAddress", "") ?: "",
            networkIpAddress = prefs.getString("networkIpAddress", "192.168.1.100") ?: "192.168.1.100",
            networkPort = prefs.getInt("networkPort", 9100).takeIf { it in 1..65535 } ?: 9100,
            paperWidth = prefs.getInt("paperWidth", 80).let { if (it == 58) 58 else 80 },
            showLogo = prefs.getBoolean("showLogo", true),
            logoUri =
                run {
                    val raw = prefs.getString("logoUri", "") ?: ""
                    var resolved = ImageStorage.resolveImagePath(context, raw, "invoice_logo")
                    if (resolved.isBlank()) {
                        val appLogo = AppSettingsManager.getSettings(context).storeLogoUri
                        resolved = ImageStorage.resolveImagePath(context, appLogo, "store_logo")
                    }
                    if (resolved != raw && resolved.isNotBlank()) {
                        prefs.edit { putString("logoUri", resolved) }
                    }
                    resolved
                },
            logoPreset = prefs.getString("logoPreset", "RESTAURANT") ?: "RESTAURANT",
            storeName = prefs.getString("storeName", defaultStoreName) ?: defaultStoreName,
            storeSubtitle = prefs.getString("storeSubtitle", defaultStoreSubtitle) ?: defaultStoreSubtitle,
            branchName = prefs.getString("branchName", defaultBranchName) ?: defaultBranchName,
            taxNumber = prefs.getString("taxNumber", "")?.takeUnless { it == SAMPLE_TAX_NUMBER }.orEmpty(),
            phone = prefs.getString("phone", "")?.takeUnless { it == SAMPLE_PHONE }.orEmpty(),
            address = prefs.getString("address", "")?.takeUnless { it == legacySampleAddress }.orEmpty(),
            welcomeMessage =
                prefs.getString("welcomeMessage", defaultWelcomeMessage) ?: defaultWelcomeMessage,
            footerMessage =
                prefs.getString("footerMessage", defaultFooterMessage) ?: defaultFooterMessage,
            footerNote = prefs.getString("footerNote", "")?.takeUnless { it == legacySampleFooterNote }.orEmpty(),
            autoPrintOnCheckout = prefs.getBoolean("autoPrintReceipt", false),
            openCashDrawer = prefs.getBoolean("openCashDrawer", true),
            autoCutPaper = prefs.getBoolean("autoCutPaper", true),
            printFoodCostMerchantCopy = prefs.getBoolean("printFoodCostMerchantCopy", false),
            copiesCount = prefs.getInt("copiesCount", 1).coerceIn(1, 5),
            receiptStyle = if (prefs.getString("receiptStyle", "BOXED") == "TEXT") "TEXT" else "BOXED",
            rasterWidthDots = prefs.getInt("rasterWidthDots", 576).let { if (it == 512) 512 else 576 },
            rasterMode = if (prefs.getString("rasterMode", "GSV0") == "ESC_STAR") "ESC_STAR" else "GSV0",
            rasterThreshold = prefs.getInt("rasterThreshold", 160).coerceIn(100, 220),
            receiptShowAddons = prefs.getBoolean("receiptShowAddons", true),
            receiptShowItemNotes = prefs.getBoolean("receiptShowItemNotes", false),
            receiptShowItemDiscount = prefs.getBoolean("receiptShowItemDiscount", true),
            receiptShowCustomerInfo = prefs.getBoolean("receiptShowCustomerInfo", true),
            receiptShowPaymentMethod = prefs.getBoolean("receiptShowPaymentMethod", true),
            receiptShowTax = prefs.getBoolean("receiptShowTax", true),
            receiptShowDiscount = prefs.getBoolean("receiptShowDiscount", true),
            receiptShowBarcode = prefs.getBoolean("receiptShowBarcode", true),
            kitchenAutoPrint = prefs.getBoolean("kitchenAutoPrint", false),
            kitchenShowOrderNumber = prefs.getBoolean("kitchenShowOrderNumber", true),
            kitchenShowDateTime = prefs.getBoolean("kitchenShowDateTime", true),
            kitchenShowOrderType = prefs.getBoolean("kitchenShowOrderType", true),
            kitchenShowCustomerName = prefs.getBoolean("kitchenShowCustomerName", true),
            kitchenShowDeliveryInfo = prefs.getBoolean("kitchenShowDeliveryInfo", false),
            kitchenShowAddons = prefs.getBoolean("kitchenShowAddons", true),
            kitchenShowItemNotes = prefs.getBoolean("kitchenShowItemNotes", true),
            appTaxEnabled = AppSettingsManager.isTaxEnabled(context),
            appDiscountEnabled = AppSettingsManager.isManualDiscountEnabled(context),
            appTableNumbersEnabled = AppSettingsManager.isTableNumbersEnabled(context),
            tableLabel = context.getString(R.string.receipt_table_label),
            discountLabels =
                ReceiptDiscountLabels(
                    gross = context.getString(R.string.receipt_gross_total),
                    promotion = context.getString(R.string.receipt_promotion_discount),
                    customer = context.getString(R.string.receipt_customer_discount),
                    manual = context.getString(R.string.receipt_item_discounts),
                    rounding = context.getString(R.string.rounding_row),
                ),
            wideReportHint =
                if (AppSettingsManager.isA4PrintingEnabled(context)) context.getString(R.string.report_wide_a4_hint) else "",
        )
    }

    fun saveSettings(
        context: Context,
        settings: PrinterSettings,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("connectionType", settings.connectionType)
            putString("bluetoothDeviceName", settings.bluetoothDeviceName)
            putString("bluetoothMacAddress", settings.bluetoothMacAddress)
            putString("networkIpAddress", settings.networkIpAddress)
            putInt("networkPort", settings.networkPort)
            putInt("paperWidth", settings.paperWidth)
            putBoolean("showLogo", settings.showLogo)
            putString("logoUri", settings.logoUri)
            putString("logoPreset", settings.logoPreset)
            putString("storeName", settings.storeName)
            putString("storeSubtitle", settings.storeSubtitle)
            putString("branchName", settings.branchName)
            putString("taxNumber", settings.taxNumber)
            putString("phone", settings.phone)
            putString("address", settings.address)
            putString("welcomeMessage", settings.welcomeMessage)
            putString("footerMessage", settings.footerMessage)
            putString("footerNote", settings.footerNote)
            putBoolean("autoPrintReceipt", settings.autoPrintOnCheckout)
            putBoolean("openCashDrawer", settings.openCashDrawer)
            putBoolean("autoCutPaper", settings.autoCutPaper)
            putBoolean("printFoodCostMerchantCopy", settings.printFoodCostMerchantCopy)
            putInt("copiesCount", settings.copiesCount)
            putString("receiptStyle", settings.receiptStyle)
            putInt("rasterWidthDots", settings.rasterWidthDots)
            putString("rasterMode", settings.rasterMode)
            putInt("rasterThreshold", settings.rasterThreshold)
            putBoolean("receiptShowAddons", settings.receiptShowAddons)
            putBoolean("receiptShowItemNotes", settings.receiptShowItemNotes)
            putBoolean("receiptShowItemDiscount", settings.receiptShowItemDiscount)
            putBoolean("receiptShowCustomerInfo", settings.receiptShowCustomerInfo)
            putBoolean("receiptShowPaymentMethod", settings.receiptShowPaymentMethod)
            putBoolean("receiptShowTax", settings.receiptShowTax)
            putBoolean("receiptShowDiscount", settings.receiptShowDiscount)
            putBoolean("receiptShowBarcode", settings.receiptShowBarcode)
            putBoolean("kitchenAutoPrint", settings.kitchenAutoPrint)
            putBoolean("kitchenShowOrderNumber", settings.kitchenShowOrderNumber)
            putBoolean("kitchenShowDateTime", settings.kitchenShowDateTime)
            putBoolean("kitchenShowOrderType", settings.kitchenShowOrderType)
            putBoolean("kitchenShowCustomerName", settings.kitchenShowCustomerName)
            putBoolean("kitchenShowDeliveryInfo", settings.kitchenShowDeliveryInfo)
            putBoolean("kitchenShowAddons", settings.kitchenShowAddons)
            putBoolean("kitchenShowItemNotes", settings.kitchenShowItemNotes)
            apply()
        }
    }
}
