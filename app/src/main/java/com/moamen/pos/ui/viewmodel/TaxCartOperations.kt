package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.repository.TaxRepository
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.pricing.TaxCatalog
import com.moamen.pos.domain.pricing.TaxContext
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.domain.pricing.engine.RoundingDirection
import com.moamen.pos.util.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** نتيجة طلب إعفاء الفاتورة من الضريبة. */
enum class TaxExemptOutcome { OK, DISABLED, NOT_ALLOWED, REASON_REQUIRED, EMPTY_CART }

/**
 * سياق الضريبة الفعلي للسلة من النسب المخزّنة والإعدادات وحالة الإعفاء. مصدر النسب جدول `tax_rates` فقط؛
 * وبلا صف افتراضي بعد (قبل أول تشغيل للمزامنة) تُستعمل نسبة الإعداد العامة كنسبة وحيدة.
 */
internal fun buildTaxContext(
    rates: List<TaxRate>,
    settings: AppSettings,
    exempt: Boolean,
): TaxContext {
    // الموقوفة (isActive = false) تبقى مطبّقة على منتجاتها الحالية؛ الوقف يخص عرضها عند اختيار نسبة منتج جديد فقط
    val live = rates.filter { it.deletedAt == null }
    val default = TaxRate.pickDefault(rates)
    val catalog =
        if (default != null) {
            TaxCatalog(live.map { it.toSpec() }, default.toSpec())
        } else {
            TaxCatalog.singleRate(settings.vatRatePercent)
        }
    return TaxContext(
        catalog = catalog,
        enabled = settings.enableVatTax,
        multiRate = settings.enableMultiTaxRates,
        roundingMode = settings.taxRoundingMode,
        exempt = exempt && settings.enableTaxExemption,
        roundingStep = settings.cashRoundingStep,
        roundingDirection =
            RoundingDirection.entries.firstOrNull { it.name == settings.cashRoundingDirection } ?: RoundingDirection.NEAREST,
    )
}

/**
 * ضريبة السلة: تغذّي حالة النسب من القاعدة، وتزامن النسبة الافتراضية مع حقل «نسبة الضريبة» القديم في الإعدادات،
 * وتتحكم في إعفاء الفاتورة (مفتاح الإعداد + صلاحية المدير + سبب إجباري).
 */
internal class TaxCartOperations(
    private val scope: CoroutineScope,
    private val taxRepository: TaxRepository,
    private val state: CartState,
    private val permissions: PermissionGate,
    private val settings: StateFlow<AppSettings>,
    private val defaultRateName: String,
) {
    val context: StateFlow<TaxContext> =
        combine(state.taxRates, settings, state.taxExempt) { rates, s, exempt -> buildTaxContext(rates, s, exempt) }
            .stateIn(scope, SharingStarted.Eagerly, buildTaxContext(state.taxRates.value, settings.value, state.taxExempt.value))

    /** يُنشئ الصف الافتراضي أول مرة ويتابع النسب. تغيير حقل النسبة في الإعدادات (لا القيمة الأولى) يكتب الصف الافتراضي. */
    fun start() {
        scope.launch {
            taxRepository.ensureDefault(defaultRateName, basisPoints(settings.value.vatRatePercent))
            taxRepository.rates.collect { state.taxRates.value = it }
        }
        scope.launch {
            settings
                .map { it.vatRatePercent }
                .distinctUntilChanged()
                .drop(1)
                .collect { taxRepository.setDefaultPercent(defaultRateName, basisPoints(it)) }
        }
        // الإعفاء خاص بفاتورة واحدة: يسقط بمجرد أن تفرغ السلة
        scope.launch {
            state.cart
                .map { it.isEmpty() }
                .distinctUntilChanged()
                .collect { empty -> if (empty) state.clearTaxExempt() }
        }
    }

    fun setExempt(reason: String): TaxExemptOutcome =
        when {
            !settings.value.enableTaxExemption -> {
                TaxExemptOutcome.DISABLED
            }

            reason.isBlank() -> {
                TaxExemptOutcome.REASON_REQUIRED
            }

            state.cart.value.isEmpty() -> {
                TaxExemptOutcome.EMPTY_CART
            }

            // الصلاحية تُفحص آخراً كي لا يُستهلك إذن تجاوز المدير على محاولة سترفضها فحوص أخرى
            !permissions.authorize(ActionPermission.TAX_EXEMPT) -> {
                TaxExemptOutcome.NOT_ALLOWED
            }

            else -> {
                state.taxExemptApproved.value = true
                state.taxExemptReason.value = reason.trim()
                state.taxExempt.value = true
                TaxExemptOutcome.OK
            }
        }

    fun clearExempt() = state.clearTaxExempt()

    private fun basisPoints(percent: Double): Long = TaxRateSpec.percentToBasisPoints(percent)

    companion object {
        @Suppress("LongParameterList") // وصلة حقن تبعيات واحدة تُستدعى من PosViewModel فقط
        fun create(
            scope: CoroutineScope,
            taxRepository: TaxRepository,
            state: CartState,
            permissions: PermissionGate,
            settings: StateFlow<AppSettings>,
            context: Context,
        ) = TaxCartOperations(scope, taxRepository, state, permissions, settings, context.getString(R.string.tax_default_rate_name))
            .also { it.start() }
    }
}
