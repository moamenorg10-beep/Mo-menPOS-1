package com.moamen.pos.ui.screens.inventory

import android.content.res.Resources
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import com.moamen.pos.R
import com.moamen.pos.domain.imports.ImportError
import com.moamen.pos.domain.imports.ImportField
import com.moamen.pos.ui.viewmodel.ImportBlock

/** نصوص معالج الاستيراد: كلها من strings.xml، والمرادفات للربط التلقائي من string-array. */
@StringRes
internal fun importFieldLabel(field: ImportField): Int =
    when (field) {
        ImportField.NAME -> R.string.import_field_name
        ImportField.BARCODE -> R.string.import_field_barcode
        ImportField.CATEGORY -> R.string.import_field_category
        ImportField.PRICE -> R.string.import_field_price
        ImportField.WHOLESALE_PRICE -> R.string.import_field_wholesale
        ImportField.COST -> R.string.import_field_cost
        ImportField.UNIT -> R.string.import_field_unit
        ImportField.OPENING_QTY -> R.string.import_field_opening
        ImportField.MIN_ALERT -> R.string.import_field_min_alert
        ImportField.PREFERRED_QTY -> R.string.import_field_preferred
        ImportField.TAX_RATE -> R.string.import_field_tax
        ImportField.DESCRIPTION -> R.string.import_field_description
    }

@StringRes
internal fun importErrorLabel(error: ImportError): Int =
    when (error) {
        ImportError.MISSING_NAME -> R.string.import_err_missing_name
        ImportError.MISSING_PRICE -> R.string.import_err_missing_price
        ImportError.BAD_NUMBER -> R.string.import_err_bad_number
        ImportError.BARCODE_TAKEN -> R.string.import_err_barcode_taken
        ImportError.DUPLICATE_IN_FILE -> R.string.import_err_duplicate_in_file
        ImportError.AMBIGUOUS_NAME -> R.string.import_err_ambiguous_name
    }

/** null = لا رسالة. */
@StringRes
internal fun importBlockLabel(block: ImportBlock): Int? =
    when (block) {
        ImportBlock.NONE -> null
        ImportBlock.DENIED -> R.string.import_block_denied
        ImportBlock.EMPTY_FILE -> R.string.import_block_empty
        ImportBlock.NO_NAME_COLUMN -> R.string.import_block_no_name
        ImportBlock.NO_PRICE_COLUMN -> R.string.import_block_no_price
        ImportBlock.NOTHING_TO_IMPORT -> R.string.import_block_nothing
        ImportBlock.FAILED -> R.string.import_block_failed
    }

@ArrayRes
private fun synonymArray(field: ImportField): Int =
    when (field) {
        ImportField.NAME -> R.array.import_syn_name
        ImportField.BARCODE -> R.array.import_syn_barcode
        ImportField.CATEGORY -> R.array.import_syn_category
        ImportField.PRICE -> R.array.import_syn_price
        ImportField.WHOLESALE_PRICE -> R.array.import_syn_wholesale
        ImportField.COST -> R.array.import_syn_cost
        ImportField.UNIT -> R.array.import_syn_unit
        ImportField.OPENING_QTY -> R.array.import_syn_opening
        ImportField.MIN_ALERT -> R.array.import_syn_min_alert
        ImportField.PREFERRED_QTY -> R.array.import_syn_preferred
        ImportField.TAX_RATE -> R.array.import_syn_tax
        ImportField.DESCRIPTION -> R.array.import_syn_description
    }

internal fun importSynonyms(resources: Resources): Map<ImportField, List<String>> =
    ImportField.entries.associateWith { resources.getStringArray(synonymArray(it)).toList() }
