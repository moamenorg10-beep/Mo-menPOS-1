package com.moamen.pos.ui.screens.appsettings

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.moamen.pos.R
import com.moamen.pos.util.AutoBackupPassword

private const val MIN_LENGTH = 8

/** كلمة مرور تشفير النسخ التلقائي. حفظ الحقل فارغاً يلغي التشفير. */
@Composable
internal fun AutoBackupPasswordField() {
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var isSet by remember { mutableStateOf(AutoBackupPassword.isSet(context)) }
    val failed = stringResource(R.string.auto_backup_password_failed)
    val saved = stringResource(R.string.auto_backup_password_saved)
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = {
            Text(stringResource(if (isSet) R.string.auto_backup_password_change else R.string.auto_backup_password_new))
        },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    TextButton(
        enabled = password.length >= MIN_LENGTH || (password.isEmpty() && isSet),
        onClick = {
            val ok = AutoBackupPassword.save(context, password)
            if (ok) {
                isSet = password.isNotEmpty()
                password = ""
            }
            Toast.makeText(context, if (ok) saved else failed, Toast.LENGTH_SHORT).show()
        },
    ) {
        Text(stringResource(R.string.auto_backup_password_save))
    }
}
