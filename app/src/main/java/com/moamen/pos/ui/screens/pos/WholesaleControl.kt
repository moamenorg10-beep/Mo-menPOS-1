package com.moamen.pos.ui.screens.pos

import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.viewmodel.PosViewModel

/** زر «بيع بالجملة» للسلة الحالية؛ يظهر فقط عند تفعيل بيع الجملة من الإعدادات. */
@Composable
internal fun WholesaleControl(viewModel: PosViewModel) {
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()
    val wholesale by viewModel.wholesale.collectAsStateWithLifecycle()
    if (!settings.enableWholesale) return
    FilterChip(
        selected = wholesale,
        onClick = { viewModel.setWholesale(!wholesale) },
        label = { Text(stringResource(R.string.wholesale_sale_chip)) },
    )
}
