package com.moamen.pos.ui.screens.dashboard

import android.content.Context
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.util.AppSettings
import kotlinx.coroutines.CoroutineScope
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardDrawerContent(
    drawerState: DrawerState,
    scope: CoroutineScope,
    viewModel: PosViewModel,
    appSettings: AppSettings,
    currentUser: User?,
    activeShift: Shift?,
    products: List<Product>,
    uiState: DashboardScreenState,
    context: Context,
    onNavigate: (String) -> Unit,
    navigateWithPermission: (String) -> Unit,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalDrawerSheet(
            drawerContainerColor = MaterialTheme.colorScheme.surface,
            modifier =
                Modifier
                    .width(310.dp)
                    .fillMaxHeight(),
        ) {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
            ) {
                DashboardDrawerHeaderItem(
                    settingsViewModel = settingsViewModel,
                    appSettings = appSettings,
                    currentUser = currentUser,
                    drawerState = drawerState,
                    scope = scope,
                    onNavigate = onNavigate,
                    navigateWithPermission = navigateWithPermission,
                )
                DashboardDrawerInvoiceSection(
                    scope = scope,
                    drawerState = drawerState,
                    uiState = uiState,
                    appSettings = appSettings,
                    navigateWithPermission = navigateWithPermission,
                )
                DashboardDrawerOperationsSection(
                    scope = scope,
                    drawerState = drawerState,
                    viewModel = viewModel,
                    appSettings = appSettings,
                    activeShift = activeShift,
                    products = products,
                    navigateWithPermission = navigateWithPermission,
                )
                DashboardDrawerSystemSection(
                    scope = scope,
                    drawerState = drawerState,
                    appSettings = appSettings,
                    uiState = uiState,
                    onNavigate = onNavigate,
                    navigateWithPermission = navigateWithPermission,
                )
                DashboardDrawerBackupSection(
                    scope = scope,
                    drawerState = drawerState,
                    appSettings = appSettings,
                    uiState = uiState,
                    onNavigate = onNavigate,
                    navigateWithPermission = navigateWithPermission,
                    context = context,
                )
            }
        }
    }
}
