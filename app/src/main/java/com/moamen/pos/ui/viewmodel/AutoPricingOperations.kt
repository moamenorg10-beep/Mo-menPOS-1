package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.pricing.CartRepricer
import com.moamen.pos.data.pricing.PricingRules
import com.moamen.pos.data.pricing.RepriceContext
import com.moamen.pos.data.repository.PricingRepository
import com.moamen.pos.domain.feature.FeatureId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

/** العروض المجدولة تبدأ وتنتهي بالوقت، فتُعاد مراجعة السلة بهذه الفترة. */
private const val SCHEDULE_CHECK_MILLIS = 30_000L

/** يعيد تسعير السلة عند تغيّرها أو تغيّر العميل أو القواعد. */
internal class AutoPricingOperations(
    private val scope: CoroutineScope,
    private val repository: PricingRepository,
    private val state: CartState,
    private val settings: SettingsState,
) {
    private val tick = MutableStateFlow(0L)

    private var latest: PricingRules? = null

    /** يعيد تسعير السلة بوقت اللحظة. true إن تغيّرت (عرض بدأ أو انتهى منذ آخر مراجعة). */
    fun repriceNow(): Boolean {
        val current = latest ?: return false
        val before = state.cart.value
        // الوحدة المعطّلة أو خارج الخطة: قواعد فارغة فيُزال أي تسعير آلي سابق
        val active = if (settings.features.isOn(FeatureId.PRICING_RULES)) current else PricingRules()
        val wholesale = state.wholesale.value && settings.appSettings.value.enableWholesale
        val customer = state.selectedCustomer.value
        state.cart.update {
            CartRepricer.reprice(it, active, RepriceContext(customer, System.currentTimeMillis(), ZoneId.systemDefault(), wholesale))
        }
        return state.cart.value != before
    }

    fun start() {
        val rules = repository.rules.stateIn(scope, SharingStarted.Eagerly, null)
        scope.launch {
            // أي تغيّر في السلة أو العميل أو المؤقت أو الإعدادات أو زر الجملة يعيد التسعير
            val triggers = combine(state.cart, tick, settings.appSettings, state.wholesale) { _, _, _, _ -> }
            combine(state.selectedCustomer, rules, triggers) { _, current, _ -> current }
                .collect { current ->
                    latest = current
                    repriceNow()
                }
        }
        // المؤقت يعمل فقط عند وجود عروض
        scope.launch {
            rules.collectLatest { current ->
                while (!current?.promotions.isNullOrEmpty()) {
                    delay(SCHEDULE_CHECK_MILLIS)
                    tick.update { it + 1 }
                }
            }
        }
    }
}
