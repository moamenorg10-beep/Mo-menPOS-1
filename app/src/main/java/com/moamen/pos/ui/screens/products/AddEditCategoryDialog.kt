package com.moamen.pos.ui.screens.products

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.Category
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.ProductsViewModel

/**
 * حوار إضافة أو تعديل فئة صنف:
 * يتيح إدخال الاسم وتحديد ما إذا كانت الفئة تدعم البيع بالوزن (كميات عشرية)
 * وما إذا كانت تدعم خيارات الإضافات للمطاعم والمقاهي.
 */
@Composable
fun AddEditCategoryDialog(
    viewModel: ProductsViewModel,
    categoryToEdit: Category? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isEditMode = categoryToEdit != null

    var categoryName by remember(categoryToEdit) {
        mutableStateOf(categoryToEdit?.name.orEmpty())
    }
    var allowDecimals by remember(categoryToEdit) {
        mutableStateOf(categoryToEdit?.allowDecimalQty ?: false)
    }
    var hasAddons by remember(categoryToEdit) {
        mutableStateOf(categoryToEdit?.hasAddons ?: false)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditMode) "تعديل الفئة" else "إضافة فئة جديدة",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = {
                        categoryName = it
                        errorMessage = null
                    },
                    label = { Text("اسم الفئة *") },
                    placeholder = { Text("مثال: مشروبات ساخنة، خضروات...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(8.dp),
                )

                // خيار دعم الوزن / الكميات العشرية
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { allowDecimals = !allowDecimals }
                            .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = allowDecimals,
                        onCheckedChange = { allowDecimals = it },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "تدعم البيع بالوزن (كميات عشرية)",
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = "تسمح ببيع الأصناف بكسور (مثل 0.250 أو 1.500 كجم)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // خيار دعم الإضافات للمطاعم
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { hasAddons = !hasAddons }
                            .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = hasAddons,
                        onCheckedChange = { hasAddons = it },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "تدعم الإضافات ومكونات التحضير",
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = "تسمح بربط إضافات وتخصيصات للأصناف التابعة لها",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = CategoryNames.clean(categoryName)
                    if (!CategoryNames.isValidCategoryName(trimmedName)) {
                        errorMessage = "اسم غير صالح (فارغ أو محجوز مثل «الكل»)"
                        return@Button
                    }

                    if (isEditMode && categoryToEdit != null) {
                        val oldName = categoryToEdit.name
                        if (oldName != trimmedName) {
                            viewModel.renameCategory(oldName, trimmedName) { updatedProducts ->
                                viewModel.addCategoryWithFlags(trimmedName, allowDecimals, hasAddons) {
                                    Toast
                                        .makeText(
                                            context,
                                            "تم تحديث الفئة وتحديث $updatedProducts منتج",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    onDismiss()
                                }
                            }
                        } else {
                            viewModel.addCategoryWithFlags(trimmedName, allowDecimals, hasAddons) {
                                Toast.makeText(context, "تم حفظ تعديلات الفئة", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        }
                    } else {
                        viewModel.addCategoryWithFlags(trimmedName, allowDecimals, hasAddons) { success ->
                            if (success) {
                                Toast.makeText(context, "تمت إضافة الفئة بنجاح", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            } else {
                                errorMessage = "اسم غير مسموح أو مسجل مسبقاً"
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(if (isEditMode) "حفظ التعديلات" else "إضافة الفئة", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

/**
 * حوار تأكيد حذف فئة مع تنبيه واضح للمنتجات المرتبطة بها.
 */
@Composable
fun DeleteCategoryConfirmDialog(
    category: Category,
    productCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = PosDanger,
            )
        },
        title = {
            Text(text = "تأكيد حذف الفئة", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "هل أنت متأكد من رغبتك في حذف الفئة «${category.name}»؟",
                    fontSize = 14.sp,
                )
                if (productCount > 0) {
                    Text(
                        text = "تنبيه: يوجد $productCount صنف مرتبط بهذه الفئة. بحذف الفئة ستصبح هذه الأصناف بلا فئة محددة وستظهر في تبويب «الكل».",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("حذف الفئة", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
