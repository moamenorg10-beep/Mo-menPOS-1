package com.moamen.pos

import android.Manifest
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.moamen.pos.navigation.AppRoute
import com.moamen.pos.navigation.AppSettingsRoute
import com.moamen.pos.navigation.BackupRestoreRoute
import com.moamen.pos.navigation.CashSafeRoute
import com.moamen.pos.navigation.CustomersRoute
import com.moamen.pos.navigation.DashboardRoute
import com.moamen.pos.navigation.ExpensesRoute
import com.moamen.pos.navigation.InventoryRoute
import com.moamen.pos.navigation.LoginRoute
import com.moamen.pos.navigation.OrdersHistoryRoute
import com.moamen.pos.navigation.PrinterSettingsRoute
import com.moamen.pos.navigation.ProductsRoute
import com.moamen.pos.navigation.PurchasesRoute
import com.moamen.pos.navigation.RecipeBomRoute
import com.moamen.pos.navigation.ReportsRoute
import com.moamen.pos.navigation.ReturnsRoute
import com.moamen.pos.navigation.SalesPosRoute
import com.moamen.pos.navigation.ShiftsRoute
import com.moamen.pos.navigation.SuppliersRoute
import com.moamen.pos.navigation.SyncSettingsRoute
import com.moamen.pos.navigation.UserPermissionsRoute
import com.moamen.pos.navigation.appRouteFromKey
import com.moamen.pos.navigation.navigateTo
import com.moamen.pos.ui.components.activityPartiesViewModel
import com.moamen.pos.ui.screens.ActivationScreen
import com.moamen.pos.ui.screens.BackupRestoreScreen
import com.moamen.pos.ui.screens.CallerIdOverlay
import com.moamen.pos.ui.screens.CashDrawerScreen
import com.moamen.pos.ui.screens.ExpensesScreen
import com.moamen.pos.ui.screens.LoginScreen
import com.moamen.pos.ui.screens.OrdersScreen
import com.moamen.pos.ui.screens.ReceiptDialog
import com.moamen.pos.ui.screens.RecipeEngineScreen
import com.moamen.pos.ui.screens.UserPermissionsScreen
import com.moamen.pos.ui.screens.appsettings.AppSettingsScreen
import com.moamen.pos.ui.screens.customers.CustomersScreen
import com.moamen.pos.ui.screens.dashboard.DashboardScreen
import com.moamen.pos.ui.screens.inventory.InventoryScreen
import com.moamen.pos.ui.screens.pos.PosScreen
import com.moamen.pos.ui.screens.printer.PrinterSettingsScreen
import com.moamen.pos.ui.screens.products.ProductsScreen
import com.moamen.pos.ui.screens.purchases.PurchasesScreen
import com.moamen.pos.ui.screens.reports.ReportsScreen
import com.moamen.pos.ui.screens.returns.ReturnsScreen
import com.moamen.pos.ui.screens.shifts.ShiftManagementScreen
import com.moamen.pos.ui.screens.suppliers.SuppliersScreen
import com.moamen.pos.ui.screens.sync.SyncDestructiveDialog
import com.moamen.pos.ui.screens.sync.SyncSettingsScreen
import com.moamen.pos.ui.screens.sync.SyncStatusBanner
import com.moamen.pos.ui.theme.MyApplicationTheme
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.AutoBackupManager
import com.moamen.pos.util.CallReceiver
import com.moamen.pos.util.LicenseManager
import com.moamen.pos.util.TrialServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private var callReceiver: CallReceiver? = null

    // نفس نسخة الـViewModel التي يستعملها setContent (مخزن النشاط)، لربط دورة حياة النشاط بالسحب الدوري للمزامنة
    private val syncViewModel: SyncBackupViewModel by viewModel()

    override fun onStart() {
        super.onStart()
        syncViewModel.sync.setForeground(true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        syncViewModel.sync.start()
        setContent {
            val posViewModel: PosViewModel = koinViewModel()
            val partiesViewModel = activityPartiesViewModel()
            val appSettings by posViewModel.appSettings.collectAsStateWithLifecycle()
            val receiptText by posViewModel.lastCheckoutReceipt.collectAsStateWithLifecycle()
            val lastOrder by posViewModel.lastCheckoutOrder.collectAsStateWithLifecycle()
            val lastItems by posViewModel.lastCheckoutItems.collectAsStateWithLifecycle()
            val context = LocalContext.current
            var licensed by remember { mutableStateOf(LicenseManager.isActivated(context)) }
            // بلا مفتاح: نزامن الفترة التجريبية مع الخادم. لو الحالة المحفوظة لا تسمح بالدخول نعرض شاشة انتظار أثناء المزامنة
            var syncing by remember { mutableStateOf(!licensed && !LicenseManager.hasToken(context)) }

            LaunchedEffect(Unit) {
                AutoBackupManager.schedule(context)
                AutoBackupManager.triggerOnLaunch(context)
                if (!LicenseManager.hasToken(context)) {
                    withContext(AppDispatchers.io) { TrialServer.sync(context) }
                    licensed = LicenseManager.isActivated(context)
                    syncing = false
                }
                val first = LicenseManager.check(context)
                if (first.result == LicenseManager.Result.TRIAL) {
                    val h = ((first.msLeft ?: 0L) + 3_599_999L) / 3_600_000L
                    val msg = if (h < 24L) "نسخة تجريبية: متبقي $h ساعة" else "نسخة تجريبية: متبقي ${first.daysLeft ?: 0} يوم"
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                // إعادة فحص كل 15 دقيقة: مزامنة مع الخادم (بلا مفتاح) وقفل التطبيق عند انتهاء التجربة
                // (حالة الفاتورة المفتوحة محفوظة في الـ ViewModel فلا تضيع عند ظهور شاشة التفعيل)
                while (true) {
                    delay(15 * 60 * 1000L)
                    if (!LicenseManager.hasToken(context)) {
                        withContext(AppDispatchers.io) { TrialServer.sync(context) }
                    }
                    licensed = LicenseManager.isActivated(context)
                }
            }

            // Request Phone State & Call Log permissions for Caller ID
            val permissionLauncher =
                rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions(),
                ) { /* Handled */ }

            LaunchedEffect(Unit) {
                val toRequest = mutableListOf<String>()
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                    toRequest.add(Manifest.permission.READ_PHONE_STATE)
                }
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
                    toRequest.add(Manifest.permission.READ_CALL_LOG)
                }
                if (toRequest.isNotEmpty()) {
                    permissionLauncher.launch(toRequest.toTypedArray())
                }
            }

            // Bind incoming call receiver to ViewModel
            DisposableEffect(Unit) {
                CallReceiver.onIncomingCallListener = { incomingNumber ->
                    runOnUiThread {
                        partiesViewModel.handleIncomingCall(incomingNumber)
                    }
                }

                val filter =
                    IntentFilter().apply {
                        addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
                        addAction("android.intent.action.PHONE_STATE")
                    }
                callReceiver = CallReceiver()
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        // بث حالة الهاتف يرسله النظام فقط؛ لا حاجة لاستقبال بث من تطبيقات أخرى.
                        registerReceiver(callReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        registerReceiver(callReceiver, filter)
                    }
                } catch (e: SecurityException) {
                    AppLog.w("MainActivity", "receiver operation failed: ${e.javaClass.simpleName}")
                } catch (e: IllegalArgumentException) {
                    AppLog.w("MainActivity", "receiver operation failed: ${e.javaClass.simpleName}")
                }

                onDispose {
                    CallReceiver.onIncomingCallListener = null
                    callReceiver?.let {
                        try {
                            unregisterReceiver(it)
                        } catch (e: IllegalArgumentException) {
                            AppLog.w("MainActivity", "receiver operation failed: ${e.javaClass.simpleName}")
                        } catch (e: SecurityException) {
                            AppLog.w("MainActivity", "receiver operation failed: ${e.javaClass.simpleName}")
                        }
                    }
                }
            }

            MyApplicationTheme(darkTheme = appSettings.isDarkMode) {
                // إلزام التطبيق بالكامل بالاتجاه من اليمين إلى اليسار (RTL) للغة العربية
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (syncing) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.background,
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                androidx.compose.material3.CircularProgressIndicator()
                            }
                        }
                    } else if (!licensed) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.background,
                        ) {
                            ActivationScreen(onActivated = { licensed = true })
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.background,
                        ) {
                            MomenPosApp(viewModel = posViewModel)
                        }

                        // نافذة عرض وطباعة الإيصال الحراري عند إنهاء الفاتورة
                        receiptText?.let { receipt ->
                            val order = lastOrder
                            ReceiptDialog(
                                receiptText = receipt,
                                kitchenText =
                                    order?.let {
                                        runCatching { posViewModel.kitchenPreviewText(it, lastItems) }.getOrNull()
                                    },
                                onPrintReceipt = {
                                    posViewModel.retryLastPrint { _, msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onPrintKitchen =
                                    order?.let { o ->
                                        {
                                            posViewModel.printKitchenTicket(o) { _, msg ->
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                receiptImage = order?.let { o -> suspend { posViewModel.renderReceiptBitmap(o, lastItems) } },
                                onDismiss = { posViewModel.dismissReceipt() },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        syncViewModel.sync.setForeground(false)
        AutoBackupManager.triggerOnExit(applicationContext)
    }
}

@Composable
fun MomenPosApp(viewModel: PosViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val sessionViewModel: SessionViewModel = koinViewModel()
    val currentUser by sessionViewModel.currentUser.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()

    LaunchedEffect(currentUser, backStackEntry?.destination?.route) {
        val isLoginRoute = backStackEntry?.destination?.route == LoginRoute::class.qualifiedName
        if (currentUser == null && backStackEntry != null && !isLoginRoute) {
            navController.navigate(LoginRoute) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    fun navigateWithPermission(route: AppRoute) {
        val user = currentUser
        val allowed =
            when (route) {
                SalesPosRoute -> user?.canAccessPos == true
                InventoryRoute, ProductsRoute -> user?.canAccessInventory == true
                ReportsRoute, OrdersHistoryRoute -> user?.canAccessReports == true
                PurchasesRoute -> user?.canAccessPurchases == true
                ExpensesRoute -> user?.canAccessExpenses == true
                CashSafeRoute -> user?.canAccessCashSafe == true
                ReturnsRoute -> user?.canAccessReturns == true
                RecipeBomRoute -> user?.canAccessRecipes == true
                ShiftsRoute -> user?.canAccessShifts == true
                AppSettingsRoute, PrinterSettingsRoute, BackupRestoreRoute, SyncSettingsRoute -> user?.canAccessSettings == true
                UserPermissionsRoute -> user?.canManageUsers == true
                CustomersRoute, SuppliersRoute -> user?.canAccessPos == true
                else -> user != null
            }
        if (allowed) {
            navController.navigateTo(route)
        } else {
            Toast.makeText(context, "عفواً، لا تملك صلاحية الوصول إلى هذا القسم", Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // لافتة المزامنة: إيقاف مؤقت (مع تصعيد)، جلسة Drive منتهية، ساعة غير مضبوطة. البيع لا يتأثر بأي منها.
        if (currentUser != null) {
            SyncStatusBanner(viewModel = viewModel, modifier = Modifier.statusBarsPadding())
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            NavHost(
                modifier = Modifier.widthIn(max = 1440.dp).fillMaxSize(),
                navController = navController,
                startDestination = LoginRoute,
            ) {
                composable<DashboardRoute> {
                    DashboardScreen(
                        viewModel = viewModel,
                        onNavigate = { routeKey ->
                            val route = appRouteFromKey(routeKey)
                            if (route == LoginRoute) {
                                sessionViewModel.logout()
                                navController.navigate(LoginRoute) {
                                    popUpTo<DashboardRoute> { inclusive = true }
                                    launchSingleTop = true
                                }
                            } else {
                                navigateWithPermission(route)
                            }
                        },
                    )
                }
                composable<SalesPosRoute> {
                    PosScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateToShifts = { navigateWithPermission(ShiftsRoute) },
                    )
                }
                composable<InventoryRoute> {
                    InventoryScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<ProductsRoute> {
                    ProductsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateToInventory = { navigateWithPermission(InventoryRoute) },
                    )
                }
                composable<RecipeBomRoute> {
                    RecipeEngineScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<CustomersRoute> {
                    CustomersScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<SuppliersRoute> {
                    SuppliersScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<OrdersHistoryRoute> {
                    OrdersScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<PurchasesRoute> {
                    PurchasesScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<CashSafeRoute> {
                    CashDrawerScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<ExpensesRoute> {
                    ExpensesScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<ReportsRoute> {
                    // المرحلة 8: حارس الصلاحية على المسار نفسه (طبقة ثانية بعد navigateWithPermission)؛
                    // الصفوف الـ53 وكل التصدير داخل هذه الشاشة، فحارسها يغطيها كلها.
                    if (currentUser?.canAccessReports == true) {
                        ReportsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    } else {
                        LaunchedEffect(Unit) { navController.popBackStack() }
                    }
                }
                composable<ReturnsRoute> {
                    ReturnsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<BackupRestoreRoute> {
                    BackupRestoreScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<PrinterSettingsRoute> {
                    PrinterSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<AppSettingsRoute> {
                    AppSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenSyncSettings = { navigateWithPermission(SyncSettingsRoute) },
                    )
                }
                composable<SyncSettingsRoute> {
                    SyncSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<ShiftsRoute> {
                    ShiftManagementScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<LoginRoute> {
                    LoginScreen(
                        viewModel = viewModel,
                        onLoginSuccess = {
                            navController.navigate(DashboardRoute) {
                                popUpTo<LoginRoute> { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        // login هي الوجهة الابتدائية: popBackStack كانت تترك شاشة فارغة، فنُنهي التطبيق بدلاً من ذلك.
                        onBack = { (context as? android.app.Activity)?.finish() },
                    )
                }
                composable<UserPermissionsRoute> {
                    UserPermissionsScreen(onBack = { navController.popBackStack() })
                }
            }

            // Caller ID overlay for incoming calls on any screen
            if (currentUser != null) {
                CallerIdOverlay(
                    viewModel = viewModel,
                    onOpenPosDelivery = {
                        navigateWithPermission(SalesPosRoute)
                    },
                )
                // «استعادة على أي حال» بتأكيد مزدوج حين مُنعت استعادة أو إعادة تهيئة لوجود عمليات لم تُرفع
                SyncDestructiveDialog()
            }
        }
    }
}
