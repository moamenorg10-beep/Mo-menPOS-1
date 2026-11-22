package com.moamen.pos.ui.screens.barcode

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.moamen.pos.R
import com.moamen.pos.util.AppLog
import java.util.concurrent.Executors

/**
 * الكاميرا الحية مع ML Kit وإطار فحص متناسق بالكامل ومحددات رؤية ذكية
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun FullScreenCameraScanner(
    onBarcodeDetected: (String, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onOpenManualInput: () -> Unit,
    topSafeMargin: Dp,
    bottomSafeMargin: Dp,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // حالة الماسح: الكاميرا والكشاف والعدسة والمسح المتتالي ونمط الإطار ونتيجة آخر مسح
    val uiState = remember { CameraScannerState() }

    // إخفاء شارة النتيجة تلقائياً بعد 2.4 ثانية
    LaunchedEffect(uiState.showScanSuccessBadge, uiState.lastScannedTimestamp) {
        if (uiState.showScanSuccessBadge) {
            kotlinx.coroutines.delay(2400)
            uiState.showScanSuccessBadge = false
        }
    }

    fun triggerHaptic(isSuccess: Boolean = true) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vibrator = vibratorManager?.defaultVibrator
                if (isSuccess) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120), -1))
                }
            } else {
                @Suppress("DEPRECATION") // Vibrator legacy للأجهزة الأقدم من API 31
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION") // overload legacy يحافظ على نمط الاهتزاز نفسه للأجهزة الأقدم
                if (isSuccess) {
                    vibrator?.vibrate(100)
                } else {
                    vibrator?.vibrate(longArrayOf(0, 120, 80, 120), -1)
                }
            }
        } catch (e: SecurityException) {
            AppLog.w("BarcodeScannerModal", "Haptic feedback unavailable: ${e.javaClass.simpleName}")
        } catch (e: IllegalArgumentException) {
            AppLog.w("BarcodeScannerModal", "Haptic feedback unavailable: ${e.javaClass.simpleName}")
        } catch (e: IllegalStateException) {
            AppLog.w("BarcodeScannerModal", "Haptic feedback unavailable: ${e.javaClass.simpleName}")
        }
    }

    val barcodeOptions =
        remember {
            BarcodeScannerOptions
                .Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build()
        }
    val barcodeScanner = remember { BarcodeScanning.getClient(barcodeOptions) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    fun rebindCamera(
        provider: ProcessCameraProvider,
        prev: Preview,
        analysis: ImageAnalysis,
    ) {
        try {
            provider.unbindAll()
            val cameraSelector =
                CameraSelector
                    .Builder()
                    .requireLensFacing(uiState.lensFacing)
                    .build()

            if (provider.hasCamera(cameraSelector)) {
                uiState.camera =
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        prev,
                        analysis,
                    )
                try {
                    uiState.camera?.cameraControl?.enableTorch(uiState.isTorchEnabled)
                } catch (e: IllegalStateException) {
                    AppLog.w("BarcodeScannerModal", "Torch enable after camera bind failed: ${e.javaClass.simpleName}")
                } catch (e: SecurityException) {
                    AppLog.w("BarcodeScannerModal", "Torch enable after camera bind failed: ${e.javaClass.simpleName}")
                }
            } else {
                Toast.makeText(context, context.getString(R.string.barcode_camera_unavailable), Toast.LENGTH_SHORT).show()
            }
        } catch (e: IllegalStateException) {
            AppLog.w("BarcodeScannerModal", "Camera setup failed: ${e.javaClass.simpleName}")
        } catch (e: SecurityException) {
            AppLog.w("BarcodeScannerModal", "Camera setup failed: ${e.javaClass.simpleName}")
        } catch (e: IllegalArgumentException) {
            AppLog.w("BarcodeScannerModal", "Camera setup failed: ${e.javaClass.simpleName}")
        }
    }

    LaunchedEffect(uiState.lensFacing) {
        val provider = uiState.cameraProviderRef
        val prev = uiState.previewUseCase
        val analysis = uiState.imageAnalysisUseCase
        if (provider != null && prev != null && analysis != null) {
            rebindCamera(provider, prev, analysis)
        }
    }

    LaunchedEffect(uiState.isTorchEnabled) {
        try {
            uiState.camera?.cameraControl?.enableTorch(uiState.isTorchEnabled)
        } catch (e: IllegalStateException) {
            AppLog.w("BarcodeScannerModal", "Torch state update failed: ${e.javaClass.simpleName}")
        } catch (e: SecurityException) {
            AppLog.w("BarcodeScannerModal", "Torch state update failed: ${e.javaClass.simpleName}")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                uiState.cameraProviderRef?.unbindAll()
            } catch (e: IllegalStateException) {
                AppLog.w("BarcodeScannerModal", "Camera release failed: ${e.javaClass.simpleName}")
            } catch (e: SecurityException) {
                AppLog.w("BarcodeScannerModal", "Camera release failed: ${e.javaClass.simpleName}")
            }
            barcodeScanner.close()
            cameraExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CameraPreviewLayer(
            uiState = uiState,
            barcodeScanner = barcodeScanner,
            cameraExecutor = cameraExecutor,
            onBarcodeDetected = onBarcodeDetected,
            onDismiss = onDismiss,
            triggerHaptic = { success -> triggerHaptic(success) },
            rebindCamera = { provider, prev, analysis -> rebindCamera(provider, prev, analysis) },
        )

        ScannerViewfinderOverlay(
            targetMode = uiState.targetMode,
            topSafeMargin = topSafeMargin,
            bottomSafeMargin = bottomSafeMargin,
        )

        ScannerTopOverlay(
            uiState = uiState,
            topSafeMargin = topSafeMargin,
            onDismiss = onDismiss,
        )

        ScanResultBadge(uiState = uiState)

        ScannerBottomBar(
            uiState = uiState,
            bottomSafeMargin = bottomSafeMargin,
            onOpenManualInput = onOpenManualInput,
        )
    }
}
