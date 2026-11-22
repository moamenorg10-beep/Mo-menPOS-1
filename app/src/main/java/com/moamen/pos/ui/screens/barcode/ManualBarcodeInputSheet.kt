package com.moamen.pos.ui.screens.barcode

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Clear
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Keyboard
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.Green500
import com.moamen.pos.ui.theme.Green900
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSecondary
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Red900
import com.moamen.pos.ui.theme.Slate400
import com.moamen.pos.ui.theme.Slate600
import com.moamen.pos.ui.theme.Slate700
import com.moamen.pos.ui.theme.Slate900

/**
 * نافذة الإدخال اليدوي للباركود المنبثقة كـ Bottom Sheet عصري
 * تحترم أزرار التنقل ولوحة المفاتيح
 */
@Composable
fun ManualBarcodeInputSheet(
    onBarcodeScanned: (String, (Boolean, String) -> Unit) -> Unit,
    onClose: () -> Unit,
    bottomSafeMargin: Dp,
) {
    val context = LocalContext.current
    var barcodeInput by rememberSaveable { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccessStatus by rememberSaveable { mutableStateOf(false) }

    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val effectiveBottomMargin = if (imeBottom > 0.dp) imeBottom + 12.dp else bottomSafeMargin

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = Slate900,
        border = BorderStroke(1.dp, Slate700),
        shadowElevation = 24.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = effectiveBottomMargin),
    ) {
        Column(
            modifier =
                Modifier
                    .padding(horizontal = 22.dp, vertical = 18.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // مؤشر السحب (Drag Handle)
            Box(
                modifier =
                    Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Slate600),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // الترويسة
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = PosPrimary.copy(alpha = 0.15f),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Keyboard,
                                contentDescription = null,
                                tint = PosPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.barcode_manual_title),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.barcode_manual_hint),
                            color = Slate400,
                            fontSize = 11.sp,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.size(34.dp),
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.barcode_manual_close),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = barcodeInput,
                onValueChange = { barcodeInput = it },
                label = { Text(stringResource(R.string.barcode_manual_field_label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                placeholder = {
                    Text(
                        stringResource(R.string.barcode_manual_field_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.QrCode, contentDescription = null, tint = PosSecondary)
                },
                trailingIcon = {
                    if (barcodeInput.isNotEmpty()) {
                        IconButton(onClick = { barcodeInput = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.barcode_manual_clear), tint = Slate400)
                        }
                    }
                },
                singleLine = true,
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PosPrimary,
                        unfocusedBorderColor = Slate700,
                        focusedLabelColor = PosPrimary,
                        unfocusedLabelColor = Slate400,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = PosPrimary,
                    ),
                shape = RoundedCornerShape(14.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("manual_barcode_input"),
            )

            if (statusMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSuccessStatus) Green900 else Red900,
                    border = BorderStroke(1.dp, if (isSuccessStatus) Green500 else Red500),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = statusMessage ?: "",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(10.dp),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (barcodeInput.isBlank()) {
                        Toast.makeText(context, context.getString(R.string.barcode_manual_empty_toast), Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onBarcodeScanned(barcodeInput) { success, msg ->
                        isSuccessStatus = success
                        statusMessage = if (success) "✅ $msg" else context.getString(R.string.barcode_manual_not_found, barcodeInput)
                        Toast.makeText(context, statusMessage, Toast.LENGTH_SHORT).show()
                        if (success) {
                            barcodeInput = ""
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_manual_barcode_btn"),
            ) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(R.string.barcode_manual_submit),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
