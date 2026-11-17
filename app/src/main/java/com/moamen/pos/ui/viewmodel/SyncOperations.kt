package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Shift
import com.moamen.pos.sync.CycleOutcome
import com.moamen.pos.sync.GuardedResult
import com.moamen.pos.sync.IdentityReset
import com.moamen.pos.sync.JoinResult
import com.moamen.pos.sync.StorePeek
import com.moamen.pos.sync.SyncManager
import com.moamen.pos.sync.SyncMode
import com.moamen.pos.sync.SyncSwitchPolicy
import com.moamen.pos.sync.SyncTrigger
import com.moamen.pos.sync.SyncUiState
import com.moamen.pos.sync.ToggleResult
import com.moamen.pos.util.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * حارس العمليات المدمّرة (استعادة نسخة، إعادة تهيئة) كما تراه [BackupOperations]. واجهة عامة صغيرة كي لا تعتمد
 * عمليات النسخ الاحتياطي على المزامنة مباشرة، ويبقى لها بديل بلا أثر ([PassThroughSyncGuard]) في الاختبارات.
 */
interface SyncDestructiveGuard {
    /** ينفّذ [block] بعد شرط «ارفع أولاً»، أو يعيد [GuardedResult.Blocked] دون أن يمس شيئاً. */
    suspend fun <T> run(
        acceptUnsentLoss: Boolean,
        reason: String,
        reset: IdentityReset,
        block: suspend () -> T,
    ): GuardedResult<T>

    /** يُبلَّغ بالمنع ليعرض التطبيق حوار «استعادة على أي حال» بتأكيد مزدوج، و[retryAcceptingLoss] تعيد العملية. */
    fun reportBlocked(
        unsentOperations: Int,
        reason: String,
        retryAcceptingLoss: () -> Unit,
    )
}

/** بلا مزامنة: ينفّذ العملية مباشرة. */
object PassThroughSyncGuard : SyncDestructiveGuard {
    override suspend fun <T> run(
        acceptUnsentLoss: Boolean,
        reason: String,
        reset: IdentityReset,
        block: suspend () -> T,
    ): GuardedResult<T> = GuardedResult.Done(block())

    override fun reportBlocked(
        unsentOperations: Int,
        reason: String,
        retryAcceptingLoss: () -> Unit,
    ) = Unit
}

/** عملية مدمّرة مُنعت لوجود عمليات لم تُرفع، تنتظر قرار المدير. */
class PendingDestructive(
    val unsentOperations: Int,
    val reason: String,
    private val retry: () -> Unit,
) {
    /** يُستدعى بعد التأكيد المزدوج: يعيد العملية الأصلية بقبول فقد العمليات غير المرفوعة. */
    fun confirm() = retry()
}

/** سحب فوري بعد إغلاق وردية إن كانت المزامنة مفعّلة؛ يستخدمه [ShiftsViewModel]. */
internal suspend fun SyncManager.pullAfterShiftClosed() {
    if (currentMode() == SyncMode.ENABLED) runCycle(SyncTrigger.SHIFT_CLOSED)
}

/**
 * طبقة الـViewModel للمزامنة (المرحلة 8): تفرض الصلاحية (مدير + صلاحية الإعدادات) وتفوّض إلى [SyncManager]،
 * وتشغّل «الإرسال بعد كل تغيير» و«السحب الدوري والتطبيق مفتوح».
 */
