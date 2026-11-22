package com.moamen.pos.ui.screens.barcode

import androidx.camera.core.CameraSelector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.FlashOff
import com.moamen.pos.ui.icons.FlashOn
import com.moamen.pos.ui.icons.FlipCameraAndroid
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.Sync
import com.moamen.pos.ui.theme.Amber200
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Green500
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Sky400Overlay20
import com.moamen.pos.ui.theme.Slate200
import com.moamen.pos.ui.theme.Slate400
import com.moamen.pos.ui.theme.Slate600Overlay20
import com.moamen.pos.ui.theme.Slate900Overlay40
import com.moamen.pos.ui.theme.Slate900Overlay60
import com.moamen.pos.ui.theme.Slate900Overlay70
import com.moamen.pos.ui.theme.Slate900Overlay80
import com.moamen.pos.ui.theme.WhiteOverlay10
import com.moamen.pos.ui.theme.WhiteOverlay20

/** الترويسة العلوية للماسح: الأزرار، ومبدل نمط الفحص، ونص الإرشاد. */
@Composable
fun BoxScope.ScannerTopOverlay(
    uiState: CameraScannerState,
    topSafeMargin: Dp,
    onDismiss: () -> Unit,
) {
    // 3. الشريط والترويسة العلوية المنظمة مع مراعاة كاملة لشريط الحالة والقطع العلوي (Notch)
    Column(
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = topSafeMargin, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ScannerTopButtonsRow(uiState = uiState, onDismiss = onDismiss)

        ScannerTargetModeSwitcher(uiState = uiState)

        ScannerHintChip(uiState = uiState)
    }
}

@Composable
private fun ScannerTopButtonsRow(
    uiState: CameraScannerState,
    onDismiss: () -> Unit,
) {
    // شريط الأزرار: الرجوع + الحالة + الكشاف + تبديل الكاميرا
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // زر إغلاق / رجوع
        Surface(
            shape = CircleShape,
            color = Slate900Overlay60,
            border = BorderStroke(1.dp, WhiteOverlay20),
            modifier = Modifier.size(44.dp),
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_fullscreen_scanner_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.barcode_back),
                    tint = Color.White,
                )
            }
        }

        // شارة حالة الماسح الذكي
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Slate900Overlay80,
            border = BorderStroke(1.dp, Sky400Overlay20),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(9.dp)
                            .background(Green500, CircleShape),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.barcode_smart_active),
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // أزرار الكشاف والتبديل
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // زر الكشاف
            Surface(
                shape = CircleShape,
                color = if (uiState.isTorchEnabled) Amber500.copy(alpha = 0.90f) else Slate900Overlay60,
                border = BorderStroke(1.dp, if (uiState.isTorchEnabled) Amber200 else WhiteOverlay20),
                modifier = Modifier.size(44.dp),
            ) {
                IconButton(
                    onClick = {
                        uiState.isTorchEnabled = !uiState.isTorchEnabled
                        uiState.camera?.cameraControl?.enableTorch(uiState.isTorchEnabled)
                    },
                    modifier = Modifier.testTag("toggle_torch_btn"),
                ) {
                    Icon(
                        imageVector = if (uiState.isTorchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = stringResource(R.string.barcode_torch),
                        tint = if (uiState.isTorchEnabled) Color.Black else Color.White,
                    )
                }
            }

            // زر قلب الكاميرا
            Surface(
                shape = CircleShape,
                color = Slate900Overlay60,
                border = BorderStroke(1.dp, WhiteOverlay20),
                modifier = Modifier.size(44.dp),
            ) {
                IconButton(
                    onClick = {
                        uiState.lensFacing =
                            if (uiState.lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                    },
                    modifier = Modifier.testTag("flip_camera_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.FlipCameraAndroid,
                        contentDescription = stringResource(R.string.barcode_switch_camera),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerTargetModeSwitcher(uiState: CameraScannerState) {
    // مبدل نمط الفحص وحجم الإطار (شامل تلقائي / رمز QR مربع / باركود سلع عريض)
    Row(
        modifier =
            Modifier
                .background(Slate900Overlay70, RoundedCornerShape(24.dp))
                .border(1.dp, Slate600Overlay20, RoundedCornerShape(24.dp))
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScannerTargetMode.values().forEach { mode ->
            val isSelected = uiState.targetMode == mode
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) PosPrimary else Color.Transparent,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { uiState.targetMode = mode },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector =
                            when (mode) {
                                ScannerTargetMode.AUTO -> Icons.Default.QrCodeScanner
                                ScannerTargetMode.QR_CODE -> Icons.Default.QrCode
                                ScannerTargetMode.BARCODE -> Icons.Default.Sync
                            },
                        contentDescription = null,
                        tint = if (isSelected) Color.White else Slate400,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(mode.titleRes),
                        color = if (isSelected) Color.White else Slate400,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerHintChip(uiState: CameraScannerState) {
    // نص إرشادي ديناميكي خفيف
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Slate900Overlay40,
        border = BorderStroke(1.dp, WhiteOverlay10),
    ) {
        Text(
            text = stringResource(uiState.targetMode.hintRes),
            color = Slate200,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
        )
    }
}
