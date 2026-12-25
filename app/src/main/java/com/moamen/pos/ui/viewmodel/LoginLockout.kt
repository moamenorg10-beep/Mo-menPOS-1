package com.moamen.pos.ui.viewmodel

import android.content.SharedPreferences
import androidx.core.content.edit
import java.util.concurrent.ConcurrentHashMap

/** عدّاد المحاولات الفاشلة لمفتاح واحد (اسم مستخدم). عدد المحاولات يُحفظ أيضاً فلا يصفّره إعادة فتح التطبيق. */
internal class LoginAttemptState(
    val failures: Int,
    val lockedUntilElapsedMs: Long,
)

/**
 * قفل التخمين: بعد 5 محاولات فاشلة لنفس المفتاح يُقفل 30 ثانية، ويتضاعف القفل حتى 5 دقائق. مشترك بين تسجيل الدخول
 * وتجاوز المدير ([ManagerOverrideOperations])، فلا يصير التجاوز بوابة خلفية لتخمين كلمة مرور المدير. الوقت من
 * `SystemClock.elapsedRealtime` فلا يتأثر بتغيير ساعة الجهاز.
 */
internal object LoginLockout {
    const val MAX_FAILURES = 5
    const val BASE_LOCK_MS = 30_000L
    const val MAX_LOCK_MS = 300_000L
    private const val MS_PER_SECOND = 1000L
    private const val MAX_LOCK_DOUBLINGS = 4

    /** يضبطه [restore]؛ null في الاختبارات فيبقى العدّاد في الذاكرة. */
    private var store: SharedPreferences? = null

    /** يعيد المحاولات المحفوظة عند بدء التطبيق؛ من بلغ الحد يُقفل مدته من جديد (لا تُعتمد ساعة الجهاز). */
    fun restore(
        prefs: SharedPreferences,
        attempts: ConcurrentHashMap<String, LoginAttemptState>,
        nowElapsedMs: Long,
    ) {
        store = prefs
        for ((key, value) in prefs.all) {
            val failures = value as? Int ?: continue
            attempts[key] = stateFor(failures, nowElapsedMs)
        }
    }

    /** بعد دخول ناجح. */
    fun clear(
        attempts: ConcurrentHashMap<String, LoginAttemptState>,
        key: String,
    ) {
        attempts.remove(key)
        store?.edit { remove(key) }
    }

    /** الثواني المتبقية للقفل (0 = غير مقفل). */
    fun secondsLeft(
        attempts: ConcurrentHashMap<String, LoginAttemptState>,
        key: String,
        nowElapsedMs: Long,
    ): Int {
        val state = attempts[key] ?: return 0
        val leftMs = state.lockedUntilElapsedMs - nowElapsedMs
        return if (leftMs > 0L) ((leftMs + MS_PER_SECOND - 1L) / MS_PER_SECOND).toInt() else 0
    }

    fun registerFailure(
        attempts: ConcurrentHashMap<String, LoginAttemptState>,
        key: String,
        nowElapsedMs: Long,
    ) {
        val failures = (attempts[key]?.failures ?: 0) + 1
        attempts[key] = stateFor(failures, nowElapsedMs)
        store?.edit { putInt(key, failures) }
    }

    private fun stateFor(
        failures: Int,
        nowElapsedMs: Long,
    ): LoginAttemptState {
        val lockMs =
            if (failures >= MAX_FAILURES) {
                minOf(BASE_LOCK_MS shl minOf(failures - MAX_FAILURES, MAX_LOCK_DOUBLINGS), MAX_LOCK_MS)
            } else {
                0L
            }
        return LoginAttemptState(failures, if (lockMs > 0L) nowElapsedMs + lockMs else 0L)
    }
}
