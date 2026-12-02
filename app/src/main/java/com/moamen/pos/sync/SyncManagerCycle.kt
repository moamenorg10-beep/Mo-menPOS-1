package com.moamen.pos.sync

import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.sync.SyncManager.Companion.LAST_CYCLE_KEY
import com.moamen.pos.sync.SyncManager.Companion.STALE_PENDING_MS
import com.moamen.pos.util.AppDispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

internal suspend fun SyncManager.runCycleInternal(trigger: SyncTrigger): CycleOutcome =
    withContext(AppDispatchers.io) {
        if (!cycleLock.tryLock()) {
            rerunRequested = true
            if (trigger == SyncTrigger.RESUMED || trigger == SyncTrigger.JOINED) rerunTrigger = trigger
            return@withContext CycleOutcome.Skipped(SkipReason.IN_PROGRESS)
        }
        cycleJob = currentCoroutineContext()[Job]
        try {
            var outcome: CycleOutcome
            var repeats = 0
            do {
                rerunRequested = false
                val next = if (repeats == 0) trigger else (rerunTrigger ?: SyncTrigger.CHANGE)
                rerunTrigger = null
                outcome = runCycleLocked(next)
                repeats++
            } while (rerunRequested && outcome is CycleOutcome.Done && repeats < 2)
            outcome
        } finally {
            cycleJob = null
            cycleLock.unlock()
        }
    }

