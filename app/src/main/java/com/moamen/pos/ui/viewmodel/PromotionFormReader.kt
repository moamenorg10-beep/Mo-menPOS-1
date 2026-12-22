package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.PromotionEffectKinds
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

private const val MILLI = 1000L
private const val SCALE_HUNDRED = 100L
private const val MINUTES_PER_HOUR = 60

internal fun promotionForm(
    header: PromotionEntity,
    item: PromotionItemEntity,
): PromotionForm {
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
): String =
    BigDecimal
        .valueOf(value)
        .divide(BigDecimal.valueOf(scale))
        .stripTrailingZeros()
        .toPlainString()

private fun timeText(minute: Int): String = LocalTime.of(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR).toString()

private fun dayText(millis: Long): String =
    Instant
        .ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toString()
