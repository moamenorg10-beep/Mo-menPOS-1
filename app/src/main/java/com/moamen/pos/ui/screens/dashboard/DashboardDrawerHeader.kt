package com.moamen.pos.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.icons.DarkMode
import com.moamen.pos.ui.icons.LightMode
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.theme.CarbonYellow30
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.ImageStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.DashboardDrawerHeaderItem(
    settingsViewModel: SettingsViewModel,
    appSettings: AppSettings,
    currentUser: User?,
    drawerState: DrawerState,
    scope: CoroutineScope,
    onNavigate: (String) -> Unit,
    navigateWithPermission: (String) -> Unit,
) {
    // 1. MPOS Header with PosPrimary Blue & Dark/Light Mode Toggle
    item {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(PosPrimary)
                    .padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Logo + Titles
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.2f),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.4f)),
                        modifier = Modifier.size(width = 38.dp, height = 38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val resolvedLogo = ImageStorage.resolveImagePath(LocalContext.current, appSettings.storeLogoUri, "store_logo")
                            if (resolvedLogo.isNotBlank()) {
                                AsyncImage(
                                    model = resolvedLogo,
                                    contentDescription = stringResource(R.string.dashboard_drawer_header_6),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    Icons.Default.Storefront,
                                    contentDescription = stringResource(R.string.login_screen_1),
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = "Mo'menPOS",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "micro point of sales",
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Dark/Light Mode Toggle Button in Drawer Header
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.22f),
                    border =
                        BorderStroke(
                            1.dp,
                            Color.White.copy(alpha = 0.45f),
                        ),
                    modifier =
                        Modifier
                            .clickable { settingsViewModel.toggleDarkMode() }
                            .testTag("drawer_theme_toggle_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (appSettings.isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription =
                                if (appSettings.isDarkMode) {
                                    stringResource(
                                        R.string.dashboard_drawer_header_4,
                                    )
                                } else {
                                    stringResource(R.string.dashboard_drawer_header_3)
                                },
                            tint = if (appSettings.isDarkMode) CarbonYellow30 else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text =
                                if (appSettings.isDarkMode) {
                                    stringResource(
                                        R.string.dashboard_drawer_header_5,
                                    )
                                } else {
                                    stringResource(R.string.dashboard_drawer_header_1)
                                },
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Sub-bar for Current User / Cashier & Quick Switch
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = currentUser?.displayName ?: appSettings.currentCashierName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.dashboard_drawer_header_2),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .clickable {
                                    scope.launch { drawerState.close() }
                                    onNavigate("login")
                                }.padding(4.dp),
                    )
                    Text(
                        text = stringResource(R.string.user_card_components_1),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier =
                            Modifier
                                .clickable {
                                    scope.launch { drawerState.close() }
                                    navigateWithPermission("user_permissions")
                                }.padding(4.dp),
                    )
                }
            }
        }
    }
}
