package com.moamen.pos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.ui.theme.PosPrimary

/**
 * حقل تصنيف مادة المخزون (المرحلة 5-أ): اكتب تصنيفاً جديداً أو اختر من التصنيفات القائمة بنقرة.
 * التنظيف النهائي (قصّ الفراغات وتوحيد الحالة) يتم عند الحفظ في طبقة البيانات.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockCategoryField(
    value: String,
    onValueChange: (String) -> Unit,
    existingCategories: List<String>,
    modifier: Modifier = Modifier,
) {
    val options =
        existingCategories
            .filter { it.isNotBlank() }
            .distinctBy { CategoryNames.key(it) }
            .sortedBy { it }
    val selectedKey = CategoryNames.key(value)

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(stringResource(R.string.components_stock_category_1)) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("stock_category_input"),
        )
        if (options.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(options, key = { it }) { cat ->
                    FilterChip(
                        selected = selectedKey == CategoryNames.key(cat),
                        onClick = { onValueChange(cat) },
                        label = { Text(cat, fontSize = 12.sp) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PosPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                labelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    )
                }
            }
        }
    }
}
