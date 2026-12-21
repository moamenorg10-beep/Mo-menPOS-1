package com.moamen.pos.ui.screens.appsettings

import androidx.compose.material.icons.Icons
import com.moamen.pos.R
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.Calculate
import com.moamen.pos.ui.icons.Category
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.MenuBook
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Teal600

internal fun stockModuleRows(): List<ModuleRow> = stockModuleRowsFirstHalf() + stockModuleRowsSecondHalf()

internal fun stockModuleRowsFirstHalf(): List<ModuleRow> =
    listOf(
        ModuleRow(
            FeatureId.RECIPES,
            R.string.appsettings_app_settings_ops_21,
            R.string.appsettings_app_settings_ops_8,
            Icons.AutoMirrored.Filled.MenuBook,
            Indigo500,
            "toggle_enable_recipes",
        ),
        ModuleRow(
            FeatureId.BATCH_TRACKING,
            R.string.appsettings_app_settings_ops_19,
            R.string.appsettings_app_settings_ops_2,
            Icons.Default.AccessTime,
            Amber500,
            "toggle_enable_batch",
        ),
        ModuleRow(
            FeatureId.WEIGHT_SALES,
            R.string.appsettings_app_settings_ops_23,
            R.string.appsettings_app_settings_ops_16,
            Icons.Default.Calculate,
            Teal600,
            "toggle_enable_weight",
        ),
        ModuleRow(
            FeatureId.SCALE_BARCODE,
            R.string.settings_scale_barcode_title,
            R.string.settings_scale_barcode_desc,
            Icons.Default.Calculate,
            Teal600,
            "toggle_scale_barcode",
        ),
    )

internal fun stockModuleRowsSecondHalf(): List<ModuleRow> =
    listOf(
        ModuleRow(
            FeatureId.STOCK_COUNT,
            R.string.settings_stock_count_title,
            R.string.settings_stock_count_desc,
            Icons.Default.Inventory,
            Teal600,
            "toggle_stock_count",
        ),
        ModuleRow(
            FeatureId.REORDER,
            R.string.settings_reorder_title,
            R.string.settings_reorder_desc,
            Icons.Default.Inventory,
            Teal600,
            "toggle_reorder",
        ),
        ModuleRow(
            FeatureId.NESTED_CATEGORIES,
            R.string.settings_nested_categories_title,
            R.string.settings_nested_categories_desc,
            Icons.Default.Category,
            Teal600,
            "toggle_nested_categories",
        ),
        ModuleRow(
            FeatureId.MULTI_BARCODES,
            R.string.settings_multi_barcodes_title,
            R.string.settings_multi_barcodes_desc,
            Icons.Default.QrCode,
            Teal600,
            "toggle_multi_barcodes",
        ),
    )
