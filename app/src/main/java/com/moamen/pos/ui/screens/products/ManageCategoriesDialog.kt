package com.moamen.pos.ui.screens.products

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.ProductsViewModel

@Composable
fun ManageCategoriesDialog(
    viewModel: ProductsViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val categoriesList by viewModel.categories.collectAsStateWithLifecycle()

    // State for creating a new category
    var newCategoryName by rememberSaveable { mutableStateOf("") }
    var newAllowDecimals by rememberSaveable { mutableStateOf(false) }
    var newHasAddons by rememberSaveable { mutableStateOf(false) }

    // State for editing an existing category
    var editingCategoryName by remember { mutableStateOf<String?>(null) }
    var editingNewValue by rememberSaveable { mutableStateOf("") }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.products_manage_categories_1),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f, fill = false),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                }
            }
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Section 1: Add New Category
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            stringResource(R.string.products_manage_categories_4),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = PosPrimary,
                        )

                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text(stringResource(R.string.products_manage_categories_5)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = newAllowDecimals, onCheckedChange = { newAllowDecimals = it })
                                Text(stringResource(R.string.products_manage_categories_2), fontSize = 11.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = newHasAddons, onCheckedChange = { newHasAddons = it })
                                Text(stringResource(R.string.products_manage_categories_3), fontSize = 11.sp)
                            }

                            Button(
                                onClick = {
                                    val name = newCategoryName.trim()
                                    if (!CategoryNames.isValidCategoryName(name)) {
                                        Toast.makeText(context, "اسم غير مسموح (فارغ أو محجوز)", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.addCategoryWithFlags(name, newAllowDecimals, newHasAddons) { success ->
                                            if (success) {
                                                newCategoryName = ""
                                                newAllowDecimals = false
                                                newHasAddons = false
                                                Toast.makeText(context, "تمت إضافة الفئة بنجاح", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "اسم غير مسموح (فارغ أو محجوز)", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(36.dp),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.common_add), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Section 2: List of Existing Categories
                Text(
                    stringResource(R.string.products_manage_categories_6),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val displayCategories = categoriesList.filter { it.name != "الكل" }
                    if (displayCategories.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    stringResource(R.string.products_manage_categories_8),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(displayCategories) { cat ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    if (editingCategoryName == cat.name) {
                                        // Edit Mode Field
                                        OutlinedTextField(
                                            value = editingNewValue,
                                            onValueChange = { editingNewValue = it },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            singleLine = true,
                                            shape = RoundedCornerShape(6.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(
                                            onClick = {
                                                val oldVal = cat.name
                                                val newVal = editingNewValue.trim()
                                                if (!CategoryNames.isValidCategoryName(newVal)) {
                                                    Toast.makeText(context, "اسم غير مسموح (فارغ أو محجوز)", Toast.LENGTH_SHORT).show()
                                                } else if (newVal != oldVal) {
                                                    viewModel.renameCategory(oldVal, newVal) { updatedProducts ->
                                                        Toast
                                                            .makeText(
                                                                context,
                                                                "تم تعديل الفئة وتحديث $updatedProducts منتج",
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                        editingCategoryName = null
                                                    }
                                                } else {
                                                    editingCategoryName = null
                                                }
                                            },
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = stringResource(R.string.common_save),
                                                tint = PosSuccess,
                                            )
                                        }
                                        IconButton(onClick = { editingCategoryName = null }) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = stringResource(R.string.common_cancel),
                                                tint = PosDanger,
                                            )
                                        }
                                    } else {
                                        // Display Mode Row
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = cat.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (cat.allowDecimalQty) {
                                                    Surface(shape = RoundedCornerShape(4.dp), color = PosSuccess.copy(alpha = 0.1f)) {
                                                        Text(
                                                            stringResource(R.string.products_manage_categories_2),
                                                            fontSize = 9.sp,
                                                            color = PosSuccess,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                    }
                                                }
                                                if (cat.hasAddons) {
                                                    Surface(shape = RoundedCornerShape(4.dp), color = PosPrimary.copy(alpha = 0.1f)) {
                                                        Text(
                                                            stringResource(R.string.products_manage_categories_7),
                                                            fontSize = 9.sp,
                                                            color = PosPrimary,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                            maxLines = 1,
                                                            softWrap = false,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingCategoryName = cat.name
                                                    editingNewValue = cat.name
                                                },
                                            ) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = stringResource(R.string.common_edit),
                                                    tint = PosPrimary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    viewModel.deleteCategory(cat.name) { updatedProducts ->
                                                        val msg =
                                                            if (updatedProducts ==
                                                                0
                                                            ) {
                                                                "تم حذف الفئة"
                                                            } else {
                                                                "تم حذف الفئة، و$updatedProducts منتج أصبحت بلا فئة (تظهر في «الكل»)"
                                                            }
                                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = stringResource(R.string.common_delete),
                                                    tint = PosDanger,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel), fontWeight = FontWeight.Bold)
            }
        },
    )
}
