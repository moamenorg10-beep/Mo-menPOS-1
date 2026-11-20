package com.moamen.pos.ui.screens.kitchen

import androidx.compose.ui.graphics.Color
import com.moamen.pos.domain.kitchen.KitchenTimerLevel
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Slate500

/** لون العدّاد: رمادي من غير وقت، أخضر في الميعاد، كهرماني قبل التأخير، أحمر بعد التأخير. */
fun kitchenTimerColor(level: KitchenTimerLevel): Color =
    when (level) {
        KitchenTimerLevel.NONE -> Slate500
        KitchenTimerLevel.ON_TIME -> PosSuccess
        KitchenTimerLevel.WARNING -> Amber600
        KitchenTimerLevel.LATE -> PosDanger
    }
