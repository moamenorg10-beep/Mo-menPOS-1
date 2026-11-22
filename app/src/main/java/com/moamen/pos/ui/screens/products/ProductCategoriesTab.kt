package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Category
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.Category
import com.moamen.pos.ui.icons.Clear
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Extension
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.icons.Inventory2
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSecondary
import com.moamen.pos.ui.theme.PosSuccess

/**
 * تبويب فئات المنتجات: عرض الفئات بتنسيق منظم واحترافي، مع إحصائيات سريعة،
 * وبحث مباشر، وفلاتر حسب الخصائص (وزن/عشري أو دعم إضافات)، وإمكانية الإضافة والتعديل والحذف.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductCategoriesTab(
    uiState: ProductsScreenState,
    categoriesList: List<Category>,
    productCountByCategoryId: Map<Long, Int>,
    onAddCategory: () -> Unit,
    onEditCategory: (Category) -> Unit,
    onDeleteCategory: (Category) -> Unit,
) {
    // استبعاد الفئة الافتراضية "الكل" من قائمة الإدارة
    val actualCategories =
        remember(categoriesList) {
            categoriesList.filter { it.name.trim() != "الكل" }
        }

    val totalCategories = actualCategories.size
    val weightCategoriesCount = remember(actualCategories) { actualCategories.count { it.allowDecimalQty } }
    val addonsCategoriesCount = remember(actualCategories) { actualCategories.count { it.hasAddons } }

    val filteredCategories =
        remember(actualCategories, uiState.categorySearchQuery, uiState.selectedCategoryTypeFilter) {
            actualCategories.filter { cat ->
                val matchesQuery =
                    uiState.categorySearchQuery.isBlank() ||
                        cat.name.contains(uiState.categorySearchQuery, ignoreCase = true)

                val matchesFilter =
                    when (uiState.selectedCategoryTypeFilter) {
                        "تدعم الوزن" -> cat.allowDecimalQty
                        "تدعم الإضافات" -> cat.hasAddons
                        else -> true
                    }

                matchesQuery && matchesFilter
            }
        }

    Column(modifier = Modifier.fillMaxSize()) {
        // بطاقة المعلومات والإحصائيات العلوية
        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = PosPrimary.copy(alpha = 0.08f)),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, PosPrimary.copy(alpha = 0.2f)),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier =
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(PosPrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Category,
                            contentDescription = null,
                            tint = PosPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.products_manage_categories_1),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = PosPrimary,
                        )
                        Text(
                            text = stringResource(R.string.products_product_categories_11),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // شريط العدادات السريعة
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryStatPill(
                        label = stringResource(R.string.products_product_categories_3),
                        count = totalCategories,
                        color = PosPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    CategoryStatPill(
                        label = stringResource(R.string.products_product_categories_9),
                        count = weightCategoriesCount,
                        color = PosSuccess,
                        modifier = Modifier.weight(1f),
                    )
                    CategoryStatPill(
                        label = stringResource(R.string.products_product_categories_7),
                        count = addonsCategoriesCount,
                        color = PosSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // حقل البحث في الفئات
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = uiState.categorySearchQuery,
                onValueChange = { uiState.categorySearchQuery = it },
                placeholder = { Text(stringResource(R.string.products_product_categories_4)) },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.products_product_categories_6))
                },
                trailingIcon = {
                    if (uiState.categorySearchQuery.isNotBlank()) {
                        IconButton(onClick = { uiState.categorySearchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.products_product_categories_13))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
            )
        }

        // فلاتر نوع الفئة
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            item {
                FilterChip(
                    selected = uiState.selectedCategoryTypeFilter == "الكل",
                    onClick = { uiState.selectedCategoryTypeFilter = "الكل" },
                    label = { Text(stringResource(R.string.products_product_categories_5, totalCategories.toString())) },
                )
            }
            item {
                FilterChip(
                    selected = uiState.selectedCategoryTypeFilter == "تدعم الوزن",
                    onClick = { uiState.selectedCategoryTypeFilter = "تدعم الوزن" },
                    label = { Text(stringResource(R.string.products_product_categories_10, weightCategoriesCount.toString())) },
                )
            }
            item {
                FilterChip(
                    selected = uiState.selectedCategoryTypeFilter == "تدعم الإضافات",
                    onClick = { uiState.selectedCategoryTypeFilter = "تدعم الإضافات" },
                    label = { Text(stringResource(R.string.products_product_categories_8, addonsCategoriesCount.toString())) },
                )
            }
        }

        // قائمة الفئات أو الحالة الفارغة
        if (filteredCategories.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Category,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Text(
                        text =
                            if (uiState.categorySearchQuery.isNotBlank()) {
                                stringResource(
                                    R.string.products_product_addons_tab_1,
                                )
                            } else {
                                stringResource(R.string.products_product_categories_12)
                            },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.products_product_categories_2),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onAddCategory,
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.products_add_edit_category_1))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filteredCategories, key = { it.id }) { cat ->
                    val productCount = productCountByCategoryId[cat.id] ?: 0
                    CategoryItemCard(
                        category = cat,
                        productCount = productCount,
                        onEdit = { onEditCategory(cat) },
                        onDelete = { onDeleteCategory(cat) },
                    )
                }
            }
        }
    }
}

/** بطاقة عرض إحصائية سريعة داخل الرأس. */
@Composable
private fun CategoryStatPill(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count.toString(),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = color,
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** بطاقة الفئة المنظمة. */
@Composable
private fun CategoryItemCard(
    category: Category,
    productCount: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onEdit() },
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier =
                Modifier
                    .padding(14.dp)
                    .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // أيقونة الفئة وبياناتها
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PosPrimary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Category,
                        contentDescription = null,
                        tint = PosPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = category.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    // البادجات والخصائص
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // عدد الأصناف التابعة للفئة
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    Icons.Default.Inventory2,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(R.string.products_product_categories_1, productCount.toString()),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // شارة البيع بالوزن
                        if (category.allowDecimalQty) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = PosSuccess.copy(alpha = 0.12f),
                            ) {
                                Text(
                                    text = stringResource(R.string.products_manage_categories_2),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PosSuccess,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }

                        // شارة دعم الإضافات
                        if (category.hasAddons) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = PosPrimary.copy(alpha = 0.12f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Extension,
                                        contentDescription = null,
                                        modifier = Modifier.size(10.dp),
                                        tint = PosPrimary,
                                    )
                                    Text(
                                        text = stringResource(R.string.pos_cart_item_row_2),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PosPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // أزرار العمليات (تعديل وحذف)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(R.string.products_add_edit_category_2),
                        tint = PosPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.products_add_edit_category_3),
                        tint = PosDanger,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
