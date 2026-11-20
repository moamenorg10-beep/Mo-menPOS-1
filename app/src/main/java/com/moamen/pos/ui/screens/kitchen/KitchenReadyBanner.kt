package com.moamen.pos.ui.screens.kitchen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.KitchenReadyNotifier
import com.moamen.pos.ui.viewmodel.SettingsState
import com.moamen.pos.util.SoundHelper
import kotlinx.coroutines.delay
import org.koin.core.context.GlobalContext

private const val BANNER_VISIBLE_MILLIS = 6_000L

/**
 * بانر عام بينبّه الكاشير لما طلب يجهز في المطبخ (خطة الطاولات، المرحلة 6)، وبيظهر فوق أي شاشة.
 * طلب جديد بيحل محل اللي قبله. النغمة بتتبع إعداد `enableSoundEffects`.
 */
@Composable
fun KitchenReadyBanner(
    notifier: KitchenReadyNotifier = remember { GlobalContext.get().get() },
    settings: SettingsState = remember { GlobalContext.get().get() },
) {
    val appSettings by settings.appSettings.collectAsStateWithLifecycle()
    val soundEnabled = appSettings.enableSoundEffects
    var ready by remember { mutableStateOf<KitchenTicket?>(null) }
    LaunchedEffect(notifier, soundEnabled) {
        notifier.events.collect { ticket ->
            ready = ticket
            if (soundEnabled) SoundHelper.playKitchenReadyBeep()
        }
    }
    val current = ready
    LaunchedEffect(current) {
        if (current != null) {
            delay(BANNER_VISIBLE_MILLIS)
            ready = null
        }
    }
    if (current != null) KitchenReadyBannerCard(current)
}

@Composable
private fun KitchenReadyBannerCard(ticket: KitchenTicket) {
    Box(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), contentAlignment = Alignment.TopCenter) {
        Card(
            modifier = Modifier.testTag("kitchen_ready_banner"),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = PosSuccess),
        ) {
            Text(
                text = stringResource(R.string.kitchen_display_ready_banner, kitchenTicketTitle(ticket)),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
