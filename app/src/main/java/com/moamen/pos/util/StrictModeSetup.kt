package com.moamen.pos.util

import android.os.StrictMode

/**
 * كشف العمل الثقيل على الخيط الرئيسي في نسخة debug (خطة 4.5).
 *
 * يسجّل StrictMode في logcat (وسم `StrictMode`) كل قراءة/كتابة قرص أو اتصال شبكة على الخيط الرئيسي، وكل تسريب
 * لـ `Closable` أو مؤشر SQLite أو Activity. العقوبة `penaltyLog` فقط: لا يُغلق التطبيق ولا يتغير سلوكه.
 * يُستدعى من [com.moamen.pos.PosApplication] تحت `BuildConfig.DEBUG`، فلا يعمل في نسخة الإنتاج.
 */
object StrictModeSetup {
    fun enable() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy
                .Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy
                .Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
    }
}
