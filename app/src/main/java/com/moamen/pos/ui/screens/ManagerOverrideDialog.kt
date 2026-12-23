package com.moamen.pos.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.viewmodel.ActionPermissionsViewModel
import com.moamen.pos.ui.viewmodel.OverrideOutcome
import org.koin.androidx.compose.koinViewModel

/** عملية تنتظر موافقة مدير: ما ينقص ([actions])، ونطاقها (رقم فاتورة مثلاً)، وما يُنفَّذ بعد الموافقة. */
internal class PendingOverride(
    val actions: Set<ActionPermission>,
    val scope: Long?,
    val block: () -> Unit,
)

/**
 * بوابة الشاشة لعمليات تحتاج صلاحية: [run] تنفّذ العملية فوراً إن لم ينقص المستخدم شيء، وإلا تفتح حوار موافقة المدير
 * وتنفّذها بعد نجاحه. الإذن يُستهلك داخل العملية نفسها في الـViewModel، فلا تتخطاه الشاشة بتعديل الحالة.
 * استعملها مع `Host()` مرة واحدة في الشاشة.
 */
internal class OverrideGate(
    val viewModel: ActionPermissionsViewModel,
) {
    var pending by mutableStateOf<PendingOverride?>(null)

    fun run(
        required: Set<ActionPermission>,
        scope: Long? = null,
        block: () -> Unit,
    ) {
        val missing = viewModel.missing(required)
        if (missing.isEmpty()) block() else pending = PendingOverride(missing, scope, block)
    }
}

@Composable
internal fun rememberOverrideGate(): OverrideGate {
    val viewModel: ActionPermissionsViewModel = koinViewModel()
    return remember(viewModel) { OverrideGate(viewModel) }
}

/** يعرض حوار موافقة المدير عند وجود عملية معلّقة في [OverrideGate]. */
@Composable
internal fun OverrideGate.Host() {
    val request = pending ?: return
    ManagerOverrideDialog(
        viewModel = viewModel,
        actions = request.actions,
        scope = request.scope,
        onApproved = {
            pending = null
            request.block()
        },
        onDismiss = { pending = null },
    )
}

@Suppress("LongMethod") // حوار واحد متماسك (حقول + حالة + أزرار)؛ تفتيته يبعثر حالته المحلية
@Composable
internal fun ManagerOverrideDialog(
    viewModel: ActionPermissionsViewModel,
    actions: Set<ActionPermission>,
    scope: Long?,
    onApproved: () -> Unit,
    onDismiss: () -> Unit,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }
    var lockedSeconds by rememberSaveable { mutableStateOf(0) }
    var busy by rememberSaveable { mutableStateOf(false) }
    val resources = LocalResources.current
    val names = actions.joinToString(" + ") { resources.getString(it.labelRes()) }
    FullScreenAlert(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.override_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.override_message, names))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.override_username)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("override_username"),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.override_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("override_password"),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.override_reason)) },
                    modifier = Modifier.fillMaxWidth().testTag("override_reason"),
                )
                val message = errorRes
                if (message != null) {
                    val text =
                        if (message == R.string.override_err_locked) {
                            resources.getString(message, lockedSeconds)
                        } else {
                            resources.getString(message)
                        }
                    Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && username.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.testTag("override_confirm"),
                onClick = {
                    busy = true
                    viewModel.requestOverride(actions, scope, username, password, reason) { outcome ->
                        busy = false
                        when (outcome) {
                            OverrideOutcome.APPROVED -> {
                                onApproved()
                            }

                            OverrideOutcome.REASON_REQUIRED -> {
                                errorRes = R.string.override_err_reason
                            }

                            OverrideOutcome.INVALID_CREDENTIALS -> {
                                errorRes = R.string.override_err_credentials
                            }

                            OverrideOutcome.NOT_AUTHORIZED -> {
                                errorRes = R.string.override_err_not_authorized
                            }

                            OverrideOutcome.TOO_MANY_ATTEMPTS -> {
                                lockedSeconds = viewModel.lockSecondsLeft(username)
                                errorRes = R.string.override_err_locked
                            }

                            OverrideOutcome.NOT_SIGNED_IN -> {
                                errorRes = R.string.override_err_not_signed_in
                            }

                            OverrideOutcome.ERROR -> {
                                errorRes = R.string.override_err_generic
                            }
                        }
                    }
                },
            ) { Text(stringResource(R.string.override_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.override_cancel)) } },
    )
}
