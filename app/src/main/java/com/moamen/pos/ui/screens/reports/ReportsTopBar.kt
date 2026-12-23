package com.moamen.pos.ui.screens.reports

import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Visibility
import com.moamen.pos.ui.theme.PosPrimary

/** شريط صفحة الاستعلامات: رجوع، عنوان، وأيقونة العرض التي تفتح ملخص الأرباح. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsTopBar(
    onBack: () -> Unit,
    onProfitSummaryClick: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.reports_top_bar_1),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("reports_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
            }
        },
        actions = {
            // افتراض (القسم 5 من الخطة): أيقونة العرض تفتح ملخص الأرباح
            IconButton(onClick = onProfitSummaryClick, modifier = Modifier.testTag("reports_profit_shortcut")) {
                Icon(Icons.Default.Visibility, contentDescription = stringResource(R.string.reports_top_bar_2), tint = Color.White)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
    )
}
