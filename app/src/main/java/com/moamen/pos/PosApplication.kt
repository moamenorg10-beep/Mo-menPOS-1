package com.moamen.pos

import android.app.Application
import androidx.work.Configuration
import com.moamen.pos.di.AppContainer
import com.moamen.pos.di.appModule
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.CrashHandler
import com.moamen.pos.util.CrashReporter
import com.moamen.pos.util.StrictModeSetup
import com.moamen.pos.util.currentCrashContext
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.logger.Level
import java.io.File

/**
 * نقطة بدء التطبيق: تفعّل السجل المحلي ومعالج الانهيارات (خطة 5) في كل النسخ، وفي debug تُفعِّل StrictMode (خطة 4.5).
 */
class PosApplication :
    Application(),
    Configuration.Provider,
    KoinComponent {
    val container: AppContainer by inject()

    override val workManagerConfiguration: Configuration
        get() =
            Configuration
                .Builder()
                .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.ERROR)
                .build()

    override fun onCreate() {
        super.onCreate()
        AppLog.initialize(File(filesDir, AppLog.LOG_DIR_NAME), BuildConfig.DEBUG)
        CrashHandler.install(CrashReporter(File(filesDir, CrashReporter.CRASH_DIR_NAME), currentCrashContext()))
        stopKoin()
        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.ERROR)
            androidContext(this@PosApplication)
            modules(appModule)
        }
        if (BuildConfig.DEBUG) {
            StrictModeSetup.enable()
        }
    }
}
