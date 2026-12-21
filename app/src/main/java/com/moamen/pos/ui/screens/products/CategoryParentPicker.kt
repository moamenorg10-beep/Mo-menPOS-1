package com.moamen.pos.ui.screens.products

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.catalog.ParentCheck

/** رسالة خطأ لنتيجة فحص الأب غير الناجحة. */
@StringRes
internal fun parentCheckMessage(check: ParentCheck): Int =
    when (check) {
        ParentCheck.SELF -> R.string.category_parent_err_self
        ParentCheck.CYCLE -> R.string.category_parent_err_cycle
        ParentCheck.TOO_DEEP -> R.string.category_parent_err_too_deep
        ParentCheck.MISSING_PARENT, ParentCheck.OK -> R.string.category_parent_err_missing
    }

/**
 * قائمة اختيار التصنيف الأب. [candidates] مرتّبة شجرياً وتستثني ما لا يجوز (النفس وأحفادها وما يتجاوز العمق)،
 * والاختيار الأول «بدون» يجعل التصنيف جذراً.
 */
@Composable
internal fun CategoryParentPicker(
    candidates: List<CategoryDisplay>,
    selectedParentId: Long?,
    onSelect: (Long?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val noneLabel = stringResource(R.string.category_parent_none)
    val currentLabel = candidates.firstOrNull { it.category.id == selectedParentId }?.category?.name ?: noneLabel

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.category_parent_label),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(currentLabel, maxLines = 1)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(noneLabel) },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    },
                )
                candidates.forEach { row ->
                    DropdownMenuItem(
                        text = { Text(row.category.name, modifier = Modifier.padding(start = (row.depth * 14).dp)) },
                        onClick = {
                            onSelect(row.category.id)
                            expanded = false
                        },
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.category_parent_hint),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
