package com.moamen.pos.ui.screens.printer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.printing.DiscoveryEntry
import com.moamen.pos.domain.printing.DiscoverySource
import com.moamen.pos.ui.icons.Bluetooth
import com.moamen.pos.ui.icons.Usb
import com.moamen.pos.ui.icons.Wifi
import com.moamen.pos.ui.theme.PosPrimary

private fun DiscoverySource.icon(): ImageVector =
    when (this) {
        DiscoverySource.BLUETOOTH -> Icons.Default.Bluetooth
        DiscoverySource.NETWORK -> Icons.Default.Wifi
        DiscoverySource.USB -> Icons.Default.Usb
    }

/**
 * صف طابعة مكتشفة: الاسم والعنوان والنوع المرجَّح وقوة الترجيح والمصدر. الطابعة المضافة بالفعل ([DiscoveryEntry.matched])
 * بتتعرض بملاحظة من غير ما تتضغط.
 */
@Composable
internal fun DiscoveryRow(
    entry: DiscoveryEntry,
    defaultLabel: String,
    onClick: () -> Unit,
) {
    val candidate = entry.candidate
    val clickable = if (entry.matched == null) Modifier.clickable(onClick = onClick) else Modifier
    val paired = if (candidate.paired) " • " + stringResource(R.string.printer_discovery_paired) else ""
    Surface(
        modifier = Modifier.fillMaxWidth().then(clickable).testTag("discovery_row_" + candidate.key),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(candidate.source.icon(), contentDescription = null, tint = PosPrimary)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.name.ifBlank { stringResource(R.string.printer_discovery_unnamed) },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.printer_discovery_address, candidate.address),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text =
                        stringResource(candidate.guess.kind.labelRes()) + " • " + stringResource(candidate.guess.confidence.labelRes()) +
                            " • " + stringResource(candidate.source.labelRes()) + paired,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                entry.matched?.let { station ->
                    Text(
                        text = stringResource(R.string.printer_discovery_already_added, station.name.ifBlank { defaultLabel }),
                        fontSize = 11.sp,
                        color = PosPrimary,
                    )
                }
            }
        }
    }
}
