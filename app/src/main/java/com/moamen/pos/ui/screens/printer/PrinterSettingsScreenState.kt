package com.moamen.pos.ui.screens.printer

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.moamen.pos.util.PrinterSettings

// حالة شاشة إعدادات الطابعة: كل حقل قابل للتعديل مخزّن كـMutableState.
// تُعاد إنشاء الحالة كاملة عند تغيّر الإعدادات المحفوظة، كما كانت مفاتيح remember(currentSavedSettings).
class PrinterSettingsScreenState(
    saved: PrinterSettings,
) {
    val connectionType = mutableStateOf(saved.connectionType)
    val bluetoothDeviceName = mutableStateOf(saved.bluetoothDeviceName)
    val bluetoothMacAddress = mutableStateOf(saved.bluetoothMacAddress)
    val networkIpAddress = mutableStateOf(saved.networkIpAddress)
    val networkPortText = mutableStateOf(saved.networkPort.toString())
    val paperWidth = mutableIntStateOf(saved.paperWidth)
    val showLogo = mutableStateOf(saved.showLogo)
    val logoUri = mutableStateOf(saved.logoUri)
    val logoPreset = mutableStateOf(saved.logoPreset)
    val storeName = mutableStateOf(saved.storeName)
    val storeSubtitle = mutableStateOf(saved.storeSubtitle)
    val branchName = mutableStateOf(saved.branchName)
    val taxNumber = mutableStateOf(saved.taxNumber)
    val phone = mutableStateOf(saved.phone)
    val address = mutableStateOf(saved.address)
    val welcomeMessage = mutableStateOf(saved.welcomeMessage)
    val footerMessage = mutableStateOf(saved.footerMessage)
    val footerNote = mutableStateOf(saved.footerNote)
    val autoPrintOnCheckout = mutableStateOf(saved.autoPrintOnCheckout)
    val openCashDrawer = mutableStateOf(saved.openCashDrawer)
    val autoCutPaper = mutableStateOf(saved.autoCutPaper)
    val copiesCount = mutableIntStateOf(saved.copiesCount)
    val receiptStyle = mutableStateOf(saved.receiptStyle)
    val textEncoding = mutableStateOf(saved.textEncoding)
    val rasterWidthDots = mutableIntStateOf(saved.rasterWidthDots)
    val rasterMode = mutableStateOf(saved.rasterMode)
    val rasterThreshold = mutableIntStateOf(saved.rasterThreshold)
    val receiptShowAddons = mutableStateOf(saved.receiptShowAddons)
    val receiptShowItemNotes = mutableStateOf(saved.receiptShowItemNotes)
    val receiptShowItemDiscount = mutableStateOf(saved.receiptShowItemDiscount)
    val receiptShowCustomerInfo = mutableStateOf(saved.receiptShowCustomerInfo)
    val receiptShowPaymentMethod = mutableStateOf(saved.receiptShowPaymentMethod)
    val receiptShowTax = mutableStateOf(saved.receiptShowTax)
    val receiptShowDiscount = mutableStateOf(saved.receiptShowDiscount)
    val receiptShowBarcode = mutableStateOf(saved.receiptShowBarcode)
    val kitchenAutoPrint = mutableStateOf(saved.kitchenAutoPrint)
    val kitchenShowOrderNumber = mutableStateOf(saved.kitchenShowOrderNumber)
    val kitchenShowDateTime = mutableStateOf(saved.kitchenShowDateTime)
    val kitchenShowOrderType = mutableStateOf(saved.kitchenShowOrderType)
    val kitchenShowCustomerName = mutableStateOf(saved.kitchenShowCustomerName)
    val kitchenShowDeliveryInfo = mutableStateOf(saved.kitchenShowDeliveryInfo)
    val kitchenShowAddons = mutableStateOf(saved.kitchenShowAddons)
    val kitchenShowItemNotes = mutableStateOf(saved.kitchenShowItemNotes)
}

// يبني إعدادات الطابعة الفعّالة من حقول الشاشة الحالية (نفس الحقول والقيم السابقة).
fun PrinterSettingsScreenState.toPrinterSettings(
    saved: PrinterSettings,
    enableVatTax: Boolean,
    enableManualDiscount: Boolean,
): PrinterSettings =
    PrinterSettings(
        connectionType = connectionType.value,
        bluetoothDeviceName = bluetoothDeviceName.value,
        bluetoothMacAddress = bluetoothMacAddress.value,
        networkIpAddress = networkIpAddress.value,
        networkPort = networkPortText.value.toIntOrNull() ?: 9100,
        paperWidth = paperWidth.intValue,
        showLogo = showLogo.value,
        logoUri = logoUri.value,
        logoPreset = logoPreset.value,
        storeName = storeName.value,
        storeSubtitle = storeSubtitle.value,
        branchName = branchName.value,
        taxNumber = taxNumber.value,
        phone = phone.value,
        address = address.value,
        welcomeMessage = welcomeMessage.value,
        footerMessage = footerMessage.value,
        footerNote = footerNote.value,
        autoPrintOnCheckout = autoPrintOnCheckout.value,
        openCashDrawer = openCashDrawer.value,
        autoCutPaper = autoCutPaper.value,
        copiesCount = copiesCount.intValue,
        receiptStyle = receiptStyle.value,
        textEncoding = textEncoding.value,
        rasterWidthDots = rasterWidthDots.intValue,
        rasterMode = rasterMode.value,
        rasterThreshold = rasterThreshold.intValue,
        printFoodCostMerchantCopy = saved.printFoodCostMerchantCopy,
        receiptShowAddons = receiptShowAddons.value,
        receiptShowItemNotes = receiptShowItemNotes.value,
        receiptShowItemDiscount = receiptShowItemDiscount.value,
        receiptShowCustomerInfo = receiptShowCustomerInfo.value,
        receiptShowPaymentMethod = receiptShowPaymentMethod.value,
        receiptShowTax = receiptShowTax.value,
        receiptShowDiscount = receiptShowDiscount.value,
        receiptShowBarcode = receiptShowBarcode.value,
        appTaxEnabled = enableVatTax,
        appDiscountEnabled = enableManualDiscount,
        kitchenAutoPrint = kitchenAutoPrint.value,
        kitchenShowOrderNumber = kitchenShowOrderNumber.value,
        kitchenShowDateTime = kitchenShowDateTime.value,
        kitchenShowOrderType = kitchenShowOrderType.value,
        kitchenShowCustomerName = kitchenShowCustomerName.value,
        kitchenShowDeliveryInfo = kitchenShowDeliveryInfo.value,
        kitchenShowAddons = kitchenShowAddons.value,
        kitchenShowItemNotes = kitchenShowItemNotes.value,
    )
