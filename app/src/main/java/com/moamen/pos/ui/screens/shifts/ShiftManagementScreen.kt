package com.moamen.pos.ui.screens.shifts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.History
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.icons.SwapHoriz
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftManagementScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val shiftsViewModel: ShiftsViewModel = koinViewModel()
    val ordersViewModel: OrdersViewModel = koinViewModel()
    val sessionViewModel: SessionViewModel = koinViewModel()
    val activeShift by shiftsViewModel.activeShift.collectAsStateWithLifecycle()
    val allShifts by shiftsViewModel.shifts.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeUsers by sessionViewModel.activeUsers.collectAsStateWithLifecycle()
    val allUsers by sessionViewModel.users.collectAsStateWithLifecycle()

    val allOrders by ordersViewModel.orders.collectAsStateWithLifecycle()
    val allExpenses by shiftsViewModel.expenses.collectAsStateWithLifecycle()
    val allCashTransactions by shiftsViewModel.cashTransactions.collectAsStateWithLifecycle()
    val allReturnTransactions by shiftsViewModel.returnTransactions.collectAsStateWithLifecycle()

    // حالة الشاشة: التبويب المختار وظهور الحوارات
    val uiState = remember { ShiftManagementScreenState() }

    val liveStats =
        remember(activeShift, allOrders, allExpenses, allCashTransactions, allReturnTransactions) {
            activeShift?.let { shiftsViewModel.calculateShiftLiveStats(it) }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.shifts_shift_management_screen_1),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.shifts_shift_management_screen_2, appSettings.currentCashierName.toString()),
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("shift_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White,
                        )
                    }
                },
                actions = {
                    // زر تبديل اسم الكاشير السريع
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        modifier =
                            Modifier
                                .padding(horizontal = 8.dp)
                                .clickable { uiState.showSwitchCashierDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.SwapHoriz,
                                contentDescription = stringResource(R.string.shifts_shift_management_screen_4),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.shifts_shift_management_screen_5),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        ) {
            // شريط التبويبات العلوي
            TabRow(
                selectedTabIndex = uiState.selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = PosPrimary,
            ) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { uiState.selectedTab = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.shifts_shift_management_screen_3),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        }
                    },
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { uiState.selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.shifts_shift_management_screen_6),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        }
                    },
                )
            }

            when (uiState.selectedTab) {
                0 -> {
                    // تبويب 1: الوردية الحالية والجرد اللحظي
                    ActiveShiftTabContent(
                        activeShift = activeShift,
                        liveStats = liveStats,
                        appSettings = appSettings,
                        onStartShiftClick = { uiState.showStartShiftDialog = true },
                        onCloseShiftClick = { uiState.showCloseShiftDialog = true },
                        onPrintXReport = {
                            activeShift?.let { shift ->
                                uiState.showReport(shiftsViewModel.generateXReportText(shift), shift, isX = true)
                            }
                        },
                    )
                }

                1 -> {
                    // تبويب 2: سجل الورديات وتقارير Z السابقة
                    PastShiftsTabContent(
                        shifts = allShifts,
                        currencySymbol = appSettings.currencySymbol,
                        onViewZReport = { shift ->
                            shiftsViewModel.loadZReportText(shift) { text ->
                                uiState.showReport(text, shift, isX = false)
                            }
                        },
                        onDeleteShift = { shift ->
                            uiState.shiftToDelete = shift
                        },
                    )
                }
            }
        }
    }

    ShiftManagementDialogsHost(
        viewModel = viewModel,
        uiState = uiState,
        appSettings = appSettings,
        activeShift = activeShift,
        liveStats = liveStats,
        activeUsers = activeUsers,
        allUsers = allUsers,
    )
}
