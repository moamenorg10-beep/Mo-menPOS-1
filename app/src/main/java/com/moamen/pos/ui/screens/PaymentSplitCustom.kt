package com.moamen.pos.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.PaymentType
import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.domain.payments.PaymentLines
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.util.Money

private const val ENTRY_SEPARATOR = ";"
private const val VALUE_SEPARATOR = "="

/** خانات الأنواع المخصصة محفوظة كنص «id=مبلغ» حتى تبقى بعد تدوير الشاشة. */
internal fun customEntries(state: String): Map<Long, String> =
    state
        .split(ENTRY_SEPARATOR)
        .mapNotNull { entry ->
            val id = entry.substringBefore(VALUE_SEPARATOR).toLongOrNull() ?: return@mapNotNull null
            id to entry.substringAfter(VALUE_SEPARATOR)
        }.toMap()

private fun encode(entries: Map<Long, String>): String {
    val pairs = entries.entries.map { (id, text) -> "$id$VALUE_SEPARATOR$text" }
    return pairs.joinToString(ENTRY_SEPARATOR)
}

/** ناتج قراءة الخانات: null في [payments] عند وجود مبلغ غير صالح. */
internal data class CustomInput(
    val types: List<PaymentType>,
    val payments: List<CustomPayment>?,
) {
    val total: Long get() = payments.orEmpty().sumOf { it.amount }

    fun inBucket(key: String): Long =
        payments.orEmpty().sumOf { payment ->
            val kind = types.first { it.id == payment.typeId }.accountingKind
            if (PaymentLines.bucketKey(kind) == key) payment.amount else 0L
        }
}

internal fun readCustomInput(
    types: List<PaymentType>,
    state: String,
    totalAmount: Long,
): CustomInput {
    val entries = customEntries(state)
    var valid = true
    val payments =
        types.mapNotNull { type ->
            val amount = parseQirsh(entries[type.id].orEmpty())
            if (amount == null || amount !in 0L..totalAmount) valid = false
            if (amount != null && amount > 0L) CustomPayment(type.id, amount) else null
        }
    return CustomInput(types, payments.takeIf { valid })
}

@Composable
internal fun CustomPaymentFields(
    types: List<PaymentType>,
    state: String,
    totalAmount: Long,
    onChange: (String) -> Unit,
    onPayAll: (String) -> Unit,
) {
    val entries = customEntries(state)
    types.forEach { type ->
        PaymentField(
            label = type.name,
            value = entries[type.id].orEmpty(),
            icon = Icons.Default.AccountBalanceWallet,
            onFillRemaining = null,
            onValueChange = { onChange(encode(entries + (type.id to it.replace(ENTRY_SEPARATOR, "")))) },
        )
        FilterChip(
            selected = parseQirsh(entries[type.id].orEmpty()) == totalAmount,
            onClick = { onPayAll(encode(mapOf(type.id to Money.format(totalAmount).replace(",", "")))) },
            label = { Text(stringResource(R.string.payment_custom_all, type.name), fontSize = 11.5.sp) },
        )
    }
}
