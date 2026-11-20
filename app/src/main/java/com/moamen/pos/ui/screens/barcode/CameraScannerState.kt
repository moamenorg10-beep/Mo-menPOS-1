package com.moamen.pos.ui.screens.barcode

import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * حالة الماسح الحي: الكاميرا والكشاف والعدسة والمسح المتتالي ونمط الإطار وحالات الكاميرا (provider وpreview وanalysis)،
 * ونتيجة آخر مسح. تُنشأ مرة في FullScreenCameraScanner وتُمرَّر إلى الأجزاء كما هي، فتبقى القراءة والكتابة على الحقول نفسها.
 */
class CameraScannerState {
    var camera by mutableStateOf<Camera?>(null)
    var isTorchEnabled by mutableStateOf(false)
    var lensFacing by mutableIntStateOf(CameraSelector.LENS_FACING_BACK)
    var isContinuousMode by mutableStateOf(true)
    var targetMode by mutableStateOf(ScannerTargetMode.AUTO)

    var cameraProviderRef by mutableStateOf<ProcessCameraProvider?>(null)
    var previewUseCase by mutableStateOf<Preview?>(null)
    var imageAnalysisUseCase by mutableStateOf<ImageAnalysis?>(null)

    var lastScannedBarcode by mutableStateOf<String?>(null)
    var lastScannedTimestamp by mutableLongStateOf(0L)
    var isScanSuccess by mutableStateOf(true)
    var scanStatusMessage by mutableStateOf<String?>(null)
    var showScanSuccessBadge by mutableStateOf(false)
}