internal suspend fun SyncManager.runCycleLocked(trigger: SyncTrigger): CycleOutcome {
    val info = dao.ensureDeviceInfo()
    val mode = SyncSwitchPolicy.modeOf(info.storeId, info.syncEnabled)
    if (!SyncSwitchPolicy.allowsNetwork(mode)) return CycleOutcome.Skipped(SkipReason.NOT_ENABLED)
    if (!planAllowsSync()) return CycleOutcome.Skipped(SkipReason.PLAN_EXCLUDED)

    if (auth != null) {
        if (auth.needsRelink()) return CycleOutcome.Skipped(SkipReason.NEEDS_RELINK)
        if (auth.accessTokenOrNull() == null) {
            markAuthChanged()
            return CycleOutcome.Skipped(if (auth.needsRelink()) SkipReason.NEEDS_RELINK else SkipReason.NO_SESSION)
        }
    }

    runtime.update { it.copy(running = true) }
    try {
        val coord = coordinatorFor(info.storeId, info.deviceId)
        var result = coord.performSyncCycle()
        var rebuilt = false

        // قاعدة الفجوة: دفعات ينقصها الجهاز حُذفت بالتنظيف ⇒ إعادة تهيئة من أحدث لقطة (تُدمج ولا تمسح)
        val gapSuspected = result.alerts.any { it.type == SyncAlertType.MISSING_BATCH }
        if (result.error == null && (gapSuspected || trigger == SyncTrigger.RESUMED || trigger == SyncTrigger.JOINED)) {
            rebuilt = rebuildIfGapped(info.storeId, info.deviceId, coord)
            if (rebuilt) result = mergeAfterRebuild(result, coord.pullRemoteChanges())
        }

        persistClockOffset(result.clockOffsetMs)

        var maintenance: MaintenanceReport? = null
        if (result.error == null && SyncSwitchPolicy.isMaintenanceDue(lastMaintenanceMs, nowMs())) {
            lastMaintenanceMs = nowMs()
            maintenance =
                try {
                    SyncMaintenance(db, transport, nowMs).runMaintenance(info.storeId, info.deviceId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: java.io.IOException) {
                    null // الصيانة ليست حرجة؛ تُعاد في فحص لاحق
                } catch (_: android.database.sqlite.SQLiteException) {
                    null // الصيانة ليست حرجة؛ تُعاد في فحص لاحق
                } catch (_: org.json.JSONException) {
                    null // الصيانة ليست حرجة؛ تُعاد في فحص لاحق
                } catch (_: SecurityException) {
                    null // الصيانة ليست حرجة؛ تُعاد في فحص لاحق
                }
        }

        if (result.pulledBatches > 0) {
            audit(
                AuditAction.SYNC_APPLY,
                actorUserId = null,
                details = "طُبّقت ${result.pulledBatches} دفعة (${result.rowsPulled} صف) من أجهزة أخرى",
            )
        }

        val alerts = result.alerts + stalePendingAlerts()
        if (result.error == null) writeMarker(LAST_CYCLE_KEY, nowMs())
        runtime.update {
            it.copy(
                lastError = result.error,
                alerts = alerts,
                lastSyncAt = if (result.error == null) nowMs() else it.lastSyncAt,
                clockOffsetMs = result.clockOffsetMs ?: it.clockOffsetMs,
            )
        }
        return CycleOutcome.Done(result.copy(alerts = alerts), maintenance)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // هذه حدود دورة المزامنة؛ تعرض الواجهة أخطاء النقل وDB غير المتوقعة بدل إسقاط عامل المزامنة.
        val message = e.message ?: e.javaClass.simpleName
        runtime.update { it.copy(lastError = message) }
        return CycleOutcome.Done(SyncResult(0, 0, 0, 0, null, error = message), null)
    } finally {
        runtime.update { it.copy(running = false) }
    }
}

/** منسق واحد لكل (متجر، جهاز)، فتبقى قفلة الدورة واحدة (انظر ملاحظة [SyncCoordinator]). */
internal fun SyncManager.coordinatorFor(
    storeId: String,
    deviceId: String,
): SyncCoordinator {
    val key = Pair(storeId, deviceId)
    val existing = coordinator
    if (existing != null && coordinatorKey == key) return existing
    return SyncCoordinator(sqlite, engine, transport, clock, storeId, deviceId, nowMs).also {
        coordinator = it
        coordinatorKey = key
    }
}

internal fun SyncManager.mergeAfterRebuild(
    first: SyncResult,
    extra: PullReport,
): SyncResult =
    first.copy(
        pulledBatches = first.pulledBatches + extra.batches,
        rowsPulled = first.rowsPulled + extra.rows,
        error = first.error ?: extra.error,
        alerts = first.alerts.filter { it.type != SyncAlertType.MISSING_BATCH } + extra.alerts,
    )

/**
 * قاعدة الفجوة الفعلية («تنظيف Drive»): إن كانت `lastBatchApplied` لجهاز مرسل أقل من (أقدم دفعة باقية له − 1)
 * فدفعاته الناقصة حُذفت ولا يلحق بها الجهاز، فيُدمج أحدث لقطة. الرفع أولاً يسبق ذلك.
 */
internal suspend fun SyncManager.rebuildIfGapped(
    storeId: String,
    deviceId: String,
    coord: SyncCoordinator,
): Boolean {
    val oldestByPeer = HashMap<String, Long>()
    for (file in transport.listAllFiles("log_")) {
        val (peer, batchNo) = SyncCoordinator.parseBatchFileName(file.name) ?: continue
        if (peer == deviceId) continue
        val current = oldestByPeer[peer]
        if (current == null || batchNo < current) oldestByPeer[peer] = batchNo
    }
    if (oldestByPeer.isEmpty()) return false

    val applied = appliedPointers()
    val mustRebuild =
        oldestByPeer.any { (peer, oldest) ->
            SnapshotPolicy.mustRebuildFromSnapshot(applied[peer] ?: 0L, oldest)
        }
    if (!mustRebuild) return false

    coord.pushLocalChangesLocked()
    val ok = SyncJoinService(db, transport, appVersionCode, nowMs = nowMs).rebuildFromNewestSnapshot(storeId)
    if (ok) {
        audit(
            AuditAction.SYNC_REBUILD,
            actorUserId = null,
            details = "أُعيدت تهيئة هذا الجهاز من أحدث لقطة لأن دفعات ينقصه حُذفت من Drive",
        )
    }
    return ok
}

internal fun SyncManager.appliedPointers(): Map<String, Long> =
    sqlite.query("SELECT deviceId, lastBatchApplied FROM sync_peers").use { cursor ->
        val map = HashMap<String, Long>()
        while (cursor.moveToNext()) map[cursor.getString(0)] = cursor.getLong(1)
        map
    }

/**
 * مشغّل `hlc` يقرأ `clockOffsetMs` من `device_info`، فبدون حفظ القياس يبقى الجهاز على إزاحة الانضمام
 * الأولى مهما تغيرت ساعته. يُحفظ الوسيط بعد كل دورة، ولا يتراجع `hlc` لأن المشغّل يأخذ الأكبر.
 */
internal fun SyncManager.persistClockOffset(offsetMs: Long?) {
    if (offsetMs == null) return
    sqlite.execSQL(
        "UPDATE device_info SET clockOffsetMs = ? WHERE id = 1 AND COALESCE(clockOffsetMs, 0) != ?",
        arrayOf(offsetMs, offsetMs),
    )
}

internal fun SyncManager.stalePendingAlerts(): List<SyncAlert> {
    val cutoff = nowMs() - STALE_PENDING_MS
    val count =
        scalarLong(
            "SELECT COUNT(*) FROM sync_pending WHERE receivedAt < ?",
            arrayOf(cutoff),
        ).toInt()
    if (count == 0) return emptyList()
    return listOf(
        SyncAlert(
            SyncAlertType.PENDING_STALE,
            deviceId = "",
            batchNo = null,
            message = "$count صفاً وصل من جهاز آخر ينتظر أباه منذ أكثر من 7 أيام",
        ),
    )
}
