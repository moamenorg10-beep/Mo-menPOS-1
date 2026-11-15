package com.moamen.pos.ui.screens.barcode

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moamen.pos.ui.theme.CarbonBlue60
import com.moamen.pos.ui.theme.Sky400
import com.moamen.pos.ui.theme.Sky400Overlay25

/** قناع الرؤية البصرية: أبعاد الإطار المتحركة بحسب النمط، والتعتيم والأقواس والمؤشر وخط الليزر. */
@Composable
fun ScannerViewfinderOverlay(
    targetMode: ScannerTargetMode,
    topSafeMargin: Dp,
    bottomSafeMargin: Dp,
) {
    // أبعاد الإطار بحسب نوع الفحص المختار بتأثير حركي ناعم
    val targetWidthDp =
        when (targetMode) {
            ScannerTargetMode.AUTO -> 260.dp
            ScannerTargetMode.QR_CODE -> 240.dp
            ScannerTargetMode.BARCODE -> 280.dp
        }
    val targetHeightDp =
        when (targetMode) {
            ScannerTargetMode.AUTO -> 220.dp
            ScannerTargetMode.QR_CODE -> 240.dp
            ScannerTargetMode.BARCODE -> 160.dp
        }

    val animatedBoxWidth by animateDpAsState(
        targetValue = targetWidthDp,
        animationSpec = tween(durationMillis = 300),
        label = "box_width",
    )
    val animatedBoxHeight by animateDpAsState(
        targetValue = targetHeightDp,
        animationSpec = tween(durationMillis = 300),
        label = "box_height",
    )

    // حركة خط الليزر الهولوغرافي
    val laserTransition = rememberInfiniteTransition(label = "laser_fullscreen_anim")
    val laserYProgress by laserTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.95f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "laser_y",
    )

    // نبض إطار الرؤية البصري
    val pulseAlpha by laserTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "pulse_alpha",
    )

    // 2. قناع الرؤية البصرية الذكي (Viewfinder Mask + Reticle + Laser Scanner)
    // مركز بدقة متناهية بين الترويسة العلوية والشريط السفلي دون أي تداخل
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // أبعاد منطقة الاستهداف البصري المحددة بـ 90% من عرض الشاشة
        val boxWidth = w * 0.90f
        val boxHeight = animatedBoxHeight.toPx().coerceAtMost(h * 0.50f)
        val left = (w - boxWidth) / 2f

        // تمركز الاستهداف هندسياً في المنطقة المرئية الخالية بين الترويسة العلوية والشريط السفلي
        val topHeaderSpace = (topSafeMargin + 90.dp).toPx()
        val bottomIslandSpace = (bottomSafeMargin + 65.dp).toPx()
        val availableHeight = (h - topHeaderSpace - bottomIslandSpace).coerceAtLeast(boxHeight)
        val top = topHeaderSpace + (availableHeight - boxHeight) / 2f
        val right = left + boxWidth
        val bottom = top + boxHeight

        // أ. تعتيم المنطقة الخارجية (Vignette Mask) لتركيز عين المستخدم والكاميرا على الهدف
        val maskColor = Color.Black.copy(alpha = 0.52f)
        // أعلى
        drawRect(maskColor, topLeft = Offset.Zero, size = Size(w, top))
        // أسفل
        drawRect(maskColor, topLeft = Offset(0f, bottom), size = Size(w, h - bottom))
        // يسار
        drawRect(maskColor, topLeft = Offset(0f, top), size = Size(left, boxHeight))
        // يمين
        drawRect(maskColor, topLeft = Offset(right, top), size = Size(w - right, boxHeight))

        // ب. إطار خفيف متوهج للحدود
        drawRoundRect(
            color = Sky400Overlay25,
            topLeft = Offset(left, top),
            size = Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        // ج. أقواس الزوايا الأربع العصرية (Cyber Viewfinder Brackets)
        val bracketLen = 26.dp.toPx()
        val bracketThickness = 4.dp.toPx()
        val bracketColor = Sky400

        // أعلى اليمين
        drawLine(bracketColor, Offset(right - bracketLen, top), Offset(right, top), bracketThickness)
        drawLine(bracketColor, Offset(right, top), Offset(right, top + bracketLen), bracketThickness)

        // أعلى اليسار
        drawLine(bracketColor, Offset(left, top), Offset(left + bracketLen, top), bracketThickness)
        drawLine(bracketColor, Offset(left, top), Offset(left + bracketLen, top), bracketThickness)

        // أسفل اليمين
        drawLine(bracketColor, Offset(right - bracketLen, bottom), Offset(right, bottom), bracketThickness)
        drawLine(bracketColor, Offset(right, bottom), Offset(right, bottom - bracketLen), bracketThickness)

        // أسفل اليسار
        drawLine(bracketColor, Offset(left, bottom), Offset(left + bracketLen, bottom), bracketThickness)
        drawLine(bracketColor, Offset(left, bottom), Offset(left + bracketLen, bottom), bracketThickness)

        // د. مؤشر تصويب بؤري في مركز المربع (Crosshairs)
        val centerX = left + boxWidth / 2f
        val centerY = top + boxHeight / 2f
        val crosshairLen = 8.dp.toPx()
        val crosshairColor = Color.White.copy(alpha = 0.30f)

        drawLine(crosshairColor, Offset(centerX - crosshairLen, centerY), Offset(centerX + crosshairLen, centerY), 1.5.dp.toPx())
        drawLine(crosshairColor, Offset(centerX, centerY - crosshairLen), Offset(centerX, centerY + crosshairLen), 1.5.dp.toPx())

        // هـ. خط شعاع الليزر الهولوغرافي الانسيابي
        val currentLaserY = top + (boxHeight * laserYProgress)

        // توهج عمودي يسبق الشعاع
        val glowHeight = 40.dp.toPx()
        drawRect(
            brush =
                Brush.verticalGradient(
                    colors =
                        listOf(
                            Sky400.copy(alpha = 0.10f * pulseAlpha),
                            Color.Transparent,
                        ),
                    startY = currentLaserY,
                    endY = (currentLaserY - glowHeight).coerceAtLeast(top),
                ),
            topLeft = Offset(left + 3.dp.toPx(), (currentLaserY - glowHeight).coerceAtLeast(top)),
            size = Size(boxWidth - 6.dp.toPx(), currentLaserY - (currentLaserY - glowHeight).coerceAtLeast(top)),
        )

        // خط الليزر نفسه بتدرج ألوان فائق الإشراق
        drawLine(
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            Color.Transparent,
                            CarbonBlue60.copy(alpha = 0.5f * pulseAlpha),
                            Sky400.copy(alpha = 0.95f * pulseAlpha),
                            Color.White.copy(alpha = pulseAlpha),
                            Sky400.copy(alpha = 0.95f * pulseAlpha),
                            CarbonBlue60.copy(alpha = 0.5f * pulseAlpha),
                            Color.Transparent,
                        ),
                ),
            start = Offset(left + 2.dp.toPx(), currentLaserY),
            end = Offset(right - 2.dp.toPx(), currentLaserY),
            strokeWidth = 3.dp.toPx(),
        )

        // توهج دائري ناعم تحت الليزر
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors = listOf(Sky400.copy(alpha = 0.22f * pulseAlpha), Color.Transparent),
                    center = Offset(centerX, currentLaserY),
                    radius = 65.dp.toPx(),
                ),
            center = Offset(centerX, currentLaserY),
            radius = 65.dp.toPx(),
        )
    }
}
