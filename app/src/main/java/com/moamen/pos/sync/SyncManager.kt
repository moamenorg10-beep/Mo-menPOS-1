package com.moamen.pos.sync

import android.content.Context
import android.os.Build
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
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
    internal val db: AppDatabase,
    internal val auth: DriveAuthManager?,
    internal val appVersionCode: Int,
    internal val transportFactory: (ClockOffsetCalculator) -> SyncTransport,
    internal val scheduling: SyncScheduling = NoopSyncScheduling,
    internal val scope: CoroutineScope = CoroutineScope(SupervisorJob() + AppDispatchers.default),
    internal val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    internal data class Runtime(
        val running: Boolean = false,
        val lastError: String? = null,
        val alerts: List<SyncAlert> = emptyList(),
        val lastSyncAt: Long? = null,
        val clockOffsetMs: Long? = null,
        val authTick: Int = 0,
    )

    internal val sqlite
        get() = db.openHelper.writableDatabase

    internal val dao
        get() = db.posDao()

    internal val clock = ClockOffsetCalculator()
    internal val transport: SyncTransport by lazy { transportFactory(clock) }
    internal val engine: SyncMergeEngine by lazy { SyncMergeEngine(db) }

    internal var coordinator: SyncCoordinator? = null
    internal var coordinatorKey: Pair<String, String>? = null

    internal val cycleLock = Mutex()

    /** هل خطة الترخيص الحالية تشمل المزامنة. يضبطها التطبيق عند بدء الحالة المشتركة؛ الافتراضي السماح (الاختبارات). */
    @Volatile
    var planAllowsSync: () -> Boolean = { true }

    @Volatile
    internal var rerunRequested = false

    /** محفِّز مهم (استئناف أو انضمام) وصل أثناء دورة جارية؛ تكرّره الدورة الجارية بدل أن يضيع. */
    @Volatile
    internal var rerunTrigger: SyncTrigger? = null

    @Volatile
    internal var cycleJob: Job? = null

    @Volatile
    internal var lastMaintenanceMs: Long? = null

    internal val runtime = MutableStateFlow(Runtime())
    internal val pausedSince = MutableStateFlow<Long?>(null)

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

    /** مغادرة المتجر: يبقى `deviceId`، ويُمسح الطابور ومؤشرات الأجهزة وربط المتجر. البيانات المحلية تبقى. */
    suspend fun leaveStore(
        actorUserId: Long?,
        acceptUnsentLoss: Boolean,
    ): GuardedResult<Unit> = guardedDestructive(acceptUnsentLoss, actorUserId, "مغادرة المتجر", IdentityReset.LEAVE_STORE) { }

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

    companion object {
        internal const val PAUSED_AT_KEY = "__sync_paused_at"
        internal const val LAST_CYCLE_KEY = "__last_cycle"
        internal const val UPLOAD_CONFLICT_ERROR = "UPLOAD_CONFLICT"
        internal const val TEST_ACCOUNT = "local-test-account"
        internal const val MAX_FLUSH_PASSES = 20
        internal const val STALE_PENDING_MS = 7L * 24 * 60 * 60 * 1000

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
                transportFactory = { _ -> encryptedTransport(app, SafSyncTransport(app) { auth.linkedEmail() }) },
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
