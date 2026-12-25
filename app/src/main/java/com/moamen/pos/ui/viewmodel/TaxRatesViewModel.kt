package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.repository.TaxRateOutcome
import com.moamen.pos.data.repository.TaxRepository
import com.moamen.pos.domain.pricing.TaxKinds
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** مدخلات نموذج النسبة: [id] = null لنسبة جديدة، و[valueText] النص كما كتبه المستخدم قبل التحويل. */
data class TaxRateForm(
    val id: Long?,
    val name: String,
    val kind: String,
    val valueText: String,
    val isActive: Boolean,
)

/**
 * إدارة نسب الضريبة: عرض النسب وإضافتها وتعديلها وجعل إحداها افتراضية وحذفها (حذف ناعم يمنعه استعمال منتج لها).
 * المدير فقط (صلاحية الإعدادات). التحققات كلها في [TaxRepository]. تعديل النسبة الافتراضية يحدّث أيضاً حقل
 * «نسبة الضريبة» في الإعدادات كي يبقى مطابقاً لها.
 */
class TaxRatesViewModel(
    application: Application,
    private val taxRepository: TaxRepository,
    private val sessionState: SessionState,
    private val settingsState: SettingsState,
) : AndroidViewModel(application) {
    private val permissions = PermissionGate { sessionState.currentUser.value }
    private val settingsStore =
        AppSettingsStore(viewModelScope, application, settingsState, permissions) { sessionState.currentUser.value }

    /** النسب غير المحذوفة، والافتراضية أولاً. */
    val rates: StateFlow<List<TaxRate>> =
        taxRepository.rates
            .map { all -> all.filter { it.deletedAt == null }.sortedWith(compareByDescending<TaxRate> { it.isDefault }.thenBy { it.name }) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** النسب المتعددة مفعّلة (ومعها الضريبة): يظهر قسم الضريبة في نموذج المنتج فقط عندها. */
    val multiRateEnabled: StateFlow<Boolean> =
        settingsState.appSettings
            .map { it.enableMultiTaxRates && it.enableVatTax }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** القيمة المكتوبة إلى وحدة التخزين: النسبة % ← أجزاء من عشرة آلاف، والمبلغ الثابت ← قرش. null إن لم تكن رقماً صالحاً. */
    fun parseValue(
        kind: String,
        text: String,
    ): Long? {
        val number = text.toInputDouble()?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        return when (kind) {
            TaxKinds.FIXED -> if (number <= MAX_FIXED_POUNDS) Money.fromPounds(number) else null
            else -> if (number <= MAX_PERCENT) TaxRateSpec.percentToBasisPoints(number) else null
        }
    }

    fun save(
        form: TaxRateForm,
        onResult: (TaxRateOutcome) -> Unit,
    ) {
        val value = parseValue(form.kind, form.valueText)
        if (!allowed() || value == null) {
            onResult(if (!allowed()) TaxRateOutcome.NOT_ALLOWED else TaxRateOutcome.INVALID)
            return
        }
        viewModelScope.launch {
            val outcome =
                if (form.id == null) {
                    taxRepository.create(form.name, form.kind, value)
                } else {
                    taxRepository.update(form.id, form.name, form.kind, value, form.isActive).also {
                        if (it == TaxRateOutcome.OK && isCurrentDefault(form.id)) mirrorDefaultPercent(form.kind, value)
                    }
                }
            onResult(outcome)
        }
    }

    fun setDefault(
        id: Long,
        onResult: (TaxRateOutcome) -> Unit,
    ) {
        if (!allowed()) return onResult(TaxRateOutcome.NOT_ALLOWED)
        viewModelScope.launch {
            val outcome = taxRepository.setDefault(id)
            if (outcome == TaxRateOutcome.OK) {
                rates.value.firstOrNull { it.id == id }?.let { mirrorDefaultPercent(it.kind, it.rateValue) }
            }
            onResult(outcome)
        }
    }

    fun delete(
        id: Long,
        onResult: (TaxRateOutcome) -> Unit,
    ) {
        if (!allowed()) return onResult(TaxRateOutcome.NOT_ALLOWED)
        viewModelScope.launch { onResult(taxRepository.delete(id)) }
    }

    private fun allowed(): Boolean = permissions.has(Permission.SETTINGS) && permissions.isAdmin()

    private fun isCurrentDefault(id: Long): Boolean = rates.value.firstOrNull { it.isDefault }?.id == id

    /** النسبة الافتراضية من نوع النسبة تنعكس على حقل الإعدادات القديم (المصدر الفعلي للحساب هو الجدول). */
    private fun mirrorDefaultPercent(
        kind: String,
        basisPoints: Long,
    ) {
        if (kind != TaxKinds.PERCENT) return
        val current = settingsState.appSettings.value
        val percent = TaxRateSpec.basisPointsToPercent(basisPoints)
        if (current.vatRatePercent != percent) settingsStore.updateAppSettings(current.copy(vatRatePercent = percent))
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        private const val MAX_PERCENT = 100.0
        private const val MAX_FIXED_POUNDS = 1_000_000.0
    }
}
