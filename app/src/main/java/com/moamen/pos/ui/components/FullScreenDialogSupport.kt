package com.moamen.pos.ui.components

import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/*
 * أدوات مشتركة لنوافذ معاينة الفاتورة/التقرير التي تُعرض بملء الشاشة.
 *
 * دوال عادية وليست @Composable عمداً: أي دالة Composable جديدة تُضاف إلى detekt-baseline (FunctionNaming)،
 * والمشروع يمنع نمو الـ baseline. تُستعمل هكذا داخل Dialog:
 *
 *   Dialog(onDismissRequest = ..., properties = fullScreenDialogProperties()) {
 *       val view = LocalView.current
 *       val lightSurface = MaterialTheme.colorScheme.surface.luminance() > MaterialTheme.colorScheme.onSurface.luminance()
 *       SideEffect { applyFullScreenDialogSystemBars(view, lightSurface) }
 *       Surface(modifier = Modifier.fillMaxSize()) { Column(Modifier.fullScreenDialogContent()) { ... } }
 *   }
 */

/** أقصى عرض (dp) لورقة الإيصال في المعاينة؛ يمنع تمدد الإيصال وتشوّهه على الشاشات العريضة والتابلت. */
const val RECEIPT_PAPER_MAX_WIDTH_DP = 480

/**
 * خصائص نافذة بملء الشاشة. `decorFitsSystemWindows = false` ضروري: مع القيمة الافتراضية تُحتسب حواف النظام
 * مرتين فتتمدد النافذة خارج الشاشة وتُقصّ أزرارها السفلية (نفس سبب الإعداد في BarcodeScannerModal).
 * بعد ذلك تُطبَّق الحواف مرة واحدة عبر [fullScreenDialogContent].
 */
fun fullScreenDialogProperties(): DialogProperties =
    DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
    )

/** يملأ الشاشة ويُبعد المحتوى عن شريط الحالة وشريط التنقل (مرة واحدة) مع هامش داخلي موحّد. */
fun Modifier.fullScreenDialogContent(): Modifier = fillMaxSize().systemBarsPadding().padding(16.dp)

/**
 * لأن النافذة تمتد خلف شريطي النظام، يجب أن تبقى أيقوناتهما مقروءة فوق خلفية النافذة:
 * خلفية فاتحة => أيقونات داكنة، وخلفية داكنة => أيقونات فاتحة.
 * [view] هو `LocalView.current` من داخل محتوى الـ Dialog (أبوه هو DialogWindowProvider).
 */
fun applyFullScreenDialogSystemBars(
    view: View,
    lightSurface: Boolean,
) {
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = lightSurface
    controller.isAppearanceLightNavigationBars = lightSurface
}
