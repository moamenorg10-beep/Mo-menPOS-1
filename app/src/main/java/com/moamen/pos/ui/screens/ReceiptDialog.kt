package com.moamen.pos.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moamen.pos.R
import com.moamen.pos.ui.components.RECEIPT_PAPER_MAX_WIDTH_DP
import com.moamen.pos.ui.components.applyFullScreenDialogSystemBars
import com.moamen.pos.ui.components.fullScreenDialogContent
import com.moamen.pos.ui.components.fullScreenDialogProperties
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.Share
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.WhatsAppInvoiceSender

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // خيارات/تبعيات بقيم افتراضية، واجهة أو كتلة واحدة متسلسلة
@Composable
fun ReceiptDialog(
    receiptText: String,
    onDismiss: () -> Unit,
    /** نص معاينة بون المطبخ؛ إذا وُجد يظهر مبدّل بين فاتورة العميل وفاتورة المطبخ. */
    kitchenText: String? = null,
    /** طباعة فاتورة العميل فعلياً على الطابعة؛ إذا كانت null يختفي زر الطباعة. */
    onPrintReceipt: (() -> Unit)? = null,
    /** طباعة بون المطبخ فعلياً على الطابعة. */
    onPrintKitchen: (() -> Unit)? = null,
    /** يرسم صورة الفاتورة (نفس اللي بتتطبع) للمعاينة؛ لو null أو رجّع null يظهر النص العادي. */
    receiptImage: (suspend () -> android.graphics.Bitmap?)? = null,
    /** يرسم صورة بون المطبخ (نفس اللي بتتطبع) للمعاينة؛ لو null أو رجّع null يظهر النص العادي. */
    kitchenImage: (suspend () -> android.graphics.Bitmap?)? = null,
    /** رقم العميل المسجل على الفاتورة؛ null يخفي زر واتساب (مشتريات/مرتجعات)، وفارغ يُظهره مع تنبيه عند الضغط. */
    whatsappPhone: String? = null,
) {
    val context = LocalContext.current
    var showKitchen by rememberSaveable { mutableStateOf(false) }
    var logoEnabled by remember { mutableStateOf(PrinterConfigManager.getSettings(context).showLogo) }
    val shownText = if (showKitchen && kitchenText != null) kitchenText else receiptText
    val receiptBitmap by produceState<android.graphics.Bitmap?>(null, receiptText, logoEnabled) {
        value = receiptImage?.let { provider -> runCatching { provider() }.getOrNull() }
    }
    val kitchenBitmap by produceState<android.graphics.Bitmap?>(null, kitchenText) {
        value = kitchenImage?.let { provider -> runCatching { provider() }.getOrNull() }
    }
    val shownBitmap = if (showKitchen && kitchenText != null) kitchenBitmap else receiptBitmap
    val showImage = shownBitmap != null
    val activePrint = if (showKitchen && kitchenText != null) onPrintKitchen else onPrintReceipt

    // نافذة بملء الشاشة: الخلفية تغطي الشاشة كلها (حتى خلف أشرطة النظام)، والمحتوى يبتعد عنها (انظر FullScreenDialogSupport)
    Dialog(
        onDismissRequest = onDismiss,
        properties = fullScreenDialogProperties(),
    ) {
        val view = LocalView.current
        val lightSurface = MaterialTheme.colorScheme.surface.luminance() > MaterialTheme.colorScheme.onSurface.luminance()
        SideEffect { applyFullScreenDialogSystemBars(view, lightSurface) }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .testTag("receipt_dialog"),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.fullScreenDialogContent()) {
                    // ترويسة النافذة
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = stringResource(R.string.receipt_dialog_9),
                                tint = PosPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text =
                                    if (showKitchen && kitchenText != null) {
                                        stringResource(
                                            R.string.receipt_dialog_7,
                                        )
                                    } else {
                                        stringResource(R.string.receipt_dialog_2)
                                    },
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_receipt_button"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                        }
                    }

                    if (kitchenText != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!showKitchen) {
                                Button(onClick = {
                                    showKitchen = false
                                }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = PosPrimary)) {
                                    Text(stringResource(R.string.receipt_dialog_10), fontSize = 13.sp, maxLines = 1)
                                }
                                OutlinedButton(onClick = { showKitchen = true }, modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.receipt_dialog_11), fontSize = 13.sp, maxLines = 1)
                                }
                            } else {
                                OutlinedButton(onClick = { showKitchen = false }, modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.receipt_dialog_10), fontSize = 13.sp, maxLines = 1)
                                }
                                Button(onClick = {
                                    showKitchen = true
                                }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = PosPrimary)) {
                                    Text(stringResource(R.string.receipt_dialog_11), fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    if (!showKitchen) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.receipt_dialog_8),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilterChip(
                                selected = logoEnabled,
                                onClick = {
                                    val newStatus = !logoEnabled
                                    logoEnabled = newStatus
                                    val current = PrinterConfigManager.getSettings(context)
                                    PrinterConfigManager.saveSettings(context, current.copy(showLogo = newStatus))
                                },
                                label = {
                                    Text(
                                        text =
                                            if (logoEnabled) {
                                                stringResource(
                                                    R.string.receipt_dialog_5,
                                                )
                                            } else {
                                                stringResource(R.string.receipt_dialog_6)
                                            },
                                        fontSize = 11.sp,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (logoEnabled) Icons.Default.CheckCircle else Icons.Default.Close,
                                        contentDescription =
                                            if (logoEnabled) {
                                                stringResource(
                                                    R.string.receipt_dialog_3,
                                                )
                                            } else {
                                                stringResource(R.string.receipt_dialog_4)
                                            },
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                                modifier = Modifier.testTag("toggle_receipt_logo_button"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // معاينة الورق الحراري: صورة المستند لو متاحة، وإلا النص
                    if (showImage) {
                        val bmp = shownBitmap
                        if (bmp != null) {
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .align(Alignment.CenterHorizontally)
                                        .widthIn(max = RECEIPT_PAPER_MAX_WIDTH_DP.dp)
                                        .fillMaxWidth()
                                        .background(Color.White, RoundedCornerShape(6.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                        .verticalScroll(rememberScrollState()),
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = stringResource(R.string.common_15),
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        BoxWithConstraints(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .align(Alignment.CenterHorizontally)
                                    .widthIn(max = RECEIPT_PAPER_MAX_WIDTH_DP.dp)
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                    .padding(12.dp)
                                    .verticalScroll(rememberScrollState()),
                        ) {
                            val longestLine = shownText.lines().maxOfOrNull { it.length } ?: 1
                            val fitFontSize = (maxWidth.value / (longestLine.coerceAtLeast(1) * 0.62f)).coerceIn(8f, 12f)
                            Text(
                                text = shownText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = fitFontSize.sp,
                                lineHeight = (fitFontSize * 1.4f).sp,
                                softWrap = false,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // أزرار المشاركة والطباعة
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val sendIntent: Intent =
                                    Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, shownText)
                                        type = "text/plain"
                                    }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة الإيصال"))
                            },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("share_receipt_button"),
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = stringResource(R.string.common_share),
                                modifier = Modifier.height(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.common_share), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        if (whatsappPhone != null && !showKitchen) {
                            val noPhoneMsg = stringResource(R.string.receipt_dialog_whatsapp_no_phone)
                            val failedMsg = stringResource(R.string.receipt_dialog_whatsapp_failed)
                            OutlinedButton(
                                onClick = {
                                    when (WhatsAppInvoiceSender.open(context, whatsappPhone, receiptText)) {
                                        WhatsAppInvoiceSender.Result.OPENED -> {
                                            Unit
                                        }

                                        WhatsAppInvoiceSender.Result.INVALID_PHONE -> {
                                            Toast.makeText(context, noPhoneMsg, Toast.LENGTH_LONG).show()
                                        }

                                        WhatsAppInvoiceSender.Result.FAILED -> {
                                            Toast.makeText(context, failedMsg, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("whatsapp_receipt_button"),
                            ) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = stringResource(R.string.receipt_dialog_whatsapp),
                                    modifier = Modifier.height(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.receipt_dialog_whatsapp),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (activePrint != null) {
                            Button(
                                onClick = { activePrint() },
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                modifier =
                                    Modifier
                                        .weight(1.3f)
                                        .height(44.dp)
                                        .testTag("print_esc_pos_button"),
                            ) {
                                Icon(
                                    Icons.Default.Print,
                                    contentDescription = stringResource(R.string.receipt_dialog_1),
                                    modifier = Modifier.height(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.receipt_dialog_1),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
