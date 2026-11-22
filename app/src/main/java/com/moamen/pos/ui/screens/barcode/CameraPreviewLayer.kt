package com.moamen.pos.ui.screens.barcode

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.common.InputImage
import com.moamen.pos.R
import java.util.concurrent.ExecutorService

/** معاينة الكاميرا الحية بكامل الشاشة وتحليل الإطارات بـ ML Kit وإبلاغ الباركود المكتشف. */
@OptIn(ExperimentalGetImage::class)
@Composable
fun CameraPreviewLayer(
    uiState: CameraScannerState,
    barcodeScanner: BarcodeScanner,
    cameraExecutor: ExecutorService,
    onBarcodeDetected: (String, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    triggerHaptic: (Boolean) -> Unit,
    rebindCamera: (ProcessCameraProvider, Preview, ImageAnalysis) -> Unit,
) {
    // 1. معاينة الكاميرا الحية الممتدة بكامل الشاشة 100%
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView =
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                uiState.cameraProviderRef = cameraProvider

                val preview =
                    Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                uiState.previewUseCase = preview

                val imageAnalysis =
                    ImageAnalysis
                        .Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                uiState.imageAnalysisUseCase = imageAnalysis

                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val inputImage =
                            InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees,
                            )

                        barcodeScanner
                            .process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                val firstBarcode = barcodes.firstOrNull()?.rawValue
                                if (!firstBarcode.isNullOrBlank()) {
                                    val now = System.currentTimeMillis()
                                    val isDifferent = firstBarcode != uiState.lastScannedBarcode
                                    val isDebounced = (now - uiState.lastScannedTimestamp) > 1600L

                                    if (isDifferent || isDebounced) {
                                        uiState.lastScannedBarcode = firstBarcode
                                        uiState.lastScannedTimestamp = now

                                        previewView.post {
                                            onBarcodeDetected(firstBarcode) { success, msg ->
                                                uiState.isScanSuccess = success
                                                uiState.scanStatusMessage =
                                                    msg.ifBlank {
                                                        if (success) {
                                                            ctx.getString(R.string.barcode_scan_added)
                                                        } else {
                                                            ctx.getString(R.string.barcode_scan_not_in_stock)
                                                        }
                                                    }
                                                uiState.showScanSuccessBadge = true
                                                triggerHaptic(success)

                                                if (success && !uiState.isContinuousMode) {
                                                    onDismiss()
                                                }
                                            }
                                        }
                                    }
                                }
                            }.addOnFailureListener {
                                // ignore frame drops
                            }.addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                rebindCamera(cameraProvider, preview, imageAnalysis)
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
    )
}
