package com.moamen.pos.sync

import android.content.Context
import android.os.Build
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.DeviceInfo
import com.moamen.pos.data.model.Shift
import com.moamen.pos.util.AppDispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/**
 * مدير المزامنة على الجهاز (المرحلة 8): يجمع الجلسة والمنسق والانضمام والصيانة خلف واجهة واحدة،
 * ويطبّق قواعد مفتاح التفعيل والتعطيل. نسخة واحدة في العملية ([get])، فيمر بها التطبيق وعامل الخلفية
 * معاً ولا تتداخل دورتان على القاعدة نفسها.
 *
 * **قواعد ثابتة:**
 * - لا طلب شبكة إلا في حالة [SyncMode.ENABLED].
 * - التقاط التغييرات لا يتوقف بالتعطيل (شرط المشغّلات هو `storeId` لا `syncEnabled`).
 * - البيع لا ينتظر المزامنة ولا يتأثر بفشلها.
 *
 * @param auth حساب Drive. null في الاختبارات (يُفترض أن النقل لا يحتاج رمزاً).
 */
class SyncManager(
    private val db: AppDatabase,
    private val auth: DriveAuthManager?,
    private val appVersionCode: Int,
    private val transportFactory: (ClockOffsetCalculator) -> SyncTransport,
    private val scheduling: SyncScheduling = NoopSyncScheduling,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + AppDispatchers.default),
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private data class Runtime(
        val running: Boolean = false,
        val lastError: String? = null,
        val alerts: List<SyncAlert> = emptyList(),
        val lastSyncAt: Long? = null,
        val clockOffsetMs: Long? = null,
        val authTick: Int = 0,
    )

    private val sqlite
        get() = db.openHelper.writableDatabase

    private val dao
        get() = db.posDao()

    private val clock = ClockOffsetCalculator()
    private val transport: SyncTransport by lazy { transportFactory(clock) }
    private val engine: SyncMergeEngine by lazy { SyncMergeEngine(db) }

    private var coordinator: SyncCoordinator? = null
    private var coordinatorKey: Pair<String, String>? = null

    private val cycleLock = Mutex()

    @Volatile
    private var rerunRequested = false

    /** محفِّز مهم (استئناف أو انضمام) وصل أثناء دورة جارية؛ تكرّره الدورة الجارية بدل أن يضيع. */
    @Volatile
    private var rerunTrigger: SyncTrigger? = null

    @Volatile
    private var cycleJob: Job? = null

    @Volatile
    private var lastMaintenanceMs: Long? = null

    private val runtime = MutableStateFlow(Runtime())
    private val pausedSince = MutableStateFlow<Long?>(null)

    /** حساب Drive للواجهة (اختيار الحساب والموافقة). null في الاختبارات. */
    val authManager: DriveAuthManager?
        get() = auth

    /** ورديات الأجهزة الأخرى المفتوحة عندنا، لإجراء المدير «إغلاق وردية جهاز ضائع». */
    val remoteOpenShifts: Flow<List<Shift>>
        get() = dao.observeRemoteOpenShifts()

    /** حالة هذا الجهاز الآن (تُنشئ صف `device_info` إن لم يوجد). */
    suspend fun currentMode(): SyncMode =
        withContext(AppDispatchers.io) {
            val info = dao.ensureDeviceInfo()
            SyncSwitchPolicy.modeOf(info.storeId, info.syncEnabled)
        }

    /** طلب مزامنة بعد هدوء بضع ثوانٍ بقيد وجود إنترنت (WorkManager). */
    fun requestSyncSoon() = scheduling.requestSyncSoon()

    /** يضمن وجود العمل الدوري في الخلفية (آمن للتكرار: عمل مفرد). */
    fun startPeriodic() = scheduling.startPeriodic()

    val state: StateFlow<SyncUiState> =
        combine(
            dao.observeSyncIdentity(),
            dao.observeUnsentOperations(),
            dao.observePeers(),
            runtime,
            pausedSince,
        ) { identity, unsent, peers, rt, paused ->
            val storeId = identity?.storeId.orEmpty()
            SyncUiState(
                mode = SyncSwitchPolicy.modeOf(storeId, identity?.syncEnabled == true),
                storeId = storeId,
                linkedEmail = auth?.linkedEmail(),
                linkedLabel = auth?.linkedLabel(),
                needsRelink = auth?.needsRelink() == true,
                unsentOperations = unsent,
                running = rt.running,
                lastSyncAt = rt.lastSyncAt,
                lastError = rt.lastError,
                alerts = rt.alerts,
                peers = peers,
                pausedSinceMs = paused,
                clockOffsetMs = rt.clockOffsetMs,
            )
        }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), SyncUiState())

    init {
        scope.launch(AppDispatchers.io) {
            try {
                val paused = readMarker(PAUSED_AT_KEY)
                val lastCycle = readMarker(LAST_CYCLE_KEY)
                val offset =
                    sqlite.query("SELECT clockOffsetMs FROM device_info WHERE id = 1").use {
                        if (it.moveToFirst()) it.getLong(0) else null
                    }
                pausedSince.value = paused
                runtime.update { it.copy(lastSyncAt = lastCycle, clockOffsetMs = offset?.takeIf { v -> v != 0L }) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: android.database.sqlite.SQLiteException) {
                // الحالة الأولية للواجهة فقط؛ تُحدَّث بعد أول دورة
            } catch (_: IllegalStateException) {
                // الحالة الأولية للواجهة فقط؛ تُحدَّث بعد أول دورة
            }
        }
    }

    // ================================================================ الدورة

    /**
     * دورة مزامنة كاملة (رفع ثم سحب) إن كان الجهاز في حالة التفعيل. تعيد [CycleOutcome.Skipped] بلا أي
     * طلب شبكة في غيرها. دورتان متزامنتان: الثانية تعود فوراً وتطلب من الأولى تكرار نفسها مرة واحدة.
     */
    suspend fun runCycle(trigger: SyncTrigger): CycleOutcome =
        try {
            runCycleInternal(trigger)
        } catch (e: CancellationException) {
            // إلغاء دورتنا الجارية (تعطيل المفتاح، مغادرة...) لا يجوز أن يقتل حلقة المستدعي (السحب الدوري).
            // أما إن أُلغي المستدعي نفسه فنعيد الاستثناء كما هو.
            currentCoroutineContext().ensureActive()
            CycleOutcome.Skipped(SkipReason.NOT_ENABLED)
        }

    private suspend fun runCycleInternal(trigger: SyncTrigger): CycleOutcome =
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

    /** دورات عامل الخلفية: تتكرر (حتى حد صغير) إن وصلت تغييرات أثناء العمل. */
    suspend fun runWorkerCycles(): WorkerVerdict {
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

    private suspend fun runCycleLocked(trigger: SyncTrigger): CycleOutcome {
        val info = dao.ensureDeviceInfo()
        val mode = SyncSwitchPolicy.modeOf(info.storeId, info.syncEnabled)
        if (!SyncSwitchPolicy.allowsNetwork(mode)) return CycleOutcome.Skipped(SkipReason.NOT_ENABLED)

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
            return CycleOutcome.Done(result.copy(alerts = alerts), rebuilt, maintenance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // هذه حدود دورة المزامنة؛ تعرض الواجهة أخطاء النقل وDB غير المتوقعة بدل إسقاط عامل المزامنة.
            val message = e.message ?: e.javaClass.simpleName
            runtime.update { it.copy(lastError = message) }
            return CycleOutcome.Done(SyncResult(0, 0, 0, 0, null, error = message), false, null)
        } finally {
            runtime.update { it.copy(running = false) }
        }
    }

    /** منسق واحد لكل (متجر، جهاز)، فتبقى قفلة الدورة واحدة (انظر ملاحظة [SyncCoordinator]). */
    private fun coordinatorFor(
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

    private fun mergeAfterRebuild(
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
    private suspend fun rebuildIfGapped(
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

    private fun appliedPointers(): Map<String, Long> =
        sqlite.query("SELECT deviceId, lastBatchApplied FROM sync_peers").use { cursor ->
            val map = HashMap<String, Long>()
            while (cursor.moveToNext()) map[cursor.getString(0)] = cursor.getLong(1)
            map
        }

    /**
     * مشغّل `hlc` يقرأ `clockOffsetMs` من `device_info`، فبدون حفظ القياس يبقى الجهاز على إزاحة الانضمام
     * الأولى مهما تغيرت ساعته. يُحفظ الوسيط بعد كل دورة، ولا يتراجع `hlc` لأن المشغّل يأخذ الأكبر.
     */
    private fun persistClockOffset(offsetMs: Long?) {
        if (offsetMs == null) return
        sqlite.execSQL(
            "UPDATE device_info SET clockOffsetMs = ? WHERE id = 1 AND COALESCE(clockOffsetMs, 0) != ?",
            arrayOf(offsetMs, offsetMs),
        )
    }

    private fun stalePendingAlerts(): List<SyncAlert> {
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

    // ================================================================ المفتاح

    /**
     * تشغيل المفتاح أو إطفاؤه. لا يتحقق من صلاحية المستخدم (تفرضها طبقة الـViewModel)، ولا يشغّل دورة:
     * المستدعي يطلبها بعد [ToggleResult.Enabled] ([runCycle] بـ[SyncTrigger.RESUMED]).
     */
    suspend fun setEnabled(
        enabled: Boolean,
        actorUserId: Long?,
    ): ToggleResult =
        withContext(AppDispatchers.io) {
            val info = dao.ensureDeviceInfo()
            val mode = SyncSwitchPolicy.modeOf(info.storeId, info.syncEnabled)

            if (!enabled) {
                if (mode != SyncMode.ENABLED) return@withContext ToggleResult.AlreadyInState
                // الدفعة الجارية تُقطع عند حد آمن (التطبيق والرفع متكافئان و`sync_outbox` يبقى كما هو)
                sqlite.execSQL("UPDATE device_info SET syncEnabled = 0 WHERE id = 1")
                cycleJob?.cancel()
                scheduling.cancelAll()
                val pausedAt = nowMs()
                writeMarker(PAUSED_AT_KEY, pausedAt)
                pausedSince.value = pausedAt
                audit(AuditAction.SYNC_DISABLE, actorUserId, "تعطيل المزامنة على هذا الجهاز (إيقاف مؤقت)")
                return@withContext ToggleResult.Disabled
            }

            val email = if (auth == null) TEST_ACCOUNT else auth.linkedEmail()
            val needsRelink = auth?.needsRelink() == true
            when (val step = SyncSwitchPolicy.enableStep(mode, email, needsRelink)) {
                EnableStep.ALREADY_ENABLED -> {
                    return@withContext ToggleResult.AlreadyInState
                }

                EnableStep.NEEDS_JOIN, EnableStep.NEEDS_LINK, EnableStep.NEEDS_RELINK -> {
                    return@withContext ToggleResult.NeedsStep(step)
                }

                EnableStep.PROCEED -> {
                    Unit
                }
            }

            // التحقق من الجلسة ورقم الصيغة في store.json قبل أن يبدأ أي شيء
            try {
                if (auth != null && auth.accessTokenOrNull() == null) {
                    markAuthChanged()
                    return@withContext ToggleResult.NeedsStep(
                        if (auth.needsRelink()) EnableStep.NEEDS_RELINK else EnableStep.NEEDS_LINK,
                    )
                }
                val join = SyncJoinService(db, transport, appVersionCode, nowMs = nowMs)
                when (val peek = join.peekStore()) {
                    StorePeek.NoStore -> {
                        // store.json حُذف من Drive بينما الجهاز عضو: يعيد الإنشاء من لقطة الجهاز نفسه
                        when (val out = join.joinOrCreate(measureClockOffset())) {
                            is JoinOutcome.Ready -> {
                                Unit
                            }

                            is JoinOutcome.Refused -> {
                                return@withContext ToggleResult.StoreRefused(out.compatibility)
                            }

                            JoinOutcome.SnapshotNotYetVisible -> {
                                return@withContext ToggleResult.Failed("لقطة المتجر لم تظهر بعد على Drive. أعد المحاولة بعد قليل.")
                            }

                            is JoinOutcome.AlreadyInAnotherStore -> {
                                return@withContext ToggleResult.Failed("هذا الجهاز مرتبط بمتجر آخر غير الموجود على الحساب المختار.")
                            }
                        }
                    }

                    is StorePeek.Exists -> {
                        if (peek.compatibility !is StoreCompatibility.Compatible) {
                            return@withContext ToggleResult.StoreRefused(peek.compatibility)
                        }
                        if (peek.store.storeId != info.storeId) {
                            return@withContext ToggleResult.Failed(
                                "الحساب المختار يحوي متجراً مختلفاً عن متجر هذا الجهاز. اختر حساب المتجر نفسه.",
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                return@withContext ToggleResult.Failed(driveUnreachableMessage(e))
            } catch (e: android.database.sqlite.SQLiteException) {
                return@withContext ToggleResult.Failed(enableFailedMessage(e))
            } catch (e: SecurityException) {
                return@withContext ToggleResult.Failed(enableFailedMessage(e))
            } catch (e: IllegalStateException) {
                return@withContext ToggleResult.Failed(enableFailedMessage(e))
            } catch (e: IllegalArgumentException) {
                return@withContext ToggleResult.Failed(enableFailedMessage(e))
            }

            sqlite.execSQL("UPDATE device_info SET syncEnabled = 1 WHERE id = 1")
            deleteMarker(PAUSED_AT_KEY)
            pausedSince.value = null
            audit(AuditAction.SYNC_ENABLE, actorUserId, "تفعيل المزامنة على هذا الجهاز")
            scheduling.startPeriodic()
            scheduling.requestSyncSoon()
            ToggleResult.Enabled
        }

    // ================================================================ الانضمام

    /** قراءة فقط: ما على Drive الآن، لشاشة التأكيد قبل الانضمام أو الإنشاء. */
    suspend fun peekStore(): Result<StorePeek> =
        withContext(AppDispatchers.io) {
            try {
                Result.success(SyncJoinService(db, transport, appVersionCode, nowMs = nowMs).peekStore())
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Result.failure(e)
            } catch (e: android.database.sqlite.SQLiteException) {
                Result.failure(e)
            } catch (e: org.json.JSONException) {
                Result.failure(e)
            } catch (e: SecurityException) {
                Result.failure(e)
            } catch (e: IllegalArgumentException) {
                Result.failure(e)
            } catch (e: IllegalStateException) {
                Result.failure(e)
            }
        }

    /**
     * ينضم إلى المتجر الموجود على الحساب أو ينشئ متجراً (لا يُستدعى للإنشاء إلا بعد تأكيد المدير «أول جهاز»).
     * يتطلب إنترنت مرة واحدة. يقيس إزاحة الساعة أولاً لتُطبَّق على `hlc` المحلي قبل اللقطة الأولى.
     */
    @Suppress("CyclomaticComplexMethod") // ينسّق نتائج الانضمام المختلفة مع الحفظ والتدقيق وجدولة المزامنة
    suspend fun joinOrCreate(actorUserId: Long?): JoinResult =
        withContext(AppDispatchers.io) {
            try {
                if (auth != null && auth.accessTokenOrNull() == null) {
                    markAuthChanged()
                    return@withContext JoinResult.Failed("لا توجد جلسة Drive صالحة. اربط الحساب من جديد.")
                }
                val offset = measureClockOffset()
                val join = SyncJoinService(db, transport, appVersionCode, nowMs = nowMs)
                when (val outcome = join.joinOrCreate(offset)) {
                    is JoinOutcome.Ready -> {
                        deleteMarker(PAUSED_AT_KEY)
                        pausedSince.value = null
                        persistClockOffset(clock.getMedianOffset())
                        audit(
                            AuditAction.SYNC_JOIN,
                            actorUserId,
                            if (outcome.createdStore) {
                                "إنشاء متجر جديد على Drive ورمز الجهاز ${outcome.deviceCode}"
                            } else {
                                "انضمام إلى متجر موجود ورمز الجهاز ${outcome.deviceCode}"
                            },
                            after = outcome.storeId,
                        )
                        scheduling.startPeriodic()
                        scheduling.requestSyncSoon()
                        JoinResult.Joined(outcome.storeId, outcome.deviceCode, outcome.createdStore)
                    }

                    is JoinOutcome.Refused -> {
                        JoinResult.Refused(outcome.compatibility)
                    }

                    JoinOutcome.SnapshotNotYetVisible -> {
                        JoinResult.SnapshotNotYetVisible
                    }

                    is JoinOutcome.AlreadyInAnotherStore -> {
                        JoinResult.AlreadyInAnotherStore(outcome.localStoreId)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                JoinResult.Failed(driveUnreachableMessage(e))
            } catch (e: android.database.sqlite.SQLiteException) {
                JoinResult.Failed(joinFailedMessage(e))
            } catch (e: org.json.JSONException) {
                JoinResult.Failed(joinFailedMessage(e))
            } catch (e: SecurityException) {
                JoinResult.Failed(joinFailedMessage(e))
            } catch (e: IllegalArgumentException) {
                JoinResult.Failed(joinFailedMessage(e))
            } catch (e: IllegalStateException) {
                JoinResult.Failed(joinFailedMessage(e))
            }
        }

    /** وسيط ثلاث قياسات لفرق الساعة عن Drive. 0 إن لم يعد أي رد وقت الخادم. */
    private suspend fun measureClockOffset(): Long {
        repeat(3) {
            val start = System.currentTimeMillis()
            val res = transport.listFiles(prefix = SyncJoinService.STORE_FILE_NAME, pageSize = 1, pageToken = null)
            val end = System.currentTimeMillis()
            res.serverTimeMs?.let { clock.recordSample(end - start, it, end) }
        }
        return clock.getMedianOffset() ?: 0L
    }

    // ================================================================ العمليات المدمّرة

    /**
     * ينفّذ [block] (استعادة نسخة، إعادة تهيئة، مغادرة) بعد شرط «ارفع أولاً» (المرحلة 8، «النسخ الاحتياطي والاستعادة»):
     *
     * 1. جهاز مرتبط وفيه عمليات لم تُرفع: يُحاول رفعها (في حالة التفعيل فقط)، فإن بقي شيء تُمنع العملية
     *    ([GuardedResult.Blocked]) إلا بتأكيد المدير مرتين ([acceptUnsentLoss]) فتُسجَّل في التدقيق.
     * 2. أثناء [block] يتوقف التقاط التغييرات، فلا يُلتقط مسح الاستعادة كحذف ينتشر على بقية المتجر.
     * 3. بعد نجاحه تُطبَّق [reset] على هوية المزامنة. إن فشل [block] لا تتغير الهوية.
     */
    suspend fun <T> guardedDestructive(
        acceptUnsentLoss: Boolean,
        actorUserId: Long?,
        reason: String,
        reset: IdentityReset,
        block: suspend () -> T,
    ): GuardedResult<T> =
        withContext(AppDispatchers.io) {
            // لا دورة مزامنة أثناء العملية كلها: دورة تطبّق دفعة واردة تعيد `applyingRemote` إلى 0 فيُلتقط باقي المسح
            // كحذوف تنتشر على المتجر، ودورة جارية قد تكتب في جداول المزامنة بعد تصفيرها. القفل غير متداخل، فكل ما
            // بعده (ومنه تصفير الهوية) يجري داخله.
            cycleLock.lock()
            try {
                guardedDestructiveLocked(acceptUnsentLoss, actorUserId, reason, reset, block)
            } finally {
                cycleLock.unlock()
            }
        }

    private suspend fun <T> guardedDestructiveLocked(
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

    /** مغادرة المتجر: يبقى `deviceId`، ويُمسح الطابور ومؤشرات الأجهزة وربط المتجر. البيانات المحلية تبقى. */
    suspend fun leaveStore(
        actorUserId: Long?,
        acceptUnsentLoss: Boolean,
    ): GuardedResult<Unit> = guardedDestructive(acceptUnsentLoss, actorUserId, "مغادرة المتجر", IdentityReset.LEAVE_STORE) { }

    private fun applyIdentityReset(reset: IdentityReset) {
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
        runtime.update { Runtime(authTick = it.authTick + 1) }
        if (reset == IdentityReset.FACTORY) auth?.unlink()
    }

    // ================================================================ ورديات الأجهزة الأخرى

    /**
     * إجراء المدير: إغلاق وردية جهاز ضائع أو غائب (`REMOTE_OPEN` فقط). الإغلاق نهائي، وتُسجَّل في التدقيق.
     * لا تحقق صلاحية هنا (تفرضها طبقة الـViewModel).
     */
    suspend fun closeRemoteShift(
        shiftId: Long,
        actorUserId: Long?,
    ): Boolean =
        withContext(AppDispatchers.io) {
            val uuid =
                sqlite.query("SELECT uuid FROM shifts WHERE id = ?", arrayOf(shiftId)).use {
                    if (it.moveToFirst()) it.getString(0) else null
                } ?: return@withContext false

            val closed = engine.closeRemoteShiftByManager(sqlite, uuid)
            if (closed) {
                try {
                    dao.logAudit(
                        action = AuditAction.SHIFT_CLOSE,
                        entityType = AuditEntity.SHIFT,
                        entityId = shiftId,
                        userId = actorUserId,
                        details = "أُغلقت بواسطة المدير: وردية جهاز آخر (غائب أو ضائع)",
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: android.database.sqlite.SQLiteException) {
                    // سجل التدقيق لا يُفشل الإغلاق
                }
            }
            closed
        }

    // ================================================================ مساعدات

    /** العمليات التي لم تُرفع: ما في الطابور (لم يُجمَّع) زائداً صفوف `sync_outbox` المعلّقة. */
    fun unsentNow(): Int =
        SyncSwitchPolicy.unsentOperations(
            scalarLong("SELECT COUNT(*) FROM sync_queue").toInt(),
            scalarLong("SELECT COALESCE(SUM(rowCount), 0) FROM sync_outbox WHERE status = 'PENDING'").toInt(),
        )

    /** يُحدِّث حالة الواجهة بعد تغيّر الحساب المربوط (ربط، إعادة ربط، فك). */
    fun markAuthChanged() {
        runtime.update { it.copy(authTick = it.authTick + 1) }
    }

    private fun setApplyingRemote(flag: Int) {
        sqlite.execSQL("UPDATE device_info SET applyingRemote = ? WHERE id = 1", arrayOf(flag))
    }

    private suspend fun audit(
        action: String,
        actorUserId: Long?,
        details: String,
        before: String? = null,
        after: String? = null,
    ) {
        try {
            dao.logAudit(
                action = action,
                entityType = AuditEntity.SYNC,
                entityId = null,
                userId = actorUserId,
                before = before,
                after = after,
                details = details,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: android.database.sqlite.SQLiteException) {
            // التدقيق لا يُفشل المزامنة ولا المفتاح
        } catch (_: IllegalStateException) {
            // التدقيق لا يُفشل المزامنة ولا المفتاح
        }
    }

    private fun scalarLong(
        sql: String,
        args: Array<Any?> = emptyArray(),
    ): Long = sqlite.query(sql, args).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    /** علامات بسيطة في `sync_state` (جدول الحالة الموجود): قيمة واحدة في `lastSyncedAt`. */
    private fun readMarker(key: String): Long? =
        sqlite.query("SELECT lastSyncedAt FROM sync_state WHERE tableName = ?", arrayOf(key)).use {
            if (it.moveToFirst()) it.getLong(0) else null
        }

    private fun writeMarker(
        key: String,
        value: Long,
    ) {
        sqlite.execSQL(
            "INSERT OR REPLACE INTO sync_state (tableName, lastSyncedAt, lastAttemptAt, lastError) VALUES (?, ?, ?, NULL)",
            arrayOf<Any>(key, value, value),
        )
    }

    private fun deleteMarker(key: String) {
        sqlite.execSQL("DELETE FROM sync_state WHERE tableName = ?", arrayOf(key))
    }

    companion object {
        private const val PAUSED_AT_KEY = "__sync_paused_at"
        private const val LAST_CYCLE_KEY = "__last_cycle"
        private const val UPLOAD_CONFLICT_ERROR = "UPLOAD_CONFLICT"
        private const val TEST_ACCOUNT = "local-test-account"
        private const val MAX_FLUSH_PASSES = 20
        private const val STALE_PENDING_MS = 7L * 24 * 60 * 60 * 1000

        @Volatile
        private var instance: SyncManager? = null

        /** المدير الوحيد في العملية. يُنشأ عند أول طلب (التطبيق أو عامل الخلفية). */
        fun get(context: Context): SyncManager {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }
        }

        private fun create(app: Context): SyncManager {
            val db = checkNotNull((app as? com.moamen.pos.PosApplication)?.container) { "SyncManager requires PosApplication." }.database
            // المزامنة عبر مجلد Drive المختار (SAF) لا عبر Drive REST API: لا تسجيل في Google Cloud
            val auth = DriveAuthManager(DriveAuthStore(app), FolderTokenSource(app))
            return SyncManager(
                db = db,
                auth = auth,
                appVersionCode = versionCodeOf(app),
                transportFactory = { _ -> SafSyncTransport(app) { auth.linkedEmail() } },
                scheduling = WorkManagerSyncScheduling(app),
            )
        }

        @Suppress("DEPRECATION") // نقرأ versionCode القديم فقط على أجهزة ما قبل API 28
        private fun versionCodeOf(app: Context): Int =
            try {
                val info = app.packageManager.getPackageInfo(app.packageName, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toInt() else info.versionCode
            } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
                1
            } catch (_: SecurityException) {
                1
            }
    }
}
