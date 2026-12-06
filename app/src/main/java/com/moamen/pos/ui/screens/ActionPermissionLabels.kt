package com.moamen.pos.ui.screens

import androidx.annotation.StringRes
import com.moamen.pos.R
import com.moamen.pos.domain.permission.ActionGroup
import com.moamen.pos.domain.permission.ActionPermission

/** اسم العملية للعرض. `when` شامل بلا فرع افتراضي: إضافة صلاحية جديدة لا تُترجم إلا بإضافة نصها هنا. */
@StringRes
internal fun ActionPermission.labelRes(): Int =
    when (this) {
        ActionPermission.DISCOUNT_APPLY -> R.string.action_discount_apply
        ActionPermission.DISCOUNT_LIMIT_OVERRIDE -> R.string.action_discount_limit
        ActionPermission.INVOICE_CANCEL -> R.string.action_invoice_cancel
        ActionPermission.INVOICE_EDIT -> R.string.action_invoice_edit
        ActionPermission.SALE_RETURN -> R.string.action_sale_return
        ActionPermission.PRICE_OVERRIDE -> R.string.action_price_override
        ActionPermission.TAX_EXEMPT -> R.string.action_tax_exempt
        ActionPermission.SELL_OUT_OF_STOCK -> R.string.action_sell_out_of_stock
        ActionPermission.STOCK_ADJUST -> R.string.action_stock_adjust
        ActionPermission.CASH_MOVEMENT -> R.string.action_cash_movement
        ActionPermission.COST_VIEW -> R.string.action_cost_view
        ActionPermission.REPORTS_EXPORT -> R.string.action_reports_export
    }

@StringRes
internal fun ActionGroup.labelRes(): Int =
    when (this) {
        ActionGroup.DISCOUNTS -> R.string.action_group_discounts
        ActionGroup.INVOICES -> R.string.action_group_invoices
        ActionGroup.STOCK -> R.string.action_group_stock
        ActionGroup.MONEY -> R.string.action_group_money
        ActionGroup.REPORTS -> R.string.action_group_reports
    }
