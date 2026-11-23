package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryIntegrityDialog(uiState: InventoryScreenState) {
    val violations = uiState.integrityViolations.orEmpty()
    Dialog(
        onDismissRequest = { uiState.showIntegrityAuditDialog = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth(0.95f)
                        .widthIn(max = 540.dp)
                        .heightIn(max = 580.dp)
                        .padding(horizontal = 16.dp, vertical = 24.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (violations.isEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (violations.isEmpty()) PosSuccess else PosDanger,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            stringResource(R.string.inventory_integrity_dialog_3),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = if (violations.isEmpty()) PosSuccess else PosDanger,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (violations.isEmpty()) {
                        Text(
                            stringResource(R.string.inventory_integrity_dialog_2),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    } else {
                        Text(
                            stringResource(R.string.inventory_integrity_dialog_1, violations.size),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = PosDanger,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                            items(violations) { v ->
                                Card(
                                    shape = RoundedCornerShape(8.dp),
                                    colors =
                                        CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        ),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            stringResource(
                                                R.string.inventory_integrity_dialog_4,
                                                v.productId.toString(),
                                                v.rule.toString(),
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            v.messageArabic,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { uiState.showIntegrityAuditDialog = false }) {
                            Text(stringResource(R.string.common_close))
                        }
                    }
                }
            }
        }
    }
}
