package com.moamen.pos.ui.screens.suppliers

import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.FileDownload
import com.moamen.pos.ui.icons.FileUpload
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.DataTransferViewModel
import com.moamen.pos.util.AppDateFormatter
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

/** الشريط العلوي لشاشة الموردين: رجوع وتصدير واستيراد إكسيل. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersTopBar(
    uiState: SuppliersScreenState,
    createCsvLauncher: ManagedActivityResultLauncher<String, Uri?>,
    importCsvLauncher: ManagedActivityResultLauncher<Array<String>, Uri?>,
    onBack: () -> Unit,
) {
    val dataTransferViewModel: DataTransferViewModel = koinViewModel()
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.suppliers_top_bar_1),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("suppliers_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
            }
        },
        actions = {
            IconButton(
                onClick = {
                    dataTransferViewModel.exportSuppliersExcel { csv ->
                        val timestamp = AppDateFormatter("yyyyMMdd_HHmm", Locale.US).format(Date())
                        uiState.pendingCsvContent = csv
                        createCsvLauncher.launch("suppliers_$timestamp.csv")
                    }
                },
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = stringResource(R.string.common_26), tint = Color.White)
            }
            IconButton(
                onClick = {
                    importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                },
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = stringResource(R.string.common_19), tint = Color.White)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
    )
}
