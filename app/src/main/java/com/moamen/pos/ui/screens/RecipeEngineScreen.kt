package com.moamen.pos.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.RecipeDetail
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Emerald500
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSecondary
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.Slate200
import com.moamen.pos.ui.theme.Slate50
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.koin.androidx.compose.koinViewModel
import java.util.*

private val CardBorder = Slate100

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeEngineScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val inventoryViewModel: InventoryViewModel = koinViewModel()
    val productsViewModel: ProductsViewModel = koinViewModel()
    val allProductViews by productsViewModel.productViews.collectAsStateWithLifecycle()
    val allIngredients by inventoryViewModel.stockItems.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val selectedAnalysis by productsViewModel.selectedProductCostAnalysis.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPV by remember { mutableStateOf<ProductView?>(null) }
    var showAddIngredientToRecipeDialog by rememberSaveable { mutableStateOf(false) }
    var ingredientToDeleteFromRecipe by remember { mutableStateOf<Triple<Long, Long, String>?>(null) }

    // Auto-select first product if available
    LaunchedEffect(allProductViews) {
        if (selectedPV == null && allProductViews.isNotEmpty()) {
            selectedPV = allProductViews.first()
            productsViewModel.loadProductCostAnalysis(allProductViews.first().product)
        }
    }
    val filteredPVs =
        remember(allProductViews, searchQuery) {
            if (searchQuery.isBlank()) {
                allProductViews
            } else {
                allProductViews.filter { it.product.name.contains(searchQuery.trim(), ignoreCase = true) }
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.recipe_engine_screen_22),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.recipe_engine_screen_18),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("recipe_engine_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                placeholder = { Text(stringResource(R.string.recipe_engine_screen_7)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors =
                    OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = CardBorder,
                        focusedBorderColor = PosPrimary,
                    ),
            )

            // Main Content
            BoxWithConstraints(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
            ) {
                val compactLayout = maxWidth < 700.dp
                val paneWidth = if (compactLayout) 1f else 0.48f
                val paneHeight = if (compactLayout) (maxHeight - 10.dp) / 2 else maxHeight

                FlowRow(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Left Column: Product Selection List
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth(paneWidth)
                                .height(paneHeight),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = stringResource(R.string.recipe_engine_screen_9, filteredPVs.size),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(4.dp),
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                if (filteredPVs.isEmpty()) {
                                    item {
                                        Text("لا توجد منتجات تطابق البحث", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } else {
                                    items(filteredPVs, key = { LazyKeys.product(it.product.id) }) { pv ->
                                        val prod = pv.product
                                        val isSelected = selectedPV?.product?.id == prod.id
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) PosPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                            border = BorderStroke(1.dp, if (isSelected) PosPrimary else Color.Transparent),
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        selectedPV = pv
                                                        productsViewModel.loadProductCostAnalysis(prod)
                                                    },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = prod.name,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        fontSize = 13.sp,
                                                        color = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${Money.format(prod.price)} ${appSettings.currencySymbol}",
                                                        fontSize = 11.sp,
                                                        color = Color.Gray,
                                                    )
                                                }
                                                Icon(
                                                    Icons.Default.Restaurant,
                                                    contentDescription = null,
                                                    tint = if (isSelected) PosPrimary else Color.LightGray,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right Column: Recipe Details
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth(paneWidth)
                                .height(paneHeight),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        val pv = selectedPV
                        if (pv == null) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.recipe_engine_screen_8), color = Color.Gray, fontSize = 12.5.sp)
                            }
                        } else {
                            val prod = pv.product
                            Column(modifier = Modifier.padding(12.dp)) {
                                // Product Title
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = prod.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "السعر: ${Money.format(prod.price)} ${appSettings.currencySymbol}",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    Button(
                                        onClick = { showAddIngredientToRecipeDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.recipe_engine_screen_1), fontSize = 11.5.sp)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Recipe KPI Cards
                                val analysis = selectedAnalysis
                                val calculatedCost = analysis?.foodCost ?: pv.costPrice
                                val profitMargin = prod.price - calculatedCost
                                val profitPercent: Double = if (prod.price > 0L) (profitMargin.toDouble() / prod.price.toDouble()) * 100.0 else 0.0

                                // «إظهار تكلفة المواد وهامش الربح» من الإعدادات
                                if (appSettings.showFoodCostAndMargins) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        KpiMetricCard(
                                            label = stringResource(R.string.recipe_engine_screen_13),
                                            value = Money.format(calculatedCost),
                                            color = PosSecondary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        KpiMetricCard(
                                            label = stringResource(R.string.recipe_engine_screen_19),
                                            value = Money.format(profitMargin),
                                            color = if (profitMargin >= 0L) Emerald500 else PosDanger,
                                            modifier = Modifier.weight(1f),
                                        )
                                        KpiMetricCard(
                                            label = stringResource(R.string.recipe_engine_screen_23),
                                            value = "${String.format(Locale.US, "%.0f", profitPercent)}%",
                                            color = if (profitPercent >= 15.0) Emerald500 else Amber500,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(stringResource(R.string.recipe_engine_screen_15), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 0.5.dp)
                                if (analysis?.ingredients?.isEmpty() == true) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(stringResource(R.string.recipe_engine_screen_20), color = Color.Gray, fontSize = 12.sp)
                                    }
                                } else {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(analysis?.ingredients ?: emptyList()) { item ->
                                            RecipeIngredientRow(
                                                detail = item,
                                                onDelete = {
                                                    selectedPV?.product?.id?.let { productId ->
                                                        ingredientToDeleteFromRecipe = Triple(productId, item.ingredientId, item.itemName)
                                                    }
                                                },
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
    }

    // Dialogs
    val productIdForAddIngredient = selectedPV?.product?.id
    if (showAddIngredientToRecipeDialog && productIdForAddIngredient != null) {
        AddIngredientToRecipeDialog(
            allIngredients = allIngredients,
            onDismiss = { showAddIngredientToRecipeDialog = false },
            onSave = { ingId, qty ->
                productsViewModel.addRecipeIngredient(productIdForAddIngredient, ingId, qty)
                showAddIngredientToRecipeDialog = false
            },
        )
    }

    ingredientToDeleteFromRecipe?.let { (productId, ingredientId, name) ->
        AlertDialog(
            onDismissRequest = { ingredientToDeleteFromRecipe = null },
            title = { Text(stringResource(R.string.recipe_engine_screen_17)) },
            text = { Text(stringResource(R.string.recipe_engine_screen_24, name.toString())) },
            confirmButton = {
                TextButton(
                    onClick = {
                        productsViewModel.removeRecipeIngredient(productId, ingredientId)
                        ingredientToDeleteFromRecipe = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = PosDanger),
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { ingredientToDeleteFromRecipe = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
fun RecipeIngredientRow(
    detail: RecipeDetail,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Slate50,
        border = BorderStroke(1.dp, Slate200),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1.2f)) {
                Text(detail.itemName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("تكلفة الوحدة: ${Money.formatCost(detail.costPerUnitMilli)}", fontSize = 11.sp, color = Color.Gray)
            }
            Column(modifier = Modifier.weight(0.8f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${Qty.format(detail.quantityRequired)} ${detail.unit}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PosPrimary)
                Text(stringResource(R.string.recipe_engine_screen_4), fontSize = 10.sp, color = Color.Gray)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("${Money.format(detail.calculatedCost)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(stringResource(R.string.recipe_engine_screen_10), fontSize = 10.sp, color = Color.Gray)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "حذف مكون الوصفة", tint = PosDanger, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun KpiMetricCard(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f)),
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 10.sp, color = Color.Gray)
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = color)
        }
    }
}

@Composable
fun AddIngredientToRecipeDialog(
    allIngredients: List<StockItem>,
    onDismiss: () -> Unit,
    onSave: (Long, Double) -> Unit,
) {
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var qtyInput by rememberSaveable { mutableStateOf("") }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recipe_engine_screen_6)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                val selectedIng = allIngredients.find { it.id == selectedId }
                SearchableDropdown(
                    label = stringResource(R.string.recipe_engine_screen_12),
                    options = allIngredients,
                    selectedOption = selectedIng,
                    onOptionSelected = { selectedId = it.id },
                    optionToString = { it.name },
                    itemSecondaryText = { "${it.unit} • تكلفة الوحدة: ${Money.formatCost(it.costPerUnitMilli)}" },
                    placeholder = stringResource(R.string.recipe_engine_screen_2),
                    searchPlaceholder = stringResource(R.string.recipe_engine_screen_5),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it },
                    label = { Text(stringResource(R.string.recipe_engine_screen_11)) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val id = selectedId ?: return@Button
                    val q = qtyInput.toInputDouble() ?: return@Button
                    onSave(id, q)
                },
                enabled = selectedId != null && qtyInput.toInputDouble() != null,
            ) {
                Text(stringResource(R.string.common_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
