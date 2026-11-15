package com.moamen.pos.ui.screens.appsettings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.moamen.pos.ui.theme.PosPrimary

/**
 * تبويبات الإعدادات العامة بالترتيب الذي تظهر به.
 * كل تبويب يجمع أقساماً من موضوع واحد، والبحث يتجاوز التبويبات.
 */
internal enum class AppSettingsTab(
    val title: String,
) {
    INTERFACE("الواجهة"),
    SALES("البيع والفواتير"),
    INVENTORY_FINANCE("المخزون والمالية"),
    STORE("المتجر"),
    DATA("البيانات"),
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
                        text = tab.title,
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
