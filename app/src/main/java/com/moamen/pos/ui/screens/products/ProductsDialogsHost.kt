package com.moamen.pos.ui.screens.products

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.stock.scaleBarcodeConfig
import com.moamen.pos.ui.screens.ProductVariantsDialog
import com.moamen.pos.ui.screens.barcode.BarcodeScannerModal
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.SCALE_PLU_TAKEN_ERROR
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/** مضيف حوارات شاشة المنتجات بالترتيب الأصلي نفسه. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsDialogsHost(
    viewModel: ProductsViewModel,
    uiState: ProductsScreenState,
    allCategories: List<String>,
    allCategoriesList: List<Category>,
    allStockItems: List<StockItem>,
    appSettings: AppSettings,
) {
    ProductCrudDialogs(
        viewModel = viewModel,
        uiState = uiState,
        allCategories = allCategories,
        allCategoriesList = allCategoriesList,
        allStockItems = allStockItems,
        appSettings = appSettings,
    )
    ProductAuxDialogs(
        viewModel = viewModel,
        uiState = uiState,
        allCategoriesList = allCategoriesList,
        allStockItems = allStockItems,
        appSettings = appSettings,
    )
}

/** حوارات حذف المنتج ومتغيراته وإضافة المنتج وتعديله. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductCrudDialogs(
    viewModel: ProductsViewModel,
    uiState: ProductsScreenState,
    allCategories: List<String>,
    allCategoriesList: List<Category>,
    allStockItems: List<StockItem>,
    appSettings: AppSettings,
) {
    val context = LocalContext.current

    uiState.productToDelete?.let { productView ->
        AlertDialog(
            onDismissRequest = { uiState.productToDelete = null },
            title = { Text(stringResource(R.string.products_dialogs_host_1)) },
            text = { Text(stringResource(R.string.products_dialogs_host_4, productView.product.name.toString())) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProduct(productView.product.id)
                        uiState.productToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.products_dialogs_host_3)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.productToDelete = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    uiState.productForVariants?.let { pv ->
        ProductVariantsDialog(
            viewModel = viewModel,
            product = pv.product,
            stockItems = allStockItems,
            currencySymbol = appSettings.currencySymbol,
            onDismiss = { uiState.productForVariants = null },
        )
    }

    if (uiState.showAddProductDialog || uiState.productToEdit != null) {
        AddEditProductDialog(
            productView = uiState.productToEdit,
            existingCategories = allCategories,
            initialCategoryName =
                uiState.productToEdit
                    ?.product
                    ?.categoryId
                    ?.let { id -> allCategoriesList.firstOrNull { it.id == id }?.name }
                    .orEmpty(),
            currentSector = appSettings.businessSector,
            currencySymbol = appSettings.currencySymbol,
            enableRecipes = viewModel.features.isOn(FeatureId.RECIPES, appSettings),
            enableBatchTracking = viewModel.features.isOn(FeatureId.BATCH_TRACKING, appSettings),
            enableKitchenDisplay = viewModel.features.isOn(FeatureId.KITCHEN_DISPLAY, appSettings),
            enableScaleBarcode = viewModel.features.isOn(FeatureId.SCALE_BARCODE, appSettings),
            scalePluDigits = appSettings.scaleBarcodeConfig().pluDigits,
            extraBarcodesSection =
                uiState.productToEdit?.product?.id?.takeIf { viewModel.features.isOn(FeatureId.MULTI_BARCODES, appSettings) }?.let { id ->
                    { ProductExtraBarcodesSection(viewModel, id) }
                },
            onDismiss = {
                uiState.showAddProductDialog = false
                uiState.productToEdit = null
            },
            onGenerateBarcode = { viewModel.generateRandomBarcode() },
            onSave = {
                name,
                cat,
                price,
                cost,
                wholesale,
                stock,
                minStock,
                unit,
                barcode,
                expiry,
                batch,
                bType,
                desc,
                tMode,
                attributes,
                variants,
                imageUri,
                prepTime,
                tax,
                scalePlu,
                ->
                val editedProduct = uiState.productToEdit
                if (editedProduct != null) {
                    viewModel.updateProduct(
                        product =
                            editedProduct.product.copy(
                                name = name,
                                price = Money.fromPounds(price),
                                wholesalePrice = Money.fromPounds(wholesale),
                                unit = unit,
                                barcode = barcode,
                                description = desc,
                                trackingMode = tMode,
                                imageUri = imageUri,
                                prepTimeSeconds = prepTime,
                                taxRateId = tax.taxRateId,
                                priceIncludesTax = tax.priceIncludesTax,
                                priceChangeAllowed = tax.priceChangeAllowed,
                                scalePlu = scalePlu,
                            ),
                        categoryName = cat,
                        onResult = { ok, msg ->
                            if (!ok && msg != null) Toast.makeText(context, saveErrorText(context, msg), Toast.LENGTH_LONG).show()
                        },
                    )
                } else if (variants.isNotEmpty()) {
                    viewModel.addProductWithVariants(
                        product =
                            Product(
                                name = name.trim(),
                                price = Money.fromPounds(price),
                                wholesalePrice = Money.fromPounds(wholesale),
                                barcode = barcode,
                                description = desc,
                                unit = unit,
                                trackingMode = tMode,
                                imageUri = imageUri,
                                prepTimeSeconds = prepTime,
                                taxRateId = tax.taxRateId,
                                priceIncludesTax = tax.priceIncludesTax,
                                priceChangeAllowed = tax.priceChangeAllowed,
                                scalePlu = scalePlu,
                            ),
                        attributes = attributes,
                        variants = variants,
                        categoryName = cat,
                    ) { success, message ->
                        Toast.makeText(context, saveErrorText(context, message), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    viewModel.addProduct(
                        name = name,
                        category = cat,
                        price = Money.fromPounds(price),
                        barcode = barcode,
                        description = desc,
                        wholesalePrice = Money.fromPounds(wholesale),
                        stockQuantity = Qty.fromDouble(stock),
                        minStockAlert = Qty.fromDouble(minStock),
                        unit = unit,
                        trackingMode = tMode,
                        costPrice = Money.costFromPounds(cost),
                        expiryDate = expiry,
                        batchNumber = batch,
                        businessType = bType,
                        imageUri = imageUri,
                        prepTimeSeconds = prepTime,
                        tax = tax,
                        scalePlu = scalePlu,
                        onResult = { ok, msg ->
                            if (!ok && msg != null) Toast.makeText(context, saveErrorText(context, msg), Toast.LENGTH_LONG).show()
                        },
                    )
                }
                uiState.showAddProductDialog = false
                uiState.productToEdit = null
            },
        )
    }
}

/** حوارات إدارة الفئات وماسح الباركود وإضافة الخيار وتعديله. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductAuxDialogs(
    viewModel: ProductsViewModel,
    uiState: ProductsScreenState,
    allCategoriesList: List<Category>,
    allStockItems: List<StockItem>,
    appSettings: AppSettings,
) {
    val context = LocalContext.current
    val allProductViews by viewModel.productViews.collectAsStateWithLifecycle()

    if (uiState.showAddCategoryDialog || uiState.categoryToEdit != null) {
        AddEditCategoryDialog(
            viewModel = viewModel,
            categoryToEdit = uiState.categoryToEdit,
            onDismiss = {
                uiState.showAddCategoryDialog = false
                uiState.categoryToEdit = null
            },
            allCategories = allCategoriesList,
            nestedEnabled = viewModel.features.isOn(FeatureId.NESTED_CATEGORIES, appSettings),
        )
    }

    uiState.categoryToDelete?.let { cat ->
        val linkedCount = allProductViews.count { it.product.categoryId == cat.id }
        DeleteCategoryConfirmDialog(
            category = cat,
            productCount = linkedCount,
            onConfirm = {
                viewModel.deleteCategory(cat.name) { updatedProducts ->
                    val msg =
                        if (updatedProducts == 0) {
                            "تم حذف الفئة بنجاح"
                        } else {
                            "تم حذف الفئة، و$updatedProducts منتج أصبحت بدون فئة (تظهر في «الكل»)"
                        }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
                uiState.categoryToDelete = null
            },
            onDismiss = { uiState.categoryToDelete = null },
        )
    }

    if (uiState.showSearchBarcodeScanner) {
        BarcodeScannerModal(
            onDismiss = { uiState.showSearchBarcodeScanner = false },
            onBarcodeScanned = { code, onResult ->
                uiState.searchQuery = code
                onResult(true, context.getString(R.string.products_dialogs_host_2, code.toString()))
                uiState.showSearchBarcodeScanner = false
            },
        )
    }

    if (uiState.showAddAddonDialog || uiState.addonToEdit != null) {
        AddEditAddonDialog(
            addon = uiState.addonToEdit,
            categoriesList = allCategoriesList,
            stockItems = allStockItems,
            currencySymbol = appSettings.currencySymbol,
            onDismiss = {
                uiState.showAddAddonDialog = false
                uiState.addonToEdit = null
            },
            onSave = { name, cat, price, cost, linkedItemId, linkedQty ->
                val editedAddon = uiState.addonToEdit
                if (editedAddon != null) {
                    viewModel.updateProductAddon(
                        editedAddon.copy(
                            name = name,
                            categoryName = cat,
                            price = Money.fromPounds(price),
                            costPrice = Money.fromPounds(cost),
                            linkedStockItemId = linkedItemId,
                            linkedStockItemQty = Qty.fromDouble(linkedQty),
                        ),
                    ) {
                        Toast.makeText(context, "تم تحديث الإضافة بنجاح", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    viewModel.addProductAddon(
                        name = name,
                        categoryName = cat,
                        price = Money.fromPounds(price),
                        costPrice = Money.fromPounds(cost),
                        linkedIngredientId = linkedItemId,
                        linkedIngredientQty = Qty.fromDouble(linkedQty),
                    ) {
                        Toast.makeText(context, "تمت إضافة الخيار بنجاح", Toast.LENGTH_SHORT).show()
                    }
                }
                uiState.showAddAddonDialog = false
                uiState.addonToEdit = null
            },
        )
    }
}

/** رمز خطأ الحفظ كما يصل من الـViewModel إلى نص يقرؤه المستخدم؛ غيره يمر كما هو. */
private fun saveErrorText(
    context: Context,
    message: String?,
): String? = if (message == SCALE_PLU_TAKEN_ERROR) context.getString(R.string.product_scale_plu_taken) else message
