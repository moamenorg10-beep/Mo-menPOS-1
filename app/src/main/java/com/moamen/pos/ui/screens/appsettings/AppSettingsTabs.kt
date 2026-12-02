package com.moamen.pos.ui.screens.appsettings

import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.theme.PosPrimary

/**
 * تبويبات الإعدادات العامة بالترتيب الذي تظهر به.
 * كل تبويب يجمع أقساماً من موضوع واحد، والبحث يتجاوز التبويبات.
 */
internal enum class AppSettingsTab(
    @StringRes val titleRes: Int,
) {
    INTERFACE(R.string.settings_tab_interface),
    MODULES(R.string.settings_tab_modules),
    SALES(R.string.settings_tab_sales),
    INVENTORY_FINANCE(R.string.settings_tab_inventory_finance),
    STORE(R.string.settings_tab_store),
    DATA(R.string.settings_tab_data),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSettingsTabRow(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    ScrollableTabRow(
        selectedTabIndex = selectedIndex,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = PosPrimary,
    ) {
        AppSettingsTab.entries.forEachIndexed { index, tab ->
            Tab(
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
                text = {
                    Text(
                        text = stringResource(tab.titleRes),
                        fontWeight = if (selectedIndex == index) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                },
            )
        }
    }
}
