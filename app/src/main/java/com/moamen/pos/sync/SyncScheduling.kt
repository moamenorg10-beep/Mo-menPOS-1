package com.moamen.pos.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * جدولة المزامنة في الخلفية (المرحلة 8). واجهة صغيرة كي يعمل [SyncManager] في الاختبارات بلا WorkManager.
 */
interface SyncScheduling {
    /**
     * يطلب مزامنة بعد هدوء بضع ثوانٍ، بقيد وجود إنترنت. طلب معلّق يمنع تكراره (عمل مفرد)، فتتجمّع التغييرات
     * المتقاربة. إن كان الجهاز بلا إنترنت يبقى الطلب معلّقاً ويُنفَّذ تلقائياً فور عودة الاتصال.
     */
    fun requestSyncSoon()

    /** العمل الدوري في الخلفية (أقل فاصل في أندرويد 15 دقيقة). يغطي التطبيق المغلق. */
    fun startPeriodic()

    /** يلغي كل عمل مجدول، عند التعطيل أو المغادرة أو إعادة التهيئة. */
    fun cancelAll()
}

/** بديل بلا أثر للاختبارات. */
object NoopSyncScheduling : SyncScheduling {
    override fun requestSyncSoon() = Unit

    override fun startPeriodic() = Unit

    override fun cancelAll() = Unit
}

/** تنفيذ WorkManager. العامل نفسه يتحقق من حالة المفتاح، فعمل قديم مجدول لا يُخرج شبكة بعد التعطيل. */
class WorkManagerSyncScheduling(
    private val context: Context,
) : SyncScheduling {
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    private val needsNetwork: Constraints =
        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun requestSyncSoon() {
        val request =
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(needsNetwork)
                .setInitialDelay(SyncSwitchPolicy.CHANGE_DEBOUNCE_MS, TimeUnit.MILLISECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
        // KEEP: طلب معلّق أو جارٍ يكفي، والعامل يعيد الدورة بنفسه إن وصلت تغييرات أثناء عمله
        workManager.enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    override fun startPeriodic() {
        val request =
            PeriodicWorkRequestBuilder<SyncWorker>(
                SyncSwitchPolicy.PERIODIC_INTERVAL_MINUTES,
                TimeUnit.MINUTES,
            ).setConstraints(needsNetwork)
                .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    override fun cancelAll() {
        workManager.cancelUniqueWork(ONE_TIME_WORK_NAME)
        workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    private companion object {
        const val ONE_TIME_WORK_NAME = "momenpos_sync_once"
        const val PERIODIC_WORK_NAME = "momenpos_sync_periodic"
    }
}

/** نتيجة عمل الخلفية كما يفهمها WorkManager. */
enum class WorkerVerdict { DONE, RETRY }

/**
 * عامل المزامنة في الخلفية: يمرّ بـ [SyncManager] الوحيد في العملية، فلا تتداخل دورتان على القاعدة.
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        when (SyncManager.get(applicationContext).runWorkerCycles()) {
            WorkerVerdict.DONE -> Result.success()
            WorkerVerdict.RETRY -> Result.retry()
        }
}
