package com.moamen.pos.sync

import com.moamen.pos.sync.SyncManager.Companion.UPLOAD_CONFLICT_ERROR

/** دورات عامل الخلفية: تتكرر (حتى حد صغير) إن وصلت تغييرات أثناء العمل. */
internal suspend fun SyncManager.runWorkerCycles(): WorkerVerdict {
    repeat(SyncSwitchPolicy.MAX_WORKER_CYCLES) {
        when (val outcome = runCycle(SyncTrigger.WORKER)) {
            is CycleOutcome.Skipped -> {
                return when (outcome.reason) {
                    SkipReason.NO_SESSION -> WorkerVerdict.RETRY
                    else -> WorkerVerdict.DONE
                }
            }

            is CycleOutcome.Done -> {
                val error = outcome.result.error
                // تعارض الرفع يحتاج المدير، وإعادة المحاولة لا تحلّه
                if (error != null) return if (error == UPLOAD_CONFLICT_ERROR) WorkerVerdict.DONE else WorkerVerdict.RETRY
                if (unsentNow() == 0) return WorkerVerdict.DONE
            }
        }
    }
    return WorkerVerdict.DONE
}
