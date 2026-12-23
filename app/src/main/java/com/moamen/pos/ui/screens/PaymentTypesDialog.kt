@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.PaymentAccountingKinds
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.viewmodel.PaymentsViewModel
import org.koin.androidx.compose.koinViewModel

private val KINDS =
    listOf(
        PaymentAccountingKinds.CASH to R.string.payment_kind_cash,
        PaymentAccountingKinds.CARD to R.string.payment_kind_card,
        PaymentAccountingKinds.WALLET to R.string.payment_kind_wallet,
    )

@Composable
fun PaymentTypesDialog(onDismiss: () -> Unit) {
    val viewModel: PaymentsViewModel = koinViewModel()
    val types by viewModel.customTypes.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(PaymentAccountingKinds.WALLET) }
    var failed by rememberSaveable { mutableStateOf(false) }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.payment_types_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!viewModel.allowed()) {
                    Text(stringResource(R.string.payment_types_admin_only))
                    return@Column
                }
                Text(stringResource(R.string.payment_types_hint))
                types.forEach { type ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(type.name, Modifier.weight(1f))
                        Switch(type.isActive, onCheckedChange = { viewModel.setActive(type.id, it) })
                    }
                }
                HorizontalDivider()
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        failed = false
                    },
                    label = { Text(stringResource(R.string.payment_types_name)) },
                    singleLine = true,
                    isError = failed,
                )
                if (failed) Text(stringResource(R.string.payment_types_duplicate))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KINDS.forEach { (value, label) ->
                        FilterChip(selected = kind == value, onClick = { kind = value }, label = { Text(stringResource(label)) })
                    }
                }
                TextButton(
                    onClick = {
                        viewModel.addType(name, kind) { added ->
                            failed = !added
                            if (added) name = ""
                        }
                    },
                ) { Text(stringResource(R.string.payment_types_add)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.payment_types_close)) } },
    )
}
