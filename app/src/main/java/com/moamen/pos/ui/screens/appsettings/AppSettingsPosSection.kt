package com.moamen.pos.ui.screens.appsettings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.Calculate
import com.moamen.pos.ui.icons.CallSplit
import com.moamen.pos.ui.icons.Discount
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.Paid
import com.moamen.pos.ui.icons.PauseCircle
import com.moamen.pos.ui.icons.People
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.icons.ShoppingCart
import com.moamen.pos.ui.icons.Star
import com.moamen.pos.ui.icons.VolumeUp
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Emerald500
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Rose600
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
    var taxRateInput by uiState.taxRateInput
    // =========================================================================
    // 3. ميزات نقطة البيع والكاشير
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.POS)) {
        item {
            CategoryHeader(
                title = "ميزات نقطة البيع والكاشير (POS)",
                subtitle = "خيارات احتساب المبيعات والضرائب والخصومات وسرعة إدخال الطلب",
                icon = Icons.Default.ShoppingCart,
                iconColor = Emerald500,
            )
        }

        item {
            SettingsCard {
                // تفعيل الضريبة
                FeatureToggleItem(
                    title = "تفعيل ضريبة القيمة المضافة (VAT)",
                    description = "حساب وإضافة الضريبة تلقائياً على إجمالي الفاتورة وعرضها بالإيصال",
                    icon = Icons.Default.Calculate,
                    iconColor = Emerald500,
                    checked = settings.enableVatTax,
                    onCheckedChange = { applyAndSave(settings.copy(enableVatTax = it)) },
                    testTag = "toggle_vat_tax",
                )

                // حقل تعديل نسبة الضريبة
                AnimatedVisibility(visible = settings.enableVatTax) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 56.dp, end = 16.dp, bottom = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val taxInvalid = parseVatPercentInput(taxRateInput) == null
                            OutlinedTextField(
                                value = taxRateInput,
                                onValueChange = { raw ->
                                    // يُقبل رقم عشري فقط (أرقام عربية أو إنجليزية)، وأكبر من 100 يُرجَع إلى 100.
                                    // الفراغ أو النص غير الرقمي لا يُحفظ (كان الفراغ يحفظ 0%، و«NaN» يفسد الضريبة).
                                    val clean = sanitizeDecimalInput(raw)
                                    val typed = clean.toDoubleOrNull()
                                    taxRateInput = if (typed != null && typed > 100.0) "100" else clean
                                    val rate = parseVatPercentInput(clean)
                                    if (rate != null && rate != settings.vatRatePercent) {
                                        applyAndSave(settings.copy(vatRatePercent = rate))
                                    }
                                },
                                label = { Text("نسبة الضريبة (%)", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                                isError = taxInvalid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.width(130.dp).testTag("vat_rate_input"),
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true,
                            )
                            Text(
                                text = if (taxInvalid) "أدخل نسبة بين 0 و100" else "القيمة: ${settings.vatRatePercent}%",
                                fontSize = 12.sp,
                                color = if (taxInvalid) MaterialTheme.colorScheme.error else Emerald600,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        }
                    }
                }
                HorizontalDivider(color = Slate100)

                // تفعيل الخصومات
                FeatureToggleItem(
                    title = "تفعيل الخصومات اليدوية",
                    description = "إتاحة تطبيق خصم خاص على الفاتورة عند الدفع",
                    icon = Icons.Default.Discount,
                    iconColor = Amber500,
                    checked = settings.enableManualDiscount,
                    onCheckedChange = { applyAndSave(settings.copy(enableManualDiscount = it)) },
                    testTag = "toggle_discounts",
                )
                HorizontalDivider(color = Slate100)

                // حقل اسم العميل / رقم الطاولة
                FeatureToggleItem(
                    title = "تفعيل حقل اسم العميل / رقم الطاولة",
                    description = "إتاحة تحديد عميل مسجل أو كتابة رقم الطاولة للفاتورة",
                    icon = Icons.Default.People,
                    iconColor = Sky600,
                    checked = settings.enableCustomerTableInput,
                    onCheckedChange = { applyAndSave(settings.copy(enableCustomerTableInput = it)) },
                    testTag = "toggle_customer_table",
                )
                HorizontalDivider(color = Slate100)

                // زر الدفع السريع الكاش
                FeatureToggleItem(
                    title = "تفعيل السداد السريع الفوري (Quick Cash)",
                    description = "إتمام الطلب وطباعة الفاتورة بلمسة واحدة دون نوافذ إضافية",
                    icon = Icons.Default.Paid,
                    iconColor = Emerald600,
                    checked = settings.enableQuickCashCheckout,
                    onCheckedChange = { applyAndSave(settings.copy(enableQuickCashCheckout = it)) },
                    testTag = "toggle_quick_cash",
                )
                HorizontalDivider(color = Slate100)

                // الدفع المجزّأ
                FeatureToggleItem(
                    title = "تفعيل الدفع المجزّأ",
                    description = "تقسيم مبلغ الفاتورة على أكثر من طريقة دفع (نقدي/بطاقة/QR). عند التعطيل تُقبل طريقة دفع واحدة",
                    icon = Icons.AutoMirrored.Filled.CallSplit,
                    iconColor = Sky600,
                    checked = settings.enableSplitPayment,
                    onCheckedChange = { applyAndSave(settings.copy(enableSplitPayment = it)) },
                    testTag = "toggle_split_payment",
                )
                HorizontalDivider(color = Slate100)

                // البيع الآجل
                FeatureToggleItem(
                    title = "تفعيل البيع الآجل",
                    description = "تسجيل جزء من الفاتورة (أو كلها) آجلاً على عميل مسجل، مع صلاحية مستقلة للمستخدمين",
                    icon = Icons.Default.AccountBalanceWallet,
                    iconColor = Rose600,
                    checked = settings.enableCreditSales,
                    onCheckedChange = { applyAndSave(settings.copy(enableCreditSales = it)) },
                    testTag = "toggle_credit_sales",
                )
                HorizontalDivider(color = Slate100)

                // نقاط الولاء
                FeatureToggleItem(
                    title = "تفعيل نقاط الولاء والاستبدال",
                    description = "اكتساب النقاط للعملاء المسجلين واستبدالها بخصم. عند التعطيل لا تُكتسب ولا تُستبدل نقاط",
                    icon = Icons.Default.Star,
                    iconColor = Amber500,
                    checked = settings.enableLoyaltyPoints,
                    onCheckedChange = { applyAndSave(settings.copy(enableLoyaltyPoints = it)) },
                    testTag = "toggle_loyalty_points",
                )
                HorizontalDivider(color = Slate100)

                // تعليق الفواتير
                FeatureToggleItem(
                    title = "تفعيل تعليق الفواتير",
                    description = "إتاحة تعليق الفاتورة الحالية واسترجاعها لاحقاً",
                    icon = Icons.Default.PauseCircle,
                    iconColor = Indigo500,
                    checked = settings.enableHoldOrders,
                    onCheckedChange = { applyAndSave(settings.copy(enableHoldOrders = it)) },
                    testTag = "toggle_hold_orders",
                )
                HorizontalDivider(color = Slate100)

                // رقم الطاولة على الطلب المفتوح
                FeatureToggleItem(
                    title = stringResource(R.string.settings_table_numbers_title),
                    description = stringResource(R.string.settings_table_numbers_desc),
                    icon = Icons.Default.Restaurant,
                    iconColor = Amber600,
                    checked = settings.enableTableNumbers,
                    onCheckedChange = { applyAndSave(settings.copy(enableTableNumbers = it)) },
                    testTag = "toggle_table_numbers",
                )
                HorizontalDivider(color = Slate100)

                // الإرسال للمطبخ بدفعات
                FeatureToggleItem(
                    title = stringResource(R.string.settings_kitchen_batches_title),
                    description = stringResource(R.string.settings_kitchen_batches_desc),
                    icon = Icons.Default.Restaurant,
                    iconColor = Emerald600,
                    checked = settings.enableKitchenBatches,
                    onCheckedChange = { applyAndSave(settings.copy(enableKitchenBatches = it)) },
                    testTag = "toggle_kitchen_batches",
                )
                HorizontalDivider(color = Slate100)

                // شاشة التحضير
                FeatureToggleItem(
                    title = stringResource(R.string.settings_kitchen_display_title),
                    description = stringResource(R.string.settings_kitchen_display_desc),
                    icon = Icons.Default.AccessTime,
                    iconColor = Emerald600,
                    checked = settings.enableKitchenDisplay,
                    onCheckedChange = { applyAndSave(settings.copy(enableKitchenDisplay = it)) },
                    testTag = "toggle_kitchen_display",
                )
                HorizontalDivider(color = Slate100)

                // سفري
                FeatureToggleItem(
                    title = "تفعيل الطلبات السفري (تيك أواي)",
                    description = "إظهار نوع الطلب سفري في نقطة البيع",
                    icon = Icons.Default.Restaurant,
                    iconColor = Emerald600,
                    checked = settings.enableTakeawayOrder,
                    onCheckedChange = { applyAndSave(settings.copy(enableTakeawayOrder = it)) },
                    testTag = "toggle_takeaway_order",
                )
                HorizontalDivider(color = Slate100)

                // دليفري
                FeatureToggleItem(
                    title = "تفعيل طلبات الدليفري (التوصيل)",
                    description = "إظهار نوع الطلب دليفري ورسوم التوصيل في نقطة البيع",
                    icon = Icons.Default.LocalShipping,
                    iconColor = Sky600,
                    checked = settings.enableDeliveryOrder,
                    onCheckedChange = { applyAndSave(settings.copy(enableDeliveryOrder = it)) },
                    testTag = "toggle_delivery_order",
                )
                HorizontalDivider(color = Slate100)

                // ماسح الباركود
                FeatureToggleItem(
                    title = "تفعيل ماسح الباركود السريع",
                    description = "إظهار أيقونة مسح وقراءة الباركود في شريط نقطة البيع",
                    icon = Icons.Default.QrCodeScanner,
                    iconColor = Indigo500,
                    checked = settings.enableBarcodeScanner,
                    onCheckedChange = { applyAndSave(settings.copy(enableBarcodeScanner = it)) },
                    testTag = "toggle_barcode_scanner",
                )
                HorizontalDivider(color = Slate100)

                // المؤثرات الصوتية للباركود والمنتجات
                FeatureToggleItem(
                    title = "تفعيل المؤثرات الصوتية (صوت الباركود والسلة)",
                    description = "تشغيل صوت تنبيه عند قراءة الباركود وإضافة منتج لصفحة المبيعات",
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
                            title = "صوت قراءة الباركود",
                            description = "نغمة عند قراءة باركود بالكاميرا أو القارئ",
                            icon = Icons.Default.QrCodeScanner,
                            iconColor = Violet500,
                            checked = settings.enableBarcodeBeep,
                            onCheckedChange = { applyAndSave(settings.copy(enableBarcodeBeep = it)) },
                            testTag = "toggle_barcode_beep",
                        )
                        FeatureToggleItem(
                            title = "صوت إضافة منتج للسلة",
                            description = "نغمة عند إضافة منتج إلى فاتورة البيع",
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
                                Text("صوت الباركود 🔔", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { SoundHelper.playAddToCartBeep() },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).testTag("test_add_to_cart_sound_btn"),
                            ) {
                                Text("صوت السلة 🛒", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                            }
                        }
                    }
                }
                HorizontalDivider(color = Slate100)

                // السماح بالبيع بالسالب
                FeatureToggleItem(
                    title = "السماح بالبيع في حال نقص المخزون",
                    description = "عدم منع الكاشير من إتمام البيع إذا نفدت كمية المواد الخام مؤقتاً",
                    icon = Icons.Default.Warning,
                    iconColor = Amber600,
                    checked = settings.allowNegativeStock,
                    onCheckedChange = { applyAndSave(settings.copy(allowNegativeStock = it)) },
                    testTag = "toggle_negative_stock",
                )
            }
        }
    }
}
