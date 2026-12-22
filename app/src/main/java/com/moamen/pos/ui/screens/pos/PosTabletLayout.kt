package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.moamen.pos.ui.theme.PosPrimary

/** أقل عرض نافذة يظهر عنده تصميم التابلت. */
internal val TABLET_MIN_WIDTH = 840.dp

private val RAIL_WIDTH = 132.dp
private val CART_WIDTH = 360.dp

/** عريض: التصنيفات يميناً ثم المنتجات ثم الفاتورة يساراً. ضيق: المحتوى وحده. */
@Composable
internal fun PosContentLayout(
    wide: Boolean,
    categoryRail: @Composable () -> Unit,
    cartColumn: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(modifier = modifier.fillMaxSize()) {
            if (wide) {
                Box(Modifier.width(RAIL_WIDTH).fillMaxHeight()) { categoryRail() }
                VerticalDivider()
            }
            Column(Modifier.weight(1f).fillMaxHeight()) { content() }
            if (wide) {
                VerticalDivider()
                Box(Modifier.width(CART_WIDTH).fillMaxHeight()) { cartColumn() }
            }
        }
    }
}

@Composable
internal fun PosCategoryRail(
    categories: List<String>,
    selectedCategory: String,
    onSelect: (String) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().testTag("pos_category_rail"),
    ) {
        items(categories) { category ->
            val value = if (category == categories.first()) "All" else category
            FilterChip(
                selected = selectedCategory == value || selectedCategory == category,
                onClick = { onSelect(value) },
                label = { Text(category, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PosPrimary,
                        selectedLabelColor = Color.White,
                    ),
                modifier = Modifier.fillMaxWidth().testTag("filter_chip_$category"),
            )
        }
    }
}
