package com.moamen.pos.ui.screens

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.LocationOn
import com.moamen.pos.ui.icons.PersonAdd
import com.moamen.pos.ui.icons.PhoneInTalk
import com.moamen.pos.ui.icons.Star
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.IncomingCallData
import com.moamen.pos.util.Money

private const val PULSE_DURATION_MILLIS = 1400
private const val PULSE_MAX_SCALE = 1.45f
private const val PULSE_START_ALPHA = 0.35f
private const val PRIMARY_ACTION_WEIGHT = 1.25f

/**
 * بانر المكالمة الواردة: رأس ملوّن بحالة الرقم (مسجل/جديد) مع صورة رمزية نابضة، ثم تفاصيل العميل وأرقامه،
 * ثم زرّا الإجراء. موضعه وحركة ظهوره يحددهما [CallerIdOverlay]، والمنطق كله يصله عبر الـ callbacks.
 */
@Composable
internal fun CallerIdBanner(
    state: IncomingCallData,
    currencySymbol: String,
    onClose: () -> Unit,
    onOpenDelivery: () -> Unit,
    onSecondaryAction: () -> Unit,
) {
    val isRegistered = state.customer != null
    val accent = if (isRegistered) PosSuccess else Amber500

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        border = BorderStroke(width = 1.dp, color = accent.copy(alpha = 0.6f)),
    ) {
        Column {
            BannerHeader(state = state, accent = accent, onClose = onClose)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            BannerDetails(state = state, currencySymbol = currencySymbol)
            BannerActions(isRegistered = isRegistered, onOpenDelivery = onOpenDelivery, onSecondaryAction = onSecondaryAction)
        }
    }
}

@Composable
private fun BannerHeader(
    state: IncomingCallData,
    accent: Color,
    onClose: () -> Unit,
) {
    val customer = state.customer
    val title = customer?.name?.takeIf { it.isNotBlank() } ?: state.phoneNumber
    val subtitle = if (customer != null) state.phoneNumber else stringResource(R.string.caller_id_components_6)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent)))
                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CallAvatar(name = customer?.name, accent = accent)

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(isRegistered = customer != null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.caller_id_components_20),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        CloseButton(onClose = onClose)
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier =
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .testTag("close_caller_id_top_button"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.caller_id_components_5),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** دائرة اللون: الحرف الأول من اسم العميل المسجل أو سماعة الهاتف للرقم الجديد، وحولها حلقة تنبض كالرنين. */
@Composable
private fun CallAvatar(
    name: String?,
    accent: Color,
) {
    val initial = name?.firstOrNull { !it.isWhitespace() }?.uppercase()
    val transition = rememberInfiniteTransition(label = "caller_pulse")
    val pulseSpec =
        infiniteRepeatable<Float>(
            animation = tween(durationMillis = PULSE_DURATION_MILLIS, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        )
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = PULSE_MAX_SCALE,
        animationSpec = pulseSpec,
        label = "caller_pulse_scale",
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = PULSE_START_ALPHA,
        targetValue = 0f,
        animationSpec = pulseSpec,
        label = "caller_pulse_alpha",
    )

    Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier =
                Modifier
                    .size(46.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseAlpha
                    }.background(color = accent, shape = CircleShape),
        )
        Surface(shape = CircleShape, color = accent, modifier = Modifier.size(46.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (initial != null) {
                    Text(text = initial, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                } else {
                    Icon(
                        imageVector = Icons.Default.PhoneInTalk,
                        contentDescription = stringResource(R.string.caller_id_components_20),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(isRegistered: Boolean) {
    val color = if (isRegistered) PosSuccess else Amber600
    val labelRes = if (isRegistered) R.string.caller_id_banner_registered else R.string.caller_id_banner_new_number
    Surface(shape = CircleShape, color = color.copy(alpha = 0.14f)) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isRegistered) Icons.Default.CheckCircle else Icons.Default.PersonAdd,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(labelRes),
                color = color,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun BannerDetails(
    state: IncomingCallData,
    currencySymbol: String,
) {
    val customer = state.customer
    val address = customer?.address?.takeIf { it.isNotBlank() }
    val notes = customer?.notes?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InfoRow(
            icon = Icons.Default.LocationOn,
            text = address ?: stringResource(R.string.caller_id_banner_address_missing),
            tint = PosPrimary,
        )
        if (notes != null) {
            InfoRow(icon = Icons.Default.Star, text = stringResource(R.string.common_16, notes), tint = Amber600)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = stringResource(R.string.caller_id_banner_orders_label),
                value = state.pastOrdersCount.toString(),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.caller_id_banner_spent_label),
                value = stringResource(R.string.caller_id_banner_spent_value, Money.format(state.totalSpent), currencySymbol),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    text: String,
    tint: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(8.dp), color = tint.copy(alpha = 0.12f), modifier = Modifier.size(28.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = PosPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BannerActions(
    isRegistered: Boolean,
    onOpenDelivery: () -> Unit,
    onSecondaryAction: () -> Unit,
) {
    val secondaryColor = if (isRegistered) PosPrimary else Amber600

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onOpenDelivery,
            colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier =
                Modifier
                    .weight(PRIMARY_ACTION_WEIGHT)
                    .height(48.dp)
                    .testTag("caller_id_open_delivery_btn"),
        ) {
            ButtonLabel(icon = Icons.Default.LocalShipping, label = stringResource(R.string.caller_id_banner_open_delivery))
        }

        OutlinedButton(
            onClick = onSecondaryAction,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryColor),
            border = BorderStroke(width = 1.5.dp, color = secondaryColor),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier =
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag(if (isRegistered) "caller_id_edit_customer_btn" else "caller_id_register_customer_btn"),
        ) {
            ButtonLabel(
                icon = if (isRegistered) Icons.Default.Edit else Icons.Default.PersonAdd,
                label = stringResource(if (isRegistered) R.string.caller_id_banner_edit else R.string.caller_id_banner_register),
            )
        }
    }
}

@Composable
private fun ButtonLabel(
    icon: ImageVector,
    label: String,
) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(modifier = Modifier.width(6.dp))
    Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
