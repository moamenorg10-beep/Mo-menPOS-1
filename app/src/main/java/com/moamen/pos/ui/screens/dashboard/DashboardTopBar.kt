package com.moamen.pos.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Shift
import com.moamen.pos.ui.icons.Menu
import com.moamen.pos.ui.icons.Notifications
import com.moamen.pos.ui.icons.NotificationsActive
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.theme.Green400
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Red300
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Rose50
import com.moamen.pos.ui.theme.Yellow500
import com.moamen.pos.util.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardTopBar(
    appSettings: AppSettings,
    activeShift: Shift?,
    totalAlertsCount: Int,
    drawerState: DrawerState,
    scope: CoroutineScope,
    uiState: DashboardScreenState,
    onNavigate: (String) -> Unit,
) {
    TopAppBar(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = appSettings.storeName.ifBlank { stringResource(R.string.dashboard_top_bar_2) },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )

                // بطاقة اسم المستخدم / الكاشير في الهيدر
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier =
                        Modifier
                            .clickable { onNavigate("shifts") }
                            .testTag("header_cashier_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (activeShift != null) Green400 else Yellow500),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = appSettings.currentCashierName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 80.dp),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        navigationIcon = {
            IconButton(
                onClick = {
                    scope.launch {
                        if (drawerState.isClosed) drawerState.open() else drawerState.close()
                    }
                },
                modifier = Modifier.testTag("menu_drawer_button"),
            ) {
                Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.dashboard_top_bar_1), tint = Color.White)
            }
        },
        actions = {
            // زر التنبيهات والإشعارات الذكية في الهيدر
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (totalAlertsCount > 0) Red500.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.18f),
                border =
                    BorderStroke(
                        1.dp,
                        if (totalAlertsCount > 0) Red300.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.35f),
                    ),
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { uiState.showAlertsDialog = true }
                        .padding(horizontal = 4.dp)
                        .testTag("header_alerts_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (totalAlertsCount > 0) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                        contentDescription = stringResource(R.string.dashboard_alerts_dialog_1),
                        tint = if (totalAlertsCount > 0) Rose50 else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    if (totalAlertsCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$totalAlertsCount",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = PosPrimary,
                titleContentColor = Color.White,
            ),
    )
}
