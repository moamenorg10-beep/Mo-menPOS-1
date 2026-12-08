package com.moamen.pos.ui.screens.printer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.PrinterTextEncoding

// مواصفات الورق (58 / 80 مم) والطباعة الحرارية.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterPaperCard(
    uiState: PrinterSettingsScreenState,
) {
    var paperWidth by uiState.paperWidth

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.printer_paper_card_20),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))

            // حجم الورق
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clickable { paperWidth = 80 },
                    shape = RoundedCornerShape(8.dp),
                    color = if (paperWidth == 80) PosPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (paperWidth == 80) PosPrimary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = paperWidth == 80, onClick = { paperWidth = 80 })
                        Column {
                            Text(
                                stringResource(R.string.printer_paper_card_24),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                stringResource(R.string.printer_paper_card_2),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Surface(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clickable { paperWidth = 58 },
                    shape = RoundedCornerShape(8.dp),
                    color = if (paperWidth == 58) PosPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (paperWidth == 58) PosPrimary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = paperWidth == 58, onClick = { paperWidth = 58 })
                        Column {
                            Text(
                                stringResource(R.string.printer_paper_card_23),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                stringResource(R.string.printer_paper_card_1),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            PrinterReceiptStyleOptions(uiState = uiState)

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            PrinterPrintOptions(uiState = uiState)
        }
    }
}

// خيارات شكل فاتورة العميل (تظهر بعد اختيار حجم الورق).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterReceiptStyleOptions(
    uiState: PrinterSettingsScreenState,
) {
    val paperWidth by uiState.paperWidth
    var receiptStyle by uiState.receiptStyle
    var textEncoding by uiState.textEncoding
    var rasterWidthDots by uiState.rasterWidthDots
    var rasterMode by uiState.rasterMode
    var rasterThreshold by uiState.rasterThreshold

    if (paperWidth == 80 || paperWidth == 58) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            stringResource(R.string.printer_paper_card_7, paperWidth.toString()),
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(stringResource(R.string.printer_paper_card_10), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "BOXED" to stringResource(R.string.printer_paper_card_8),
                "TEXT" to stringResource(R.string.printer_paper_card_22),
            ).forEach { (value, label) ->
                FilterChip(
                    selected = receiptStyle == value,
                    onClick = { receiptStyle = value },
                    label = { Text(label, fontSize = 12.sp) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PosPrimary,
                            selectedLabelColor = Color.White,
                        ),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(stringResource(R.string.printer_text_encoding_title), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                PrinterTextEncoding.W1256 to stringResource(R.string.printer_text_encoding_w1256),
                PrinterTextEncoding.UTF8 to stringResource(R.string.printer_text_encoding_utf8),
            ).forEach { (value, label) ->
                FilterChip(
                    selected = textEncoding == value,
                    onClick = { textEncoding = value },
                    label = { Text(label, fontSize = 12.sp) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PosPrimary,
                            selectedLabelColor = Color.White,
                        ),
                )
            }
        }

        if (receiptStyle == "BOXED") {
            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.printer_paper_card_16), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(576, 512).forEach { dots ->
                    FilterChip(
                        selected = rasterWidthDots == dots,
                        onClick = { rasterWidthDots = dots },
                        label = { Text("$dots", fontSize = 12.sp) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosPrimary,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.printer_paper_card_12), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "GSV0" to stringResource(R.string.printer_paper_card_14),
                    "ESC_STAR" to stringResource(R.string.printer_paper_card_19),
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = rasterMode == value,
                        onClick = { rasterMode = value },
                        label = { Text(label, fontSize = 12.sp) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosPrimary,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(stringResource(R.string.printer_paper_card_9), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    130 to stringResource(R.string.dashboard_drawer_header_1),
                    160 to stringResource(R.string.printer_paper_card_13),
                    190 to stringResource(R.string.printer_paper_card_17),
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = rasterThreshold == value,
                        onClick = { rasterThreshold = value },
                        label = { Text(label, fontSize = 12.sp) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosPrimary,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
            }
        }
    }
}

// خيارات الطباعة: الطباعة التلقائية، الدرج، القطع، وعدد النسخ.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterPrintOptions(
    uiState: PrinterSettingsScreenState,
) {
    var autoPrintOnCheckout by uiState.autoPrintOnCheckout
    var openCashDrawer by uiState.openCashDrawer
    var autoCutPaper by uiState.autoCutPaper
    var copiesCount by uiState.copiesCount

    // الخيارات المتقدمة
    SettingSwitchRow(
        title = stringResource(R.string.printer_paper_card_11),
        subtitle = stringResource(R.string.printer_paper_card_3),
        checked = autoPrintOnCheckout,
        onCheckedChange = { autoPrintOnCheckout = it },
    )

    SettingSwitchRow(
        title = stringResource(R.string.printer_paper_card_6),
        subtitle = stringResource(R.string.printer_paper_card_5),
        checked = openCashDrawer,
        onCheckedChange = { openCashDrawer = it },
    )

    SettingSwitchRow(
        title = stringResource(R.string.printer_paper_card_18),
        subtitle = stringResource(R.string.printer_paper_card_4),
        checked = autoCutPaper,
        onCheckedChange = { autoCutPaper = it },
    )

    // عدد النسخ
    Spacer(modifier = Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                stringResource(R.string.printer_paper_card_15),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(stringResource(R.string.printer_paper_card_21), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 3).forEach { count ->
                FilterChip(
                    selected = copiesCount == count,
                    onClick = { copiesCount = count },
                    label = { Text("$count") },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PosPrimary,
                            selectedLabelColor = Color.White,
                        ),
                )
            }
        }
    }
}
