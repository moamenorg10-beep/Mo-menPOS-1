package com.moamen.pos.ui.screens.barcode

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.moamen.pos.R
import com.moamen.pos.util.AppLog

/**
 * شاشة ماسح الباركود وQR المطورة بالكامل.
 * تحترم تماماً أزرار التنقل السفلية والإيماءات بمسافة أمان محسوبة بدقة،
 * وتوفر إطار رؤية بحجم مثالي متناسق مع الشاشة مع إمكانية التبديل بين أحجام الباركود وQR.
 */
// نقرأ ارتفاع شريط التنقل كاحتياط للأجهزة التي لا تُرجع inset صحيحاً لنافذة Dialog.
@SuppressLint("InternalInsetResource", "DiscouragedApi")
// نقطة Compose واحدة تحفظ دورة حياة الماسح والأذونات والـ insets معاً.
@Suppress("FunctionNaming", "LongMethod", "CyclomaticComplexMethod")
@Composable
fun BarcodeScannerModal(
    onDismiss: () -> Unit,
    onBarcodeScanned: (String, (Boolean, String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val density = LocalDensity.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var showManualInputSheet by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { isGranted ->
            hasCameraPermission = isGranted
            if (!isGranted) {
                Toast.makeText(context, context.getString(R.string.barcode_permission_denied_toast), Toast.LENGTH_SHORT).show()
                showManualInputSheet = true
            }
        }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // استخراج أبعاد أزرار التنقل وشريط الحالة عبر كل الوسائل المتاحة لضمان احترام تام للشاشة
    val statusBarsTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeDrawingBottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val systemBarsBottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

    val activityNavInset =
        remember(context, resources) {
            try {
                val activity = context as? Activity
                val rootInsets = activity?.window?.decorView?.let { ViewCompat.getRootWindowInsets(it) }
                val nav = rootInsets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
                val gestures = rootInsets?.getInsets(WindowInsetsCompat.Type.systemGestures())?.bottom ?: 0
                val maxPx = maxOf(nav, gestures)
                if (maxPx > 0) (maxPx / resources.displayMetrics.density).dp else 0.dp
            } catch (e: IllegalArgumentException) {
                AppLog.w("BarcodeScanner", "insets lookup failed: ${e.javaClass.simpleName}")
                0.dp
            } catch (e: IllegalStateException) {
                AppLog.w("BarcodeScanner", "insets lookup failed: ${e.javaClass.simpleName}")
                0.dp
            }
        }

    val resourceNavBarHeight =
        remember(resources) {
            try {
                val resourceId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
                if (resourceId > 0) {
                    val px = resources.getDimensionPixelSize(resourceId)
                    (px / resources.displayMetrics.density).dp
                } else {
                    48.dp
                }
            } catch (e: IllegalArgumentException) {
                AppLog.w("BarcodeScanner", "insets lookup failed: ${e.javaClass.simpleName}")
                48.dp
            } catch (e: IllegalStateException) {
                AppLog.w("BarcodeScanner", "insets lookup failed: ${e.javaClass.simpleName}")
                48.dp
            }
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false, // منع احتساب الحواف المزدوج الذي يسبب تمدد النافذة خارج الشاشة
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
    ) {
        val view = LocalView.current
        var dynamicNavInsetDp by remember { mutableStateOf(0.dp) }

        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window != null) {
                window.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                )
                WindowCompat.setDecorFitsSystemWindows(window, false)
                @Suppress("DEPRECATION") // ألوان Window legacy مطلوبة لضبط شفافية نافذة Dialog قبل API 35
                run {
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        window.isNavigationBarContrastEnforced = false
                        window.isStatusBarContrastEnforced = false
                    }
                }
            }
            val listener =
                View.OnApplyWindowInsetsListener { _, insets ->
                    val compat = WindowInsetsCompat.toWindowInsetsCompat(insets, view)
                    val navInsets = compat.getInsets(WindowInsetsCompat.Type.navigationBars())
                    val gestureInsets = compat.getInsets(WindowInsetsCompat.Type.systemGestures())
                    val maxBottom = maxOf(navInsets.bottom, gestureInsets.bottom)
                    dynamicNavInsetDp = with(density) { maxBottom.toDp() }
                    insets
                }
            view.setOnApplyWindowInsetsListener(listener)
            view.requestApplyInsets()
            onDispose {
                view.setOnApplyWindowInsetsListener(null)
            }
        }

        // حساب الهامش السفلي الآمن الإجباري ليظل شريط التحكم مرتفعاً دائماً فوق أزرار التنقل والإيماءات
        val bottomSafeMargin =
            remember(
                navBarsBottom,
                safeDrawingBottom,
                systemBarsBottom,
                activityNavInset,
                resourceNavBarHeight,
                dynamicNavInsetDp,
            ) {
                val detected =
                    maxOf(
                        navBarsBottom,
                        safeDrawingBottom,
                        systemBarsBottom,
                        activityNavInset,
                        resourceNavBarHeight,
                        dynamicNavInsetDp,
                    )
                // هامش أمان قاعدي (على الأقل 48dp لأزرار التنقل) + 28dp مسافة راحة إضافية تمنع أي تداخل
                maxOf(detected, 48.dp) + 28.dp
            }

        val topSafeMargin =
            remember(statusBarsTop) {
                maxOf(statusBarsTop, 24.dp) + 12.dp
            }

        BackHandler {
            if (showManualInputSheet) {
                showManualInputSheet = false
            } else {
                onDismiss()
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .testTag("full_screen_barcode_scanner"),
            ) {
                if (hasCameraPermission) {
                    FullScreenCameraScanner(
                        onBarcodeDetected = { scannedCode, onResult ->
                            onBarcodeScanned(scannedCode, onResult)
                        },
                        onDismiss = onDismiss,
                        onOpenManualInput = { showManualInputSheet = true },
                        topSafeMargin = topSafeMargin,
                        bottomSafeMargin = bottomSafeMargin,
                    )
                } else {
                    CameraPermissionDeniedFullScreen(
                        onRequestPermission = {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onOpenManualInput = {
                            showManualInputSheet = true
                        },
                        onDismiss = onDismiss,
                        topSafeMargin = topSafeMargin,
                        bottomSafeMargin = bottomSafeMargin,
                    )
                }

                // نافذة الإدخال اليدوي المنبثقة من الأسفل مع احترام كامل لأزرار التنقل ولوحة المفاتيح
                AnimatedVisibility(
                    visible = showManualInputSheet,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    ManualBarcodeInputSheet(
                        onBarcodeScanned = onBarcodeScanned,
                        onClose = { showManualInputSheet = false },
                        bottomSafeMargin = bottomSafeMargin,
                    )
                }
            }
        }
    }
}
