package com.moamen.pos.ui.screens.appsettings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.CallSplit
import com.moamen.pos.ui.icons.Discount
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.Paid
import com.moamen.pos.ui.icons.PauseCircle
import com.moamen.pos.ui.icons.People
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.icons.ShoppingCart
import com.moamen.pos.ui.icons.VolumeUp
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Emerald500
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.Violet500
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.SoundHelper

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsPosSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 3. ميزات نقطة البيع والكاشير
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.POS)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_pos_34),
                subtitle = stringResource(R.string.appsettings_app_settings_pos_28),
                icon = Icons.Default.ShoppingCart,
                iconColor = Emerald500,
            )
        }

        item {
            SettingsCard {
                // تفعيل الخصومات
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_15),
                    description = stringResource(R.string.appsettings_app_settings_pos_3),
                    icon = Icons.Default.Discount,
                    iconColor = Amber500,
                    checked = settings.enableManualDiscount,
                    onCheckedChange = { applyAndSave(settings.copy(enableManualDiscount = it)) },
                    testTag = "toggle_discounts",
                )
                HorizontalDivider(color = Slate100)
                ActionPermissionsSettingsItems(settings) { applyAndSave(it) }
                HorizontalDivider(color = Slate100)

                // حقل اسم العميل / رقم الطاولة
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_21),
                    description = stringResource(R.string.appsettings_app_settings_pos_2),
                    icon = Icons.Default.People,
                    iconColor = Sky600,
                    checked = settings.enableCustomerTableInput,
                    onCheckedChange = { applyAndSave(settings.copy(enableCustomerTableInput = it)) },
                    testTag = "toggle_customer_table",
                )
                HorizontalDivider(color = Slate100)

                // زر الدفع السريع الكاش
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_17),
                    description = stringResource(R.string.appsettings_app_settings_pos_5),
                    icon = Icons.Default.Paid,
                    iconColor = Emerald600,
                    checked = settings.enableQuickCashCheckout,
                    onCheckedChange = { applyAndSave(settings.copy(enableQuickCashCheckout = it)) },
                    testTag = "toggle_quick_cash",
                )
                HorizontalDivider(color = Slate100)

                // الدفع المجزّأ
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_16),
                    description = stringResource(R.string.appsettings_app_settings_pos_26),
                    icon = Icons.AutoMirrored.Filled.CallSplit,
                    iconColor = Sky600,
                    checked = settings.enableSplitPayment,
                    onCheckedChange = { applyAndSave(settings.copy(enableSplitPayment = it)) },
                    testTag = "toggle_split_payment",
                )
                HorizontalDivider(color = Slate100)

                // تعليق الفواتير
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_20),
                    description = stringResource(R.string.appsettings_app_settings_pos_4),
                    icon = Icons.Default.PauseCircle,
                    iconColor = Indigo500,
                    checked = settings.enableHoldOrders,
                    onCheckedChange = { applyAndSave(settings.copy(enableHoldOrders = it)) },
                    testTag = "toggle_hold_orders",
                )
                HorizontalDivider(color = Slate100)

                // سطر جديد لكل إضافة منتج
                FeatureToggleItem(
                    title = stringResource(R.string.settings_new_line_title),
                    description = stringResource(R.string.settings_new_line_desc),
                    icon = Icons.Default.PauseCircle,
                    iconColor = Indigo500,
                    checked = settings.newLinePerAdd,
                    onCheckedChange = { applyAndSave(settings.copy(newLinePerAdd = it)) },
                    testTag = "toggle_new_line_per_add",
                )
                HorizontalDivider(color = Slate100)

                // بيع الجملة
                FeatureToggleItem(
                    title = stringResource(R.string.settings_wholesale_title),
                    description = stringResource(R.string.settings_wholesale_desc),
                    icon = Icons.Default.PauseCircle,
                    iconColor = Indigo500,
                    checked = settings.enableWholesale,
                    onCheckedChange = { applyAndSave(settings.copy(enableWholesale = it)) },
                    testTag = "toggle_wholesale",
                )
                HorizontalDivider(color = Slate100)

                // تصميم التابلت لشاشة البيع
                FeatureToggleItem(
                    title = stringResource(R.string.settings_tablet_pos_title),
                    description = stringResource(R.string.settings_tablet_pos_desc),
                    icon = Icons.Default.PauseCircle,
                    iconColor = Indigo500,
                    checked = settings.enableTabletPosLayout,
                    onCheckedChange = { applyAndSave(settings.copy(enableTabletPosLayout = it)) },
                    testTag = "toggle_tablet_pos",
                )
                PaymentSettingsItems(settings, applyAndSave)
                HorizontalDivider(color = Slate100)

                // حفظ السلة تلقائياً واسترجاعها بعد قفل التطبيق
                FeatureToggleItem(
                    title = stringResource(R.string.settings_cart_draft_title),
                    description = stringResource(R.string.settings_cart_draft_desc),
                    icon = Icons.Default.Restaurant,
                    iconColor = Emerald600,
                    checked = settings.enableCartDraft,
                    onCheckedChange = { applyAndSave(settings.copy(enableCartDraft = it)) },
                    testTag = "toggle_cart_draft",
                )
                HorizontalDivider(color = Slate100)

                // سفري
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_18),
                    description = stringResource(R.string.appsettings_app_settings_pos_8),
                    icon = Icons.Default.Restaurant,
                    iconColor = Emerald600,
                    checked = settings.enableTakeawayOrder,
                    onCheckedChange = { applyAndSave(settings.copy(enableTakeawayOrder = it)) },
                    testTag = "toggle_takeaway_order",
                )
                HorizontalDivider(color = Slate100)

                // دليفري
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_23),
                    description = stringResource(R.string.appsettings_app_settings_pos_7),
                    icon = Icons.Default.LocalShipping,
                    iconColor = Sky600,
                    checked = settings.enableDeliveryOrder,
                    onCheckedChange = { applyAndSave(settings.copy(enableDeliveryOrder = it)) },
                    testTag = "toggle_delivery_order",
                )
                HorizontalDivider(color = Slate100)

                // ماسح الباركود
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_24),
                    description = stringResource(R.string.appsettings_app_settings_pos_6),
                    icon = Icons.Default.QrCodeScanner,
                    iconColor = Indigo500,
                    checked = settings.enableBarcodeScanner,
                    onCheckedChange = { applyAndSave(settings.copy(enableBarcodeScanner = it)) },
                    testTag = "toggle_barcode_scanner",
                )
                HorizontalDivider(color = Slate100)

                // المؤثرات الصوتية للباركود والمنتجات
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_pos_19),
                    description = stringResource(R.string.appsettings_app_settings_pos_13),
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    iconColor = Violet500,
                    checked = settings.enableSoundEffects,
                    onCheckedChange = { applyAndSave(settings.copy(enableSoundEffects = it)) },
                    testTag = "toggle_sound_effects",
                )

                AnimatedVisibility(visible = settings.enableSoundEffects) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // مفتاحا الصوتين كانا مخزَّنين ومستخدمين في السلة لكن بلا أي مفتاح في الشاشة، فلا يمكن إيقافهما منفردين.
                        FeatureToggleItem(
                            title = stringResource(R.string.appsettings_app_settings_pos_32),
                            description = stringResource(R.string.appsettings_app_settings_pos_36),
                            icon = Icons.Default.QrCodeScanner,
                            iconColor = Violet500,
                            checked = settings.enableBarcodeBeep,
                            onCheckedChange = { applyAndSave(settings.copy(enableBarcodeBeep = it)) },
                            testTag = "toggle_barcode_beep",
                        )
                        FeatureToggleItem(
                            title = stringResource(R.string.appsettings_app_settings_pos_29),
                            description = stringResource(R.string.appsettings_app_settings_pos_35),
                            icon = Icons.Default.ShoppingCart,
                            iconColor = Violet500,
                            checked = settings.enableAddToCartBeep,
                            onCheckedChange = { applyAndSave(settings.copy(enableAddToCartBeep = it)) },
                            testTag = "toggle_add_to_cart_beep",
                        )
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 56.dp, end = 16.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { SoundHelper.playBarcodeBeep() },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).testTag("test_barcode_sound_btn"),
                            ) {
                                Text(
                                    stringResource(R.string.appsettings_app_settings_pos_30),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                            OutlinedButton(
                                onClick = { SoundHelper.playAddToCartBeep() },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).testTag("test_add_to_cart_sound_btn"),
                            ) {
                                Text(
                                    stringResource(R.string.appsettings_app_settings_pos_31),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = Slate100)

                // البيع عند نفاد الرصيد: مسموح / ممنوع / بإذن مدير
                OutOfStockPolicyItem(settings, applyAndSave)
            }
        }
    }
}
