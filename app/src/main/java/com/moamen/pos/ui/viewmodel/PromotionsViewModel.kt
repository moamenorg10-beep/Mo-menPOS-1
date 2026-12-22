package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.PromotionEffectKinds
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.data.repository.PricingRepository
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.domain.pricing.engine.PromotionSchedule
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private const val STOP_MILLIS = 5_000L
private const val MILLI = 1000L
private const val SCALE_HUNDRED = 100L
private const val MAX_PERCENT = 100.0
private const val MINUTES_PER_HOUR = 60

data class PromotionForm(
    val name: String,
    val productId: Long?,
    val categoryId: Long?,
    val isPercent: Boolean,
    val value: String,
    val buyUnits: String,
    val getUnits: String,
    val daysMask: Int = PromotionSchedule.ALL_DAYS,
    /** بصيغة HH:mm، وكلاهما فارغ = طوال اليوم. */
    val fromTime: String = "",
    val toTime: String = "",
    /** آخر يوم للعرض بصيغة yyyy-MM-dd، وفارغ = بلا نهاية. */
    val lastDay: String = "",
    /** أول يوم للعرض بصيغة yyyy-MM-dd، وفارغ = يبدأ فوراً. */
    val firstDay: String = "",
    /** true: يُخفَّض الكل عند بلوغ الكمية [buyUnits]؛ false: «اشترِ وخذ». */
    val allUnits: Boolean = false,
)

