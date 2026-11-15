package com.moamen.pos

import android.app.Application
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.CrashHandler
import com.moamen.pos.util.CrashReporter
import com.moamen.pos.util.StrictModeSetup
import com.moamen.pos.util.currentCrashContext
import java.io.File

/**
 * نقطة بدء التطبيق: تفعّل السجل المحلي ومعالج الانهيارات (خطة 5) في كل النسخ، وفي debug تُفعِّل StrictMode (خطة 4.5).
 */
class PosApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.initialize(File(filesDir, AppLog.LOG_DIR_NAME), BuildConfig.DEBUG)
        CrashHandler.install(CrashReporter(File(filesDir, CrashReporter.CRASH_DIR_NAME), currentCrashContext()))
        if (BuildConfig.DEBUG) {
            StrictModeSetup.enable()
        }
    }
}
