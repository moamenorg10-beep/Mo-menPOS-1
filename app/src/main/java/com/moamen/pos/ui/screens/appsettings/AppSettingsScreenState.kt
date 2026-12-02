package com.moamen.pos.ui.screens.appsettings

import androidx.compose.runtime.MutableState
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.util.AppSettings

/**
 * حالة شاشة الإعدادات: كل حقل حالة مُحتفَظ به كما كان (MutableState) مع مفتاح إعادة الضبط الأصلي.
 * تُنشأ في AppSettingsScreen وتُمرَّر إلى الأجزاء، فتبقى القراءة والكتابة على الحقول نفسها.
 */
data class AppSettingsScreenState(
    val settings: MutableState<AppSettings>,
    val searchQuery: MutableState<String>,
    val taxRateInput: MutableState<String>,
    val storeNameInput: MutableState<String>,
    val currencyInput: MutableState<String>,
    /** نافذة تأكيد «استعادة الافتراضي» (يفتحها زر الشريط العلوي وزر البطاقة السريعة). */
    val showResetConfirm: MutableState<Boolean>,
    /** بوابة الوحدات الاختيارية: الأقسام تسأل عنها بدل قراءة مفتاح الوحدة مباشرة. */
    val features: FeatureGate,
)
