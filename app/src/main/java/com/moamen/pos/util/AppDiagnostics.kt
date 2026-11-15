package com.moamen.pos.util

import android.content.Context
import android.os.Build
import com.moamen.pos.BuildConfig
import java.io.File

/** رأس الإصدار والجهاز لتقارير الانهيار وملف التشخيص (لا بيانات مستخدم). */
fun currentCrashContext(): CrashContext =
    CrashContext(
        appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        androidSdk = Build.VERSION.SDK_INT,
        deviceModel = Build.MODEL.orEmpty(),
    )

/** مصدّر التشخيص على مجلدي السجل والانهيارات الفعليين داخل `filesDir` (خطة 5). */
fun createDiagnosticsExporter(context: Context): DiagnosticsExporter =
    DiagnosticsExporter(
        logDir = File(context.filesDir, AppLog.LOG_DIR_NAME),
        crashDir = File(context.filesDir, CrashReporter.CRASH_DIR_NAME),
        context = currentCrashContext(),
    )
