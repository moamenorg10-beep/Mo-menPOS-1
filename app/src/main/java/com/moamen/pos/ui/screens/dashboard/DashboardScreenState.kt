package com.moamen.pos.ui.screens.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * حالة شاشة الرئيسية: نوافذ الحوارات الظاهرة.
 * تُنشأ مرة في DashboardScreen وتُمرَّر إلى الأجزاء كما هي، فتبقى القراءة والكتابة على الحقول نفسها.
 */
class DashboardScreenState {
    var showAlertsDialog by mutableStateOf(false)
    var showCancelInvoiceDialog by mutableStateOf(false)
    var showEditInvoiceDialog by mutableStateOf(false)
    var showTaxSettingsDialog by mutableStateOf(false)
    var showPromotionsDialog by mutableStateOf(false)
    var showCustomerPricingDialog by mutableStateOf(false)
    var showLicenseDialog by mutableStateOf(false)
    var showHelpDialog by mutableStateOf(false)
    var showAboutDialog by mutableStateOf(false)
}
