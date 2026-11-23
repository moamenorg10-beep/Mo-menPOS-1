package com.moamen.pos.ui.screens.appsettings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.moamen.pos.R
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.AddPhotoAlternate
import com.moamen.pos.ui.icons.Category
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Paid
import com.moamen.pos.ui.icons.Store
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.ImageStorage
import com.moamen.pos.util.applyPreset

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsIdentitySection(
    uiState: AppSettingsScreenState,
    context: Context,
    applyAndSave: (AppSettings) -> Boolean,
    pickLogoLauncher: ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    var storeNameInput by uiState.storeNameInput
    var currencyInput by uiState.currencyInput
    // =========================================================================
    // 8. هوية المنشأة والعملة واللوجو
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.IDENTITY)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_51),
                subtitle = stringResource(R.string.appsettings_app_settings_19),
                icon = Icons.Default.Store,
                iconColor = PosPrimary,
            )
        }

        item {
            SettingsCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // لوجو المتجر
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PosPrimary.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, PosPrimary.copy(alpha = 0.3f)),
                                modifier = Modifier.size(60.dp),
                            ) {
                                val resolvedLogoPath = ImageStorage.resolveImagePath(context, settings.storeLogoUri, "store_logo")
                                if (resolvedLogoPath.isNotBlank()) {
                                    AsyncImage(
                                        model = resolvedLogoPath,
                                        contentDescription = stringResource(R.string.login_screen_2),
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Storefront,
                                            contentDescription = null,
                                            tint = PosPrimary,
                                            modifier = Modifier.size(32.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = stringResource(R.string.appsettings_app_settings_40),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text =
                                        if (settings.storeLogoUri.isNotBlank()) {
                                            stringResource(
                                                R.string.appsettings_app_settings_26,
                                            )
                                        } else {
                                            stringResource(R.string.appsettings_app_settings_52)
                                        },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (settings.storeLogoUri.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        if (applyAndSave(settings.copy(storeLogoUri = ""))) {
                                            Toast.makeText(context, "تمت إزالة اللوجو", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.appsettings_app_settings_31),
                                        tint = PosDanger,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    pickLogoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                modifier = Modifier.height(38.dp).testTag("pick_store_logo_button"),
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (settings.storeLogoUri.isNotBlank()) {
                                        stringResource(
                                            R.string.common_27,
                                        )
                                    } else {
                                        stringResource(R.string.appsettings_app_settings_1)
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Slate100)

                    val sectors =
                        listOf(
                            "GENERAL" to stringResource(R.string.appsettings_app_settings_48),
                            "RESTAURANT" to stringResource(R.string.appsettings_app_settings_44),
                            "BAKERY" to stringResource(R.string.appsettings_app_settings_42),
                            "SUPERMARKET" to stringResource(R.string.appsettings_app_settings_35),
                            "PHARMACY" to stringResource(R.string.appsettings_app_settings_36),
                            "RETAIL" to stringResource(R.string.appsettings_app_settings_45),
                            "ELECTRONICS" to stringResource(R.string.appsettings_app_settings_4),
                        )
                    val currentSectorPair = sectors.firstOrNull { it.first == settings.businessSector } ?: (settings.businessSector to settings.businessSector)
                    SearchableDropdown(
                        label = stringResource(R.string.appsettings_app_settings_37),
                        options = sectors,
                        selectedOption = currentSectorPair,
                        onOptionSelected = { (secKey, secLabel) ->
                            if (applyAndSave(settings.applyPreset(secKey))) {
                                Toast
                                    .makeText(
                                        context,
                                        "تم تطبيق قالب $secLabel",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                            }
                        },
                        optionToString = { it.second },
                        placeholder = stringResource(R.string.appsettings_app_settings_7),
                        searchPlaceholder = stringResource(R.string.appsettings_app_settings_15),
                        leadingIcon = { Icon(Icons.Default.Category, contentDescription = null, tint = PosPrimary) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = storeNameInput,
                        onValueChange = { raw ->
                            // الاسم الفارغ لا يُحفظ (كان يُحفظ فارغاً فيظهر الإيصال والتقارير بلا اسم متجر).
                            storeNameInput = raw
                            val name = raw.trim()
                            if (name.isNotEmpty() && name != settings.storeName) {
                                applyAndSave(settings.copy(storeName = name))
                            }
                        },
                        isError = storeNameInput.isBlank(),
                        label = {
                            Text(
                                stringResource(R.string.appsettings_app_settings_11),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Store, contentDescription = null, tint = PosPrimary) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("store_name_input"),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true,
                    )

                    OutlinedTextField(
                        value = currencyInput,
                        onValueChange = { raw ->
                            // الرمز الفارغ لا يُحفظ، وبحد أقصى 10 أحرف كي لا يكسر تنسيق الإيصال.
                            val limited = raw.take(10)
                            currencyInput = limited
                            val symbol = limited.trim()
                            if (symbol.isNotEmpty() && symbol != settings.currencySymbol) {
                                applyAndSave(settings.copy(currencySymbol = symbol))
                            }
                        },
                        isError = currencyInput.isBlank(),
                        label = {
                            Text(
                                stringResource(R.string.appsettings_app_settings_34),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Paid, contentDescription = null, tint = Amber600) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("currency_symbol_input"),
                        shape = RoundedCornerShape(10.dp),
                        singleLine = true,
                    )
                }
            }
        }
    }
}
