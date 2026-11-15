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
import androidx.activity.viewModels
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
import androidx.compose.runtime.collectAsState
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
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
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.AutoBackupManager
import com.moamen.pos.util.CallReceiver
import com.moamen.pos.util.LicenseManager
import com.moamen.pos.util.TrialServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var callReceiver: CallReceiver? = null

    // نفس نسخة الـViewModel التي يستعملها setContent (مخزن النشاط)، لربط دورة حياة النشاط بالسحب الدوري للمزامنة
    private val syncViewModel: PosViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        syncViewModel.sync.setForeground(true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val posViewModel: PosViewModel = viewModel()
            val appSettings by posViewModel.appSettings.collectAsState()
            val receiptText by posViewModel.lastCheckoutReceipt.collectAsState()
            val lastOrder by posViewModel.lastCheckoutOrder.collectAsState()
            val lastItems by posViewModel.lastCheckoutItems.collectAsState()
            val printerSettingsState by posViewModel.printerSettings.collectAsState()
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
                        posViewModel.handleIncomingCall(incomingNumber)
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
    val currentUser by viewModel.currentUser.collectAsState()
    val backStackEntry by navController.currentBackStackEntryAsState()

    LaunchedEffect(currentUser, backStackEntry?.destination?.route) {
        val currentRoute = backStackEntry?.destination?.route
        if (currentUser == null && currentRoute != null && currentRoute != "login") {
            navController.navigate("login") {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    fun navigateWithPermission(route: String) {
        val user = currentUser
        val allowed =
            when (route) {
                "sales_pos" -> user?.canAccessPos == true
                "inventory", "products" -> user?.canAccessInventory == true
                "reports", "orders_history" -> user?.canAccessReports == true
                "purchases" -> user?.canAccessPurchases == true
                "expenses" -> user?.canAccessExpenses == true
                "cash_safe" -> user?.canAccessCashSafe == true
                "returns" -> user?.canAccessReturns == true
                "recipe_bom" -> user?.canAccessRecipes == true
                "shifts" -> user?.canAccessShifts == true
                "app_settings", "printer_settings", "backup_restore", "sync_settings" -> user?.canAccessSettings == true
                "user_permissions" -> user?.canManageUsers == true
                "customers", "suppliers" -> user?.canAccessPos == true
                else -> user != null
            }
        if (allowed) {
            navController.navigate(route)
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
                startDestination = "login",
            ) {
                composable("dashboard") {
                    DashboardScreen(
                        viewModel = viewModel,
                        onNavigate = { route ->
                            if (route == "login") {
                                viewModel.logout()
                                navController.navigate("login") {
                                    popUpTo("dashboard") { inclusive = true }
                                    launchSingleTop = true
                                }
                            } else {
                                navigateWithPermission(route)
                            }
                        },
                    )
                }
                composable("sales_pos") {
                    PosScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateToShifts = { navigateWithPermission("shifts") },
                    )
                }
                composable("inventory") {
                    InventoryScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("products") {
                    ProductsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onNavigateToInventory = { navigateWithPermission("inventory") },
                    )
                }
                composable("recipe_bom") {
                    RecipeEngineScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("customers") {
                    CustomersScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("suppliers") {
                    SuppliersScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("orders_history") {
                    OrdersScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("purchases") {
                    PurchasesScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("cash_safe") {
                    CashDrawerScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("expenses") {
                    ExpensesScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("reports") {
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
                composable("returns") {
                    ReturnsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("backup_restore") {
                    BackupRestoreScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("printer_settings") {
                    PrinterSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("app_settings") {
                    AppSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenSyncSettings = { navigateWithPermission("sync_settings") },
                    )
                }
                composable("sync_settings") {
                    SyncSettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("shifts") {
                    ShiftManagementScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("login") {
                    LoginScreen(
                        viewModel = viewModel,
                        onLoginSuccess = {
                            navController.navigate("dashboard") {
                                popUpTo("login") { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        // login هي الوجهة الابتدائية: popBackStack كانت تترك شاشة فارغة، فنُنهي التطبيق بدلاً من ذلك.
                        onBack = { (context as? android.app.Activity)?.finish() },
                    )
                }
                composable("user_permissions") {
                    UserPermissionsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            // Caller ID overlay for incoming calls on any screen
            if (currentUser != null) {
                CallerIdOverlay(
                    viewModel = viewModel,
                    onOpenPosDelivery = {
                        navigateWithPermission("sales_pos")
                    },
                )
                // «استعادة على أي حال» بتأكيد مزدوج حين مُنعت استعادة أو إعادة تهيئة لوجود عمليات لم تُرفع
                SyncDestructiveDialog(viewModel = viewModel)
            }
        }
    }
}
