package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.theme.PosPrimary

/** الفترات السريعة (الفلاتر الزمنية القديمة) بعد أن حلّ شريط «من / إلى» محل شرائح الفلترة. */
@Composable
internal fun ReportQuickPeriodsDialog(
    selected: ReportDateFilterPreset,
    onSelect: (ReportDateFilterPreset) -> Unit,
    onDismiss: () -> Unit,
) {
    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.reports_report_quick_periods_1), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                ReportDateFilterPreset.values().forEach { preset ->
                    TextButton(
                        onClick = { onSelect(preset) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("report_quick_" + preset.name.lowercase()),
                    ) {
                        Text(
                            text = preset.labelAr,
                            fontWeight = if (preset == selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (preset == selected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.common_close)) }
        },
    )
}