class PromotionsViewModel(
    private val pricing: PricingRepository,
    repository: PosRepository,
    private val sessionState: SessionState,
    private val settingsState: SettingsState,
) : ViewModel() {
    private val permissions = PermissionGate { sessionState.currentUser.value }
    private val sharing = SharingStarted.WhileSubscribed(STOP_MILLIS)

    val promotions =
        pricing.rules
            .map { rules -> rules.promotions.filter { it.deletedAt == null } }
            .stateIn(viewModelScope, sharing, emptyList<PromotionEntity>())
    val products = repository.allProducts.stateIn(viewModelScope, sharing, emptyList<Product>())
    val items =
        pricing.rules
            .map { it.promotionItems }
            .stateIn(viewModelScope, sharing, emptyList<PromotionItemEntity>())
    val categories = repository.allCategories.stateIn(viewModelScope, sharing, emptyList<Category>())

    fun allowed(): Boolean =
        settingsState.features.isOn(FeatureId.PRICING_RULES) && permissions.has(Permission.SETTINGS) && permissions.isAdmin()

    /** false إن لم يكن مأذوناً أو كانت البيانات غير صالحة. [editingId] = تعديل عرض قائم. */
    @Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
    fun save(
        form: PromotionForm,
        editingId: Long? = null,
    ): Boolean {
        val item = toItem(form)
        if (!allowed() || item == null || form.name.isBlank()) return false
        val header = toHeader(form) ?: return false
        val existing = editingId?.let { id -> promotions.value.firstOrNull { it.id == id } ?: return false }
        viewModelScope.launch {
            if (existing == null) {
                pricing.createPromotion(header, item)
            } else {
                val updated =
                    header.copy(
                        id = existing.id,
                        uuid = existing.uuid,
                        isActive = existing.isActive,
                        updatedAt = System.currentTimeMillis(),
                    )
                pricing.updatePromotion(updated, item)
            }
        }
        return true
    }

    /** نموذج مملوء من عرض محفوظ، أو null إن لم يوجد. */
    fun formOf(id: Long): PromotionForm? {
        val header = promotions.value.firstOrNull { it.id == id } ?: return null
        val item = items.value.firstOrNull { it.promotionId == id && it.deletedAt == null } ?: return null
        val isPercent = item.effectKind == PromotionEffectKinds.PERCENT
        val allUnits = item.quantityMode == PromotionQuantityModes.ALL_UNITS
        val buy = if (allUnits) item.minQtyMilli else item.buyQtyMilli
        return PromotionForm(
            name = header.name,
            productId = item.productId,
            categoryId = item.categoryId,
            isPercent = isPercent,
            // القرش وأجزاء النسبة كلاهما بمقياس 100
            value = plain(item.effectValue, SCALE_HUNDRED),
            buyUnits = if (buy > 0L) plain(buy, MILLI) else "",
            getUnits = if (item.getQtyMilli > 0L) plain(item.getQtyMilli, MILLI) else "",
            daysMask = header.daysMask,
            fromTime = header.dailyStartMinute?.let(::timeText).orEmpty(),
            toTime = header.dailyEndMinute?.let(::timeText).orEmpty(),
            lastDay = header.endAt?.let { dayText(it - 1L) }.orEmpty(),
            firstDay = header.startAt?.let(::dayText).orEmpty(),
            allUnits = allUnits,
        )
    }

    private fun plain(
        value: Long,
        scale: Long,
    ): String = BigDecimal.valueOf(value).divide(BigDecimal.valueOf(scale)).stripTrailingZeros().toPlainString()

    private fun timeText(minute: Int): String = LocalTime.of(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR).toString()

    private fun dayText(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString()

    fun setActive(
        id: Long,
        active: Boolean,
    ) {
        if (allowed()) viewModelScope.launch { pricing.setPromotionActive(id, active) }
    }

    fun delete(id: Long) {
        if (allowed()) viewModelScope.launch { pricing.deletePromotion(id) }
    }

    private fun toHeader(form: PromotionForm): PromotionEntity? {
        val from = minuteOf(form.fromTime)
        val to = minuteOf(form.toTime)
        val bothBlank = form.fromTime.isBlank() && form.toTime.isBlank()
        val validWindow = bothBlank || (from != null && to != null && from != to)
        val first = form.firstDay.trim().takeIf { it.isNotEmpty() }?.let { parseDay(it) ?: return null }
        val last = form.lastDay.trim().takeIf { it.isNotEmpty() }?.let { parseDay(it) ?: return null }
        if (first != null && last != null && last.isBefore(first)) return null
        val startAt = first?.let(::startOfDay)
        val endAt = last?.plusDays(1)?.let(::startOfDay)
        if (!validWindow || form.daysMask == 0) return null
        return PromotionEntity(
            name = form.name.trim(),
            startAt = startAt,
            endAt = endAt,
            daysMask = form.daysMask,
            dailyStartMinute = from,
            dailyEndMinute = to,
        )
    }

    /** فارغ = صفر، وغير الصالح = null. */
    private fun milliOf(text: String): Long? {
        if (text.isBlank()) return 0L
        return Money.parseDouble(text)?.takeIf { it.isFinite() && it > 0.0 }?.let(Qty::fromDouble)
    }

    private fun parseDay(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

    private fun startOfDay(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun minuteOf(text: String): Int? =
        runCatching { LocalTime.parse(text.trim()) }.getOrNull()?.let { it.hour * MINUTES_PER_HOUR + it.minute }

    private fun toItem(form: PromotionForm): PromotionItemEntity? {
        if ((form.productId == null) == (form.categoryId == null)) return null
        val number = Money.parseDouble(form.value)?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        if (form.isPercent && (number <= 0.0 || number > MAX_PERCENT)) return null
        val buy = milliOf(form.buyUnits) ?: return null
        val get = milliOf(form.getUnits) ?: return null
        val mode =
            when {
                form.allUnits -> if (buy > 0L) PromotionQuantityModes.ALL_UNITS else PromotionQuantityModes.NONE
                buy > 0L && get > 0L -> PromotionQuantityModes.NEXT_UNITS
                buy == 0L && get == 0L -> PromotionQuantityModes.NONE
                else -> return null
            }
        return PromotionItemEntity(
            promotionId = 0L,
            productId = form.productId,
            categoryId = form.categoryId,
            effectKind = if (form.isPercent) PromotionEffectKinds.PERCENT else PromotionEffectKinds.FIXED_PRICE,
            effectValue = if (form.isPercent) TaxRateSpec.percentToBasisPoints(number) else Money.fromPounds(number),
            quantityMode = mode,
            minQtyMilli = if (mode == PromotionQuantityModes.ALL_UNITS) buy else 0L,
            buyQtyMilli = if (mode == PromotionQuantityModes.NEXT_UNITS) buy else 0L,
            getQtyMilli = if (mode == PromotionQuantityModes.NEXT_UNITS) get else 0L,
        )
    }
}
