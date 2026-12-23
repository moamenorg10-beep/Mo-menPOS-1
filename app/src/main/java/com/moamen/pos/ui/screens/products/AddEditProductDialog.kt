package com.moamen.pos.ui.screens.products

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.moamen.pos.R
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.ProductVariantDraft
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.domain.kitchen.PrepTimeInput
import com.moamen.pos.domain.stock.ScaleBarcodeConfig
import com.moamen.pos.domain.stock.ScaleBarcodeParser
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.components.SearchableStringDropdown
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.ShoppingBag
import com.moamen.pos.ui.screens.barcode.BarcodeInputField
import com.moamen.pos.ui.screens.barcode.BarcodeScannerModal
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.ProductTaxChoice
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.ImageStorage
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // حوار نموذج بحقول كثيرة؛ كل حقل جديد يغيّر توقيعه
fun AddEditProductDialog(
    productView: ProductView?,
    existingCategories: List<String>,
    /** اسم فئة المنتج الحالي عند التعديل (المنتج يحمل معرّفها فقط). */
    initialCategoryName: String = "",
    currentSector: String,
    currencySymbol: String,
    /** من الإعدادات: إخفاء نوع «RECIPE» عند تعطيل محرك الوصفات. */
    enableRecipes: Boolean = true,
    /** من الإعدادات: إخفاء نوع «BATCH» عند تعطيل تتبع الصلاحية والتشغيلات. */
    enableBatchTracking: Boolean = true,
    /** من الإعدادات: إظهار حقل «وقت التحضير» لما شاشة التحضير تكون مفعّلة. */
    enableKitchenDisplay: Boolean = false,
    /** من الإعدادات: إظهار حقل «رمز الميزان» لما باركود الميزان يكون مفعّلاً. */
    enableScaleBarcode: Boolean = false,
    scalePluDigits: Int = ScaleBarcodeConfig.DEFAULT_PLU_DIGITS,
    /** قسم الباركودات الإضافية (وحدة MULTI_BARCODES) لمنتج محفوظ؛ null = لا يظهر. */
    extraBarcodesSection: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
    onGenerateBarcode: () -> String,
    onSave: (
        name: String,
        cat: String,
        price: Double,
        cost: Double,
        wholesale: Double,
        stock: Double,
        minStock: Double,
        unit: String,
        barcode: String,
        expiry: String,
        batch: String,
        bType: String,
        desc: String,
        trackingMode: String,
        attributes: List<Pair<String, List<String>>>,
        variants: List<ProductVariantDraft>,
        /** مسار صورة المنتج المحفوظة على الجهاز، أو "" بلا صورة. */
        imageUri: String,
        /** وقت التحضير بالثواني، أو null من غير وقت. */
        prepTimeSeconds: Int?,
        /** نسبة ضريبة المنتج وهل سعره شامل الضريبة. */
        tax: ProductTaxChoice,
        /** رمز المنتج في ملصق الميزان بلا أصفار بادئة، أو null. */
        scalePlu: String?,
    ) -> Unit,
) {
    val product = productView?.product
    var name by rememberSaveable { mutableStateOf(product?.name ?: "") }
    var category by rememberSaveable { mutableStateOf(initialCategoryName) }
    var priceInput by rememberSaveable { mutableStateOf(product?.let { Money.toPounds(it.price).toString() } ?: "") }
    var costInput by rememberSaveable { mutableStateOf(productView?.let { Money.costToPounds(it.costPrice).toString() } ?: "") }
    var wholesaleInput by rememberSaveable { mutableStateOf(product?.let { Money.toPounds(it.wholesalePrice).toString() } ?: "") }
    var stockInput by rememberSaveable { mutableStateOf(productView?.let { Qty.toDouble(it.stockQuantity).toString() } ?: "0") }
    var minStockInput by rememberSaveable { mutableStateOf(productView?.let { Qty.toDouble(it.minStockAlert).toString() } ?: "5") }
    var unit by rememberSaveable { mutableStateOf(product?.unit ?: "قطعة") }
    var barcode by rememberSaveable { mutableStateOf(product?.barcode ?: "") }
    var expiryDate by rememberSaveable { mutableStateOf("") }
    var batchNumber by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf(product?.description ?: "") }
    var prepTimeInput by rememberSaveable { mutableStateOf(PrepTimeInput.toMinutesText(product?.prepTimeSeconds)) }
    val prepTime = PrepTimeInput.parse(prepTimeInput)
    var taxChoice by remember {
        mutableStateOf(
            ProductTaxChoice(product?.taxRateId, product?.priceIncludesTax ?: false, product?.priceChangeAllowed ?: false),
        )
    }
    var scalePlu by rememberSaveable { mutableStateOf(product?.scalePlu.orEmpty()) }
    var trackingMode by rememberSaveable { mutableStateOf(product?.trackingMode ?: "SIMPLE") }
    var variantsEnabled by rememberSaveable { mutableStateOf(false) }
    var variantAttributesInput by rememberSaveable { mutableStateOf("") }
    val variantEditorValues = remember { mutableStateMapOf<String, VariantEditorValues>() }
    val variantAttributes = remember(variantAttributesInput) { parseVariantAttributes(variantAttributesInput) }
    val variantCombinations = remember(variantAttributes) { buildVariantCombinations(variantAttributes) }
    val canSaveVariants =
        !variantsEnabled || (
            variantAttributes.isNotEmpty() && variantCombinations.isNotEmpty() &&
                variantCombinations.all { values ->
                    val key = values.values.joinToString("|")
                    val row = variantEditorValues[key] ?: VariantEditorValues()
                    listOf(row.price, row.cost, row.quantity, row.minStock).all { it.isBlank() || it.toDoubleOrNull() != null }
                }
        )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imagePath by rememberSaveable { mutableStateOf(product?.imageUri ?: "") }
    // ملف أُنشئ في هذه الجلسة ولم يُحفظ المنتج به بعد: يُحذف عند الاستبدال أو الإلغاء فلا يبقى يتيماً
    var newImagePath by remember { mutableStateOf<String?>(null) }
    var imageBusy by rememberSaveable { mutableStateOf(false) }
    val hasImage = remember(imagePath) { ImageStorage.isDisplayable(imagePath) }
    val imagePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
            if (picked != null) {
                imageBusy = true
                scope.launch {
                    val saved =
                        withContext(AppDispatchers.io) {
                            ImageStorage.saveProductImage(context, picked, "product_${System.currentTimeMillis()}")
                        }
                    imageBusy = false
                    if (saved == null) {
                        Toast.makeText(context, context.getString(R.string.products_add_edit_product_16), Toast.LENGTH_LONG).show()
                    } else {
                        newImagePath?.let { ImageStorage.deleteProductImage(context, it) }
                        newImagePath = saved
                        imagePath = saved
                    }
                }
            }
        }
    val dismiss: () -> Unit = {
        newImagePath?.let { ImageStorage.deleteProductImage(context, it) }
        onDismiss()
    }

    var trackingModeExpanded by rememberSaveable { mutableStateOf(false) }
    var showCameraScannerModal by rememberSaveable { mutableStateOf(false) }

    FullScreenAlert(
        onDismissRequest = dismiss,
        title = { Text(if (productView == null) "إضافة صنف" else "تعديل صنف") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(Color.LightGray),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hasImage) {
                                AsyncImage(
                                    model = ImageStorage.imageModel(imagePath),
                                    contentDescription = stringResource(R.string.products_add_edit_product_21),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = Color.Gray)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !imageBusy,
                            ) {
                                Text(
                                    if (imageBusy) {
                                        stringResource(R.string.expenses_screen_1)
                                    } else if (hasImage) {
                                        stringResource(R.string.products_add_edit_product_17)
                                    } else {
                                        stringResource(R.string.appsettings_app_settings_1)
                                    },
                                )
                            }
                            if (hasImage) {
                                TextButton(onClick = { imagePath = "" }, enabled = !imageBusy) { Text("إزالة الصورة") }
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    SearchableStringDropdown(
                        label = stringResource(R.string.products_add_edit_product_11),
                        options = listOf(CategoryNames.NONE_LABEL) + existingCategories.filter { it != CategoryNames.ALL && it != CategoryNames.NONE_LABEL },
                        selectedOption = category.ifBlank { CategoryNames.NONE_LABEL },
                        onOptionSelected = { category = if (it == CategoryNames.NONE_LABEL) "" else it },
                        placeholder = stringResource(R.string.products_add_edit_addon_dialog_2),
                        searchPlaceholder = stringResource(R.string.products_add_edit_addon_dialog_3),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    ExposedDropdownMenuBox(
                        expanded = if (productView == null) trackingModeExpanded else false,
                        onExpandedChange = { if (productView == null) trackingModeExpanded = !trackingModeExpanded },
                    ) {
                        OutlinedTextField(
                            value = trackingMode,
                            onValueChange = {},
                            readOnly = true,
                            enabled = productView == null,
                            label = { Text(stringResource(R.string.products_add_edit_product_22)) },
                            trailingIcon = { if (productView == null) ExposedDropdownMenuDefaults.TrailingIcon(expanded = trackingModeExpanded) },
                            modifier =
                                Modifier
                                    .menuAnchor(
                                        type = MenuAnchorType.PrimaryNotEditable,
                                        enabled = productView == null,
                                    ).fillMaxWidth(),
                        )
                        if (productView == null) {
                            ExposedDropdownMenu(expanded = trackingModeExpanded, onDismissRequest = { trackingModeExpanded = false }) {
                                listOf("SIMPLE", "BATCH", "RECIPE", "SERVICE")
                                    .filter { mode ->
                                        (mode != "BATCH" || enableBatchTracking) && (mode != "RECIPE" || enableRecipes)
                                    }.forEach { mode ->
                                        DropdownMenuItem(text = { Text(mode) }, onClick = {
                                            trackingMode = mode
                                            trackingModeExpanded = false
                                        })
                                    }
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = priceInput, onValueChange = { priceInput = it }, label = { Text("سعر البيع ($currencySymbol)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        OutlinedTextField(value = costInput, onValueChange = { costInput = it }, label = { Text("التكلفة ($currencySymbol)") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                }
                if (trackingMode == "SIMPLE" || trackingMode == "BATCH") {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = stockInput, onValueChange = { stockInput = it }, label = { Text("المخزون") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                            OutlinedTextField(value = minStockInput, onValueChange = { minStockInput = it }, label = { Text("تنبيه النقص") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        }
                    }
                }
                if (productView == null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.products_add_edit_product_23), modifier = Modifier.weight(1f, fill = false))
                            Switch(
                                checked = variantsEnabled,
                                enabled = trackingMode == "SIMPLE" || trackingMode == "BATCH",
                                onCheckedChange = { variantsEnabled = it },
                            )
                        }
                    }
                    if (variantsEnabled) {
                        item {
                            OutlinedTextField(
                                value = variantAttributesInput,
                                onValueChange = { variantAttributesInput = it },
                                label = { Text(stringResource(R.string.products_add_edit_product_8)) },
                                placeholder = { Text(stringResource(R.string.products_add_edit_product_12)) },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                            )
                        }
                        if (variantAttributesInput.isNotBlank() && variantCombinations.isEmpty()) {
                            item { Text(stringResource(R.string.products_add_edit_product_14), color = PosDanger) }
                        }
                        items(variantCombinations, key = { values -> values.values.joinToString("|") }) { values ->
                            val key = values.values.joinToString("|")
                            val row = variantEditorValues[key] ?: VariantEditorValues()
                            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(values.values.joinToString(" / "), fontWeight = FontWeight.Bold)
                                    BarcodeInputField(
                                        value = row.barcode,
                                        onValueChange = { variantEditorValues[key] = row.copy(barcode = it) },
                                        label = stringResource(R.string.products_add_edit_product_13),
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "product_variant_barcode_input",
                                        onGenerate = { variantEditorValues[key] = row.copy(barcode = onGenerateBarcode()) },
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = row.price,
                                            onValueChange = { variantEditorValues[key] = row.copy(price = it) },
                                            label = { Text(stringResource(R.string.products_add_edit_product_10)) },
                                            modifier = Modifier.weight(1f),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                        )
                                        OutlinedTextField(
                                            value = row.cost,
                                            onValueChange = { variantEditorValues[key] = row.copy(cost = it) },
                                            label = { Text(stringResource(R.string.products_add_edit_product_2)) },
                                            modifier = Modifier.weight(1f),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = row.quantity,
                                            onValueChange = { variantEditorValues[key] = row.copy(quantity = it) },
                                            label = { Text(stringResource(R.string.products_add_edit_product_9)) },
                                            modifier = Modifier.weight(1f),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                        )
                                        OutlinedTextField(
                                            value = row.minStock,
                                            onValueChange = { variantEditorValues[key] = row.copy(minStock = it) },
                                            label = { Text(stringResource(R.string.products_add_edit_product_3)) },
                                            modifier = Modifier.weight(1f),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text(stringResource(R.string.products_add_edit_product_6)) },
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = { showCameraScannerModal = true }) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = stringResource(R.string.pos_product_grid_1))
                            }
                        },
                    )
                }
                extraBarcodesSection?.let { section -> item { section() } }
                if (enableKitchenDisplay) {
                    item { ProductPrepTimeField(prepTimeInput) { prepTimeInput = it } }
                }
                item { ProductTaxSection(taxChoice) { taxChoice = it } }
                item { ProductPriceChangeSwitch(taxChoice) { taxChoice = it } }
                if (enableScaleBarcode) item { ProductScaleSection(scalePlu, scalePluDigits) { scalePlu = it } }
            }
        },
        confirmButton = {
            Button(onClick = {
                val drafts =
                    if (variantsEnabled) {
                        variantCombinations.map { values ->
                            val key = values.values.joinToString("|")
                            val row = variantEditorValues[key] ?: VariantEditorValues()
                            ProductVariantDraft(
                                name = values.values.joinToString(" / "),
                                barcode = row.barcode.ifBlank { onGenerateBarcode() },
                                price = row.price.toDoubleOrNull()?.let(Money::fromPounds),
                                wholesalePrice = null,
                                costPerUnitMilli = Money.costFromPounds(row.cost.toDoubleOrNull() ?: (costInput.toDoubleOrNull() ?: 0.0)),
                                openingQty = Qty.fromDouble(row.quantity.toDoubleOrNull() ?: (stockInput.toDoubleOrNull() ?: 0.0)),
                                minStockAlert = Qty.fromDouble(row.minStock.toDoubleOrNull() ?: (minStockInput.toDoubleOrNull() ?: 5.0)),
                                unit = unit,
                                trackingMode = trackingMode,
                                attributeValues = values,
                                batchNumber = batchNumber,
                                expiryDate = expiryDate,
                            )
                        }
                    } else {
                        emptyList()
                    }
                onSave(
                    name,
                    category,
                    priceInput.toDoubleOrNull() ?: 0.0,
                    costInput.toDoubleOrNull() ?: 0.0,
                    wholesaleInput.toDoubleOrNull() ?: 0.0,
                    stockInput.toDoubleOrNull() ?: 0.0,
                    minStockInput.toDoubleOrNull() ?: 5.0,
                    unit,
                    barcode,
                    expiryDate,
                    batchNumber,
                    currentSector,
                    description,
                    trackingMode,
                    if (variantsEnabled) variantAttributes else emptyList(),
                    drafts,
                    imagePath,
                    (prepTime as? PrepTimeInput.Parsed.Value)?.seconds,
                    taxChoice,
                    scalePlu.takeIf { it.isNotBlank() }?.let(ScaleBarcodeParser::normalizePlu),
                )
            }, enabled = canSaveVariants && !imageBusy && prepTime !is PrepTimeInput.Parsed.Invalid) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = dismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )

    if (showCameraScannerModal) {
        BarcodeScannerModal(
            onDismiss = { showCameraScannerModal = false },
            onBarcodeScanned = { scanned, onResult ->
                barcode = scanned
                onResult(true, context.getString(R.string.products_add_edit_product_18))
                showCameraScannerModal = false
            },
        )
    }
}
