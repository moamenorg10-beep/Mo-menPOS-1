package com.moamen.pos.sync

import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.DeviceInfo
import com.moamen.pos.sync.SyncManager.Companion.MAX_FLUSH_PASSES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.util.UUID

/** وسيط ثلاث قياسات لفرق الساعة عن Drive. 0 إن لم يعد أي رد وقت الخادم. */
internal suspend fun SyncManager.measureClockOffset(): Long {
    repeat(3) {
        val start = System.currentTimeMillis()
        val res = transport.listFiles(prefix = SyncJoinService.STORE_FILE_NAME, pageSize = 1, pageToken = null)
        val end = System.currentTimeMillis()
        res.serverTimeMs?.let { clock.recordSample(end - start, it, end) }
    }
    return clock.getMedianOffset() ?: 0L
}

internal suspend fun <T> SyncManager.guardedDestructiveLocked(
    acceptUnsentLoss: Boolean,
    actorUserId: Long?,
    reason: String,
    reset: IdentityReset,
    block: suspend () -> T,
): GuardedResult<T> {
    val info = dao.getDeviceInfo()
    val mode = SyncSwitchPolicy.modeOf(info?.storeId.orEmpty(), info?.syncEnabled == true)

    if (mode != SyncMode.UNLINKED && info != null) {
        var unsent = unsentNow()
        if (unsent > 0 && SyncSwitchPolicy.mayFlushBeforeDestructiveChange(mode)) {
            // الدورة الواحدة ترفع حتى سقف من الدفعات، فنكرر ما دام التقدم مستمراً (بعد إيقاف طويل يكبر الطابور)
            val preflight = RestorePreflight(coordinatorFor(info.storeId, info.deviceId), sqlite)
            var passes = 0
            while (unsent > 0 && passes < MAX_FLUSH_PASSES) {
                val before = unsent
                unsent =
                    try {
                        preflight.flushAndCountUnsent()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: IOException) {
                        unsentNow()
                    } catch (_: android.database.sqlite.SQLiteException) {
                        unsentNow()
                    }
                passes++
                if (unsent >= before) break
            }
        }
        when (val gate = SyncSwitchPolicy.destructiveGate(mode, unsent, acceptUnsentLoss)) {
            is RestoreGate.Blocked -> {
                return GuardedResult.Blocked(gate.unsentOperations)
            }

            is RestoreGate.ProceedWithLoss -> {
                audit(
                    AuditAction.SYNC_UNSENT_LOSS_CONFIRMED,
                    actorUserId,
                    "$reason: أكّد المدير المتابعة وفيها ${gate.unsentOperations} عملية لم تُرفع",
                )
            }

            RestoreGate.Allowed -> {
                Unit
            }
        }
    }

    val capturing = mode != SyncMode.UNLINKED
    if (capturing) setApplyingRemote(1)
    val value =
        try {
            block()
        } finally {
            // قد يكون صف device_info نفسه مُسح (إعادة تهيئة المصنع)، فالتحديث بلا أثر عندئذ
            if (capturing) setApplyingRemote(0)
        }

    if (reset == IdentityReset.LEAVE_STORE && mode != SyncMode.UNLINKED) {
        audit(AuditAction.SYNC_LEAVE, actorUserId, reason, before = info?.storeId)
    }
    applyIdentityReset(reset)
    return GuardedResult.Done(value)
}

internal fun SyncManager.applyIdentityReset(reset: IdentityReset) {
    if (reset == IdentityReset.NONE) return

    // يُستدعى والقفل بيدنا ([guardedDestructive])، فلا دورة جارية لتُلغى
    scheduling.cancelAll()
    sqlite.beginTransaction()
    try {
        if (reset == IdentityReset.NEW_DEVICE) {
            sqlite.execSQL(
                "UPDATE device_info SET deviceId = ?, deviceCode = ?, storeId = '', syncEnabled = 0, lastBatchNo = 0, applyingRemote = 0 WHERE id = 1",
                // رمز الفاتورة يعود إلى الافتراضي: الرمز القديم محجوز باسم المعرّف القديم، والاحتفاظ به يحرق حرفاً عند كل استعادة
                arrayOf(UUID.randomUUID().toString(), DeviceInfo.DEFAULT_DEVICE_CODE),
            )
        } else {
            sqlite.execSQL("UPDATE device_info SET storeId = '', syncEnabled = 0, applyingRemote = 0 WHERE id = 1")
        }
        sqlite.execSQL("DELETE FROM sync_queue")
        sqlite.execSQL("DELETE FROM sync_outbox")
        sqlite.execSQL("DELETE FROM sync_peers")
        sqlite.execSQL("DELETE FROM sync_pending")
        sqlite.execSQL("DELETE FROM sync_state")
        sqlite.setTransactionSuccessful()
    } finally {
        sqlite.endTransaction()
    }

    coordinator = null
    coordinatorKey = null
    lastMaintenanceMs = null
    pausedSince.value = null
    runtime.update { SyncManager.Runtime(authTick = it.authTick + 1) }
    if (reset == IdentityReset.FACTORY) auth?.unlink()
}
