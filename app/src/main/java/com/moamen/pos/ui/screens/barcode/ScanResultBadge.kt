package com.moamen.pos.ui.screens.barcode

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Green300
import com.moamen.pos.ui.theme.Green500
import com.moamen.pos.ui.theme.Red300
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Sky400
import com.moamen.pos.ui.theme.Slate700
import com.moamen.pos.ui.theme.Slate800
import com.moamen.pos.ui.theme.Slate900Overlay95

/** شارة نتيجة المسح العائمة في مركز الشاشة. */
@Composable
fun BoxScope.ScanResultBadge(uiState: CameraScannerState) {
    // 4. شارة نتيجة المسح العائمة في المركز بأسلوب بطاقة أنيقة
    AnimatedVisibility(
        visible = uiState.showScanSuccessBadge && uiState.lastScannedBarcode != null,
        enter = scaleIn(initialScale = 0.85f) + fadeIn(),
        exit = scaleOut(targetScale = 0.85f) + fadeOut(),
        modifier =
            Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Slate900Overlay95,
            border = BorderStroke(1.5.dp, if (uiState.isScanSuccess) Green500 else Red500),
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = if (uiState.isScanSuccess) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (uiState.isScanSuccess) Green500 else Red500,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(if (uiState.isScanSuccess) R.string.barcode_badge_success else R.string.barcode_badge_unknown),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Slate800,
                    border = BorderStroke(1.dp, Slate700),
                ) {
                    Text(
                        text = uiState.lastScannedBarcode ?: "",
                        color = Sky400,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.scanStatusMessage ?: "",
                    color = if (uiState.isScanSuccess) Green300 else Red300,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
