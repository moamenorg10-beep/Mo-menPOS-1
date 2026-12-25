package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.PromotionEffectKinds
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private const val MAX_PERCENT = 100.0
private const val MINUTES_PER_HOUR = 60

internal fun toHeader(form: PromotionForm): PromotionEntity? {
    val from = minuteOf(form.fromTime)
    val to = minuteOf(form.toTime)
    val bothBlank = form.fromTime.isBlank() && form.toTime.isBlank()
    val validWindow = bothBlank || (from != null && to != null && from != to)
    val first = parseDay(form.firstDay.trim())
    val last = parseDay(form.lastDay.trim())
    val badDays =
        (first == null && form.firstDay.isNotBlank()) ||
            (last == null && form.lastDay.isNotBlank()) ||
            (first != null && last != null && last.isBefore(first))
    if (badDays || !validWindow || form.daysMask == 0) return null
    return PromotionEntity(
        name = form.name.trim(),
        startAt = first?.let(::startOfDay),
        endAt = last?.plusDays(1)?.let(::startOfDay),
        daysMask = form.daysMask,
        dailyStartMinute = from,
        dailyEndMinute = to,
    )
}

/** فارغ = صفر، وغير الصالح = null. */
private fun milliOf(text: String): Long? {
    if (text.isBlank()) return 0L
    return text.toInputDouble()?.takeIf { it.isFinite() && it > 0.0 }?.let(Qty::fromDouble)
}

private fun parseDay(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

private fun startOfDay(day: LocalDate): Long = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun minuteOf(text: String): Int? {
    val time = runCatching { LocalTime.parse(text.trim()) }.getOrNull()
    return time?.let { it.hour * MINUTES_PER_HOUR + it.minute }
}

internal fun toItem(form: PromotionForm): PromotionItemEntity? {
    val number = validNumber(form)
    val quantities = milliOf(form.buyUnits)?.let { buy -> milliOf(form.getUnits)?.let { get -> buy to get } }
    val mode = quantities?.let { quantityMode(form.allUnits, it.first, it.second) }
    if (number == null || quantities == null || mode == null) return null
    val (buy, get) = quantities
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

private fun quantityMode(
    allUnits: Boolean,
    buy: Long,
    get: Long,
) = when {
    allUnits -> if (buy > 0L) PromotionQuantityModes.ALL_UNITS else PromotionQuantityModes.NONE
    buy > 0L && get > 0L -> PromotionQuantityModes.NEXT_UNITS
    buy == 0L && get == 0L -> PromotionQuantityModes.NONE
    else -> null
}

/** null إن لم يُحدَّد هدف واحد (منتج أو تصنيف) أو كانت القيمة غير صالحة. */
private fun validNumber(form: PromotionForm): Double? {
    val oneTarget = (form.productId == null) != (form.categoryId == null)
    val number = form.value.toInputDouble()?.takeIf { it.isFinite() && it >= 0.0 }
    val outOfRange = form.isPercent && number != null && (number <= 0.0 || number > MAX_PERCENT)
    return number.takeIf { oneTarget && !outOfRange }
}
