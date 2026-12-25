package com.moamen.pos.ui.screens.sync

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.sync.SyncManager
import com.moamen.pos.sync.SyncPassword
import com.moamen.pos.sync.publishSnapshot
import com.moamen.pos.ui.screens.appsettings.SettingsCard
import kotlinx.coroutines.launch

/** كلمة مرور تشفير ملفات المزامنة. حفظ الحقل فارغاً يلغي التشفير. */
@Composable
internal fun SyncPasswordCard(canChange: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var isSet by remember { mutableStateOf(SyncPassword.isSet(context)) }
    val saved = stringResource(R.string.auto_backup_password_saved)
    val failed = stringResource(R.string.auto_backup_password_failed)
    SettingsCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.sync_password_title), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                stringResource(if (isSet) R.string.sync_password_on else R.string.sync_password_off),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.sync_password_field)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                enabled = canChange,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                enabled = canChange && (password.length >= SyncPassword.MIN_LENGTH || (password.isEmpty() && isSet)),
                onClick = {
                    val ok = SyncPassword.save(context, password)
                    if (ok) {
                        isSet = password.isNotEmpty()
                        password = ""
                        scope.launch { SyncManager.get(context).publishSnapshot() }
                    }
                    Toast.makeText(context, if (ok) saved else failed, Toast.LENGTH_SHORT).show()
                },
            ) {
                Text(stringResource(R.string.auto_backup_password_save))
            }
        }
    }
}
