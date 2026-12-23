package com.moamen.pos.ui.screens.barcode

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.moamen.pos.ui.icons.Keyboard
import com.moamen.pos.ui.icons.Sync
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Sky400
import com.moamen.pos.ui.theme.Slate400
import com.moamen.pos.ui.theme.Slate600Overlay20
import com.moamen.pos.ui.theme.Slate700
import com.moamen.pos.ui.theme.Slate900Overlay94

/** الجزيرة السفلية العائمة للتحكم: المسح المتتالي والإدخال اليدوي. */
@Composable
fun BoxScope.ScannerBottomBar(
    uiState: CameraScannerState,
    bottomSafeMargin: Dp,
    onOpenManualInput: () -> Unit,
) {
    // 5. الجزيرة السفلية العائمة للتحكم (المسح المتتالي + الإدخال اليدوي)
    // ترتفع بهامش أمان مضمون فوق شريط أزرار التنقل السفلية (Back, Home, Recents)
    Column(
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomSafeMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Slate900Overlay94,
            border = BorderStroke(1.dp, Slate600Overlay20),
            shadowElevation = 14.dp,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // مفتاح المسح المتتالي
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { uiState.isContinuousMode = !uiState.isContinuousMode }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        tint = if (uiState.isContinuousMode) Sky400 else Slate400,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.barcode_continuous_scan),
                        color = if (uiState.isContinuousMode) Color.White else Slate400,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = uiState.isContinuousMode,
                        onCheckedChange = { uiState.isContinuousMode = it },
                        colors =
                            SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PosPrimary,
                                uncheckedThumbColor = Slate400,
                                uncheckedTrackColor = Slate700,
                            ),
                        modifier = Modifier.size(width = 38.dp, height = 22.dp),
                    )
                }

                // زر فتح الإدخال اليدوي
                Button(
                    onClick = onOpenManualInput,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = PosPrimary,
                        ),
                    shape = RoundedCornerShape(20.dp),
                    modifier =
                        Modifier
                            .height(42.dp)
                            .testTag("open_manual_barcode_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Keyboard,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.barcode_manual_entry),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
