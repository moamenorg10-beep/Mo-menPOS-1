package com.moamen.pos.ui.screens.printer

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moamen.pos.R
import com.moamen.pos.ui.icons.AddPhotoAlternate
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.ImageStorage

// بطاقة شعار المطعم واسم الفرع.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterLogoCard(
    uiState: PrinterSettingsScreenState,
    logoPickerLauncher: ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>,
) {
    var showLogo by uiState.showLogo
    var branchName by uiState.branchName

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = PosPrimary)
                Text(
                    text = stringResource(R.string.printer_logo_card_7),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // المفتاح الخاص بإظهار/إخفاء الشعار
            SettingSwitchRow(
                title = stringResource(R.string.printer_logo_card_2),
                subtitle = stringResource(R.string.printer_logo_card_9),
                checked = showLogo,
                onCheckedChange = { showLogo = it },
                modifier = Modifier.testTag("toggle_show_logo_switch"),
            )

            PrinterLogoPickerSection(
                uiState = uiState,
                logoPickerLauncher = logoPickerLauncher,
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // اسم الفرع
            OutlinedTextField(
                value = branchName,
                onValueChange = { branchName = it },
                label = {
                    Text(stringResource(R.string.printer_logo_card_4), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                placeholder = {
                    Text(stringResource(R.string.printer_logo_card_11), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// رفع شعار المطعم أو اختيار أيقونة الشعار المعتمدة (يظهر عند تفعيل الشعار).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterLogoPickerSection(
    uiState: PrinterSettingsScreenState,
    logoPickerLauncher: ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>,
) {
    val context = LocalContext.current
    val showLogo by uiState.showLogo
    var logoUri by uiState.logoUri
    var logoPreset by uiState.logoPreset

    if (showLogo) {
        Spacer(modifier = Modifier.height(8.dp))

        // رفع صورة الشعار من الجهاز
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val resolvedInvoiceLogo = ImageStorage.resolveImagePath(context, logoUri, "invoice_logo")
            if (resolvedInvoiceLogo.isNotBlank()) {
                Box(
                    modifier =
                        Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, PosPrimary, RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = resolvedInvoiceLogo,
                        contentDescription = stringResource(R.string.printer_logo_card_6),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            Button(
                onClick = {
                    logoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text =
                        if (logoUri.isBlank()) {
                            stringResource(
                                R.string.printer_logo_card_3,
                            )
                        } else {
                            stringResource(R.string.printer_logo_card_5)
                        },
                    fontSize = 12.sp,
                )
            }

            if (logoUri.isNotBlank()) {
                IconButton(
                    onClick = {
                        logoUri = ""
                        Toast.makeText(context, "تم إزالة الشعار الخاص", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.printer_logo_card_12), tint = PosDanger)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            stringResource(R.string.printer_logo_card_1),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val presets =
                listOf(
                    Triple("RESTAURANT", stringResource(R.string.printer_logo_card_13), Icons.Default.Restaurant),
                    Triple("BURGER", stringResource(R.string.printer_logo_card_14), Icons.Default.Restaurant),
                    Triple("COFFEE", stringResource(R.string.printer_logo_card_10), Icons.Default.Storefront),
                    Triple("CHEF", stringResource(R.string.printer_logo_card_8), Icons.Default.Restaurant),
                )

            presets.forEach { (presetKey, label, _) ->
                FilterChip(
                    selected = logoPreset == presetKey,
                    onClick = { logoPreset = presetKey },
                    label = { Text(label, fontSize = 11.sp) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PosPrimary,
                            selectedLabelColor = Color.White,
                        ),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
