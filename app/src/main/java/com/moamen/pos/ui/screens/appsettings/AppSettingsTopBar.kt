package com.moamen.pos.ui.screens.appsettings

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.RestartAlt
import com.moamen.pos.ui.theme.CarbonGray90
import com.moamen.pos.ui.theme.PosPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsTopBar(
    uiState: AppSettingsScreenState,
    onBack: () -> Unit,
) {
    val settings by uiState.settings
    TopAppBar(
        title = {
            Column {
                Text(
                    text = stringResource(R.string.appsettings_app_settings_top_1),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.appsettings_app_settings_top_3),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = Color.White,
                )
            }
        },
        actions = {
            IconButton(
                onClick = { uiState.showResetConfirm.value = true },
                modifier = Modifier.testTag("reset_defaults_button"),
            ) {
                Icon(
                    Icons.Default.RestartAlt,
                    contentDescription = stringResource(R.string.appsettings_app_settings_top_2),
                    tint = Color.White,
                )
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = if (settings.isDarkMode) CarbonGray90 else PosPrimary,
                titleContentColor = Color.White,
            ),
    )
}
