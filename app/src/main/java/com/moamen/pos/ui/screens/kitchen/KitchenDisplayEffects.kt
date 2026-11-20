package com.moamen.pos.ui.screens.kitchen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import com.moamen.pos.domain.kitchen.KitchenQueue
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.util.SoundHelper

/** يخلّي الشاشة منوّرة طول ما شاشة التحضير مفتوحة (المطبخ مش بيلمس الجهاز كتير). */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * ينبّه بنغمة لما يوصل للمطبخ صنف مفتوح جديد بعد أول تحميل. [tickets] = null يعني لسه بيتحمّل،
 * فالأصناف الموجودة قبل فتح الشاشة ما بتنبّهش.
 */
@Composable
fun KitchenNewOrderAlert(
    tickets: List<KitchenTicket>?,
    soundEnabled: () -> Boolean,
) {
    val currentSoundEnabled by rememberUpdatedState(soundEnabled)
    var seen by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(tickets) {
        if (tickets != null) {
            val ids = KitchenQueue.openLineIds(tickets)
            val previous = seen
            if (previous != null && (ids - previous).isNotEmpty() && currentSoundEnabled()) SoundHelper.playKitchenNewOrderBeep()
            seen = ids
        }
    }
}