class SyncOperations internal constructor(
    private val scope: CoroutineScope,
    private val manager: SyncManager,
    private val permissions: PermissionGate,
    private val currentUserId: () -> Long?,
) : SyncDestructiveGuard {
    val state: StateFlow<SyncUiState> = manager.state

    val remoteOpenShifts: Flow<List<Shift>> = manager.remoteOpenShifts

    /** للواجهة: اختيار حساب Drive والموافقة عليه. */
    val authManager get() = manager.authManager

    private val _pendingDestructive = MutableStateFlow<PendingDestructive?>(null)
    val pendingDestructive: StateFlow<PendingDestructive?> = _pendingDestructive.asStateFlow()

    private val foreground = MutableStateFlow(false)

    /** المفتاح للمدير صاحب صلاحية الإعدادات فقط. غيره يرى الحالة للقراءة فقط. */
    fun canChangeSwitch(): Boolean =
        SyncSwitchPolicy.canChangeSwitch(
            isAdmin = permissions.isAdmin(),
            hasSettingsPermission = permissions.has(Permission.SETTINGS),
        )

    // ---------------------------------------------------------------- التشغيل التلقائي

    private val started = AtomicBoolean(false)

    /** يُستدعى مرة من النشاط الرئيسي؛ أي استدعاء تالٍ لا يفعل شيئاً (لا حلقات مكررة). */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch(AppDispatchers.io) {
            if (manager.currentMode() == SyncMode.ENABLED) manager.startPeriodic()
        }

        // الإرسال بعد كل تغيير: يجمّع التغييرات المتقاربة ثم يطلب مزامنة بقيد وجود إنترنت
        scope.launch {
            manager.state
                .map { Pair(it.mode, it.unsentOperations) }
                .distinctUntilChanged()
                .debounce(SyncSwitchPolicy.CHANGE_DEBOUNCE_MS)
                .collect { (mode, unsent) ->
                    if (mode == SyncMode.ENABLED && unsent > 0) manager.requestSyncSoon()
                }
        }

        // السحب الدوري والتطبيق مفتوح (لا دفع من Drive بلا خادم)
        scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(SyncSwitchPolicy.FOREGROUND_POLL_INTERVAL_MS)
                if (foreground.value && manager.state.value.mode == SyncMode.ENABLED) {
                    manager.runCycle(SyncTrigger.POLL)
                }
            }
        }
    }

    /** يُستدعى من `onStart` و`onStop` في النشاط. عند الفتح تُجرى دورة فورية. */
    fun setForeground(isForeground: Boolean) {
        foreground.value = isForeground
        if (isForeground) {
            scope.launch {
                if (manager.currentMode() == SyncMode.ENABLED) manager.runCycle(SyncTrigger.APP_OPEN)
            }
        }
    }

    // ---------------------------------------------------------------- إجراءات الواجهة (النتيجة على الخيط الرئيسي)

    fun setEnabled(
        enabled: Boolean,
        onResult: (ToggleResult) -> Unit,
    ) {
        if (!canChangeSwitch()) {
            onResult(ToggleResult.Failed(PERMISSION_DENIED_MESSAGE))
            return
        }
        scope.launch {
            val result = manager.setEnabled(enabled, currentUserId())
            withContext(Dispatchers.Main) { onResult(result) }
            // عند الاستئناف تبدأ دورة فورية (رفع الطابور ثم السحب)، وتُطبَّق قاعدة الفجوة إن لزم
            if (result is ToggleResult.Enabled) manager.runCycle(SyncTrigger.RESUMED)
        }
    }

    /** زر «زامن الآن». */
    fun syncNow(onResult: (CycleOutcome) -> Unit) {
        scope.launch {
            val outcome = manager.runCycle(SyncTrigger.MANUAL)
            withContext(Dispatchers.Main) { onResult(outcome) }
        }
    }

    fun peekStore(onResult: (Result<StorePeek>) -> Unit) {
        if (!canChangeSwitch()) {
            onResult(Result.failure(IllegalStateException(PERMISSION_DENIED_MESSAGE)))
            return
        }
        scope.launch {
            val result = manager.peekStore()
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun joinOrCreate(onResult: (JoinResult) -> Unit) {
        if (!canChangeSwitch()) {
            onResult(JoinResult.Failed(PERMISSION_DENIED_MESSAGE))
            return
        }
        scope.launch {
            val result = manager.joinOrCreate(currentUserId())
            withContext(Dispatchers.Main) { onResult(result) }
            if (result is JoinResult.Joined) manager.runCycle(SyncTrigger.JOINED)
        }
    }

    /** يُستدعى بعد ربط حساب أو إعادة ربطه لتتحدّث الحالة المعروضة. */
    fun onAuthChanged() = manager.markAuthChanged()

    fun leaveStore(onResult: (GuardedResult<Unit>) -> Unit) = leaveStoreInternal(false, onResult)

    private fun leaveStoreInternal(
        acceptUnsentLoss: Boolean,
        onResult: (GuardedResult<Unit>) -> Unit,
    ) {
        if (!canChangeSwitch()) {
            onResult(GuardedResult.Blocked(0))
            return
        }
        scope.launch {
            val result = manager.leaveStore(currentUserId(), acceptUnsentLoss)
            if (result is GuardedResult.Blocked) {
                reportBlocked(result.unsentOperations, "مغادرة المتجر") { leaveStoreInternal(true, onResult) }
            }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun closeRemoteShift(
        shiftId: Long,
        onResult: (Boolean) -> Unit,
    ) {
        if (!canChangeSwitch()) {
            onResult(false)
            return
        }
        scope.launch {
            val closed = manager.closeRemoteShift(shiftId, currentUserId())
            withContext(Dispatchers.Main) { onResult(closed) }
        }
    }

    // ---------------------------------------------------------------- حوار «استعادة على أي حال»

    fun dismissPendingDestructive() {
        _pendingDestructive.value = null
    }

    fun confirmPendingDestructive() {
        val pending = _pendingDestructive.value ?: return
        _pendingDestructive.value = null
        pending.confirm()
    }

    // ---------------------------------------------------------------- SyncDestructiveGuard

    override suspend fun <T> run(
        acceptUnsentLoss: Boolean,
        reason: String,
        reset: IdentityReset,
        block: suspend () -> T,
    ): GuardedResult<T> = manager.guardedDestructive(acceptUnsentLoss, currentUserId(), reason, reset, block)

    override fun reportBlocked(
        unsentOperations: Int,
        reason: String,
        retryAcceptingLoss: () -> Unit,
    ) {
        _pendingDestructive.value = PendingDestructive(unsentOperations, reason, retryAcceptingLoss)
    }
}
