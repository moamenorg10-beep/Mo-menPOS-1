package com.moamen.pos.sync

import androidx.sqlite.db.SupportSQLiteDatabase
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.SyncPolicy
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.UUID

/** ما يراه الجهاز على Drive قبل أن يقرر المدير الانضمام أو الإنشاء (شاشة التأكيد). */
sealed class StorePeek {
    /** لا `store.json` على هذا الحساب: يسأل التطبيق «هل هذا أول جهاز للمتجر؟» ولا ينشئ شيئاً دون تأكيد. */
    object NoStore : StorePeek()

    /** يوجد متجر. [compatibility] غير `Compatible` يعني أن الانضمام سيُرفض. */
    data class Exists(
        val store: StoreDescriptor,
        val compatibility: StoreCompatibility,
    ) : StorePeek()
}

/** نتيجة الانضمام إلى متجر أو إنشائه. */
sealed class JoinOutcome {
    /** الجهاز صار عضواً في المتجر. [createdStore] صحيح إن كان هذا الجهاز هو من أنشأه. */
    data class Ready(
        val storeId: String,
        val deviceCode: Char,
        val createdStore: Boolean,
    ) : JoinOutcome()

    /** صيغة المتجر أحدث من هذا التطبيق أو يلزم تحديثه. لم يُكتب شيء محلياً. */
    data class Refused(
        val compatibility: StoreCompatibility,
    ) : JoinOutcome()

    /**
     * ملف المتجر موجود لكن لقطته لم تظهر بعد على Drive. لم تُطبَّق اللقطة ولم تُكتب هوية المتجر،
     * فتُعاد المحاولة لاحقاً.
     */
    object SnapshotNotYetVisible : JoinOutcome()

    /** الجهاز مرتبط بمتجر غير الأقدم على Drive. لا يُغيَّر المتجر تلقائياً. لم يُكتب شيء محلياً. */
    data class AlreadyInAnotherStore(
        val localStoreId: String,
    ) : JoinOutcome()
}

/**
 * الانضمام إلى متجر على Drive أو إنشاؤه (المرحلة 7)، على أي [SyncTransport].
 *
 * الترتيب مقصود:
 * - الفحوص (التوافق، والمتجر المختلف) تسبق أي كتابة محلية.
 * - الهوية المحلية (`storeId`) تُكتب قبل اللقطة حتى تلتقط المشغّلات أي تغيير يحدث أثناء الإنشاء.
 * - اللقطة تُرفع قبل ملف `store.json`، فمن يرى المتجر يجد لقطته.
 * - الجهاز الذي ينضم يطبّق اللقطة ثم يكتب هويته المحلية، فلا يبقى بهوية متجر دون بيانات.
 *
 * بقايا الإنشاء المتزامن (لقطة أو ملف متجر لم يفز) لا تُحذف هنا، ويُتركها التنظيف في [SyncMaintenance].
 */
class SyncJoinService(
    private val db: AppDatabase,
    private val transport: SyncTransport,
    private val appVersionCode: Int,
    private val claimRetryDelayMs: Long = CLAIM_RETRY_DELAY_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val engine = SyncMergeEngine(db)
    private val snapshotWriter = SnapshotWriter(db, transport, nowMs)
    private val sqlite: SupportSQLiteDatabase
        get() = db.openHelper.writableDatabase

    private class StoreRecord(
        val store: StoreDescriptor,
    )

    /**
     * قراءة فقط: ما على Drive الآن. لا يكتب شيئاً محلياً ولا على Drive. يرمي IOException عند فشل الشبكة،
     * فلا يُفهم «تعذّر الاستعلام» على أنه «لا متجر».
     */
    suspend fun peekStore(): StorePeek {
        val existing = findOldestStore() ?: return StorePeek.NoStore
        return StorePeek.Exists(existing.store, checkStoreCompatibility(existing.store, appVersionCode))
    }

    /**
     * إعادة التهيئة من أحدث لقطة (قاعدة الفجوة في «تنظيف Drive»): تُدمج اللقطة بقواعد الدمج العادية فوق
     * القاعدة المحلية ولا تمسحها أبداً. على المستدعي أن يرفع ما في الطابور قبلها («ارفع أولاً»).
     *
     * مؤشر كاتب اللقطة يُصفَّر مؤقتاً كي تُطبَّق صفوفها حتى لو كان مؤشره المحلي أعلى (فجوة جهاز ثالث تغطيها
     * اللقطة لا دفعات كاتبها)، ثم يعود إلى الأكبر من القيمتين. إن انقطع التطبيق بين الخطوتين يبقى المؤشر 0،
     * فيُكتشف الجهاز بقاعدة الفجوة من جديد وتُعاد المحاولة.
     *
     * يعيد false إن لم توجد لقطة، أو كان كاتبها هذا الجهاز نفسه (لقطته لا تضيف شيئاً لم يره).
     */
    suspend fun rebuildFromNewestSnapshot(storeId: String): Boolean {
        val snapshot = findNewestSnapshot(storeId) ?: return false
        val writer = snapshot.getString("deviceId")
        if (writer == localDeviceId()) return false

        val previous =
            sqlite.query("SELECT lastBatchApplied FROM sync_peers WHERE deviceId = ?", arrayOf(writer)).use {
                if (it.moveToFirst()) it.getLong(0) else 0L
            }
        sqlite.execSQL("UPDATE sync_peers SET lastBatchApplied = 0 WHERE deviceId = ?", arrayOf(writer))
        applySnapshot(snapshot, storeId)
        engine.setPeerIndicator(sqlite, writer, previous)
        return true
    }

    /**
     * يُستدعى عند الانضمام أو عند إعادته. [clockOffsetMs] هو الفرق المقيس بين Drive وساعة الجهاز.
     * إزاحة الساعة تُطبَّق مرة واحدة فقط، ولو أُعيدت المحاولة.
     */
    suspend fun joinOrCreate(clockOffsetMs: Long): JoinOutcome {
        val localStoreId = queryString("SELECT storeId FROM device_info WHERE id = 1")
        val existing = findOldestStore()

        if (existing != null) {
            if (localStoreId.isNotBlank() && localStoreId != existing.store.storeId) {
                return JoinOutcome.AlreadyInAnotherStore(localStoreId)
            }
            val compatibility = checkStoreCompatibility(existing.store, appVersionCode)
            if (compatibility !is StoreCompatibility.Compatible) return JoinOutcome.Refused(compatibility)
        }

        shiftLocalClockOnce(clockOffsetMs)

        if (existing == null) return createStore(resumeStoreId = localStoreId.ifBlank { null })
        if (localStoreId == existing.store.storeId) {
            return JoinOutcome.Ready(localStoreId, currentDeviceCode(), createdStore = false)
        }
        return joinStore(existing)
    }

    // ---------------------------------------------------------------- إنشاء المتجر (أول جهاز)

    private suspend fun createStore(resumeStoreId: String?): JoinOutcome {
        val deviceId = localDeviceId()
        // إن انقطع إنشاء سابق بعد كتابة الهوية محلياً، نكمل بالمعرّف نفسه بدل متجر جديد
        val storeId = resumeStoreId ?: ("store_" + UUID.randomUUID())

        setLocalStoreId(storeId)
        snapshotWriter.write(storeId, deviceId)
        transport.uploadFile(
            STORE_FILE_NAME,
            StoreDescriptor(storeId, SYNC_FORMAT_VERSION, appVersionCode).toJson().toByteArray(StandardCharsets.UTF_8),
            "application/json",
        )

        // إن أنشأ جهاز آخر متجراً أقدم في الوقت نفسه ننضم إليه؛ لقطتنا تبقى يتيمة
        val oldest = findOldestStore() ?: throw IOException("ملف المتجر اختفى بعد رفعه")
        if (oldest.store.storeId != storeId) {
            setLocalStoreId("")
            return joinStore(oldest)
        }

        val code = claimDeviceCode(currentDeviceCode(), deviceId)
        setLocalIdentity(storeId, code)
        return JoinOutcome.Ready(storeId, code, createdStore = true)
    }

    // ---------------------------------------------------------------- الانضمام

    private suspend fun joinStore(record: StoreRecord): JoinOutcome {
        val storeId = record.store.storeId
        val snapshot = findNewestSnapshot(storeId) ?: return JoinOutcome.SnapshotNotYetVisible

        applySnapshot(snapshot, storeId)

        val code = claimDeviceCode(currentDeviceCode(), localDeviceId())
        setLocalIdentity(storeId, code)
        return JoinOutcome.Ready(storeId, code, createdStore = false)
    }

    /**
     * تطبيق اللقطة عبر مسار الدفعات العادي: هي دفعة كاملة كتبها الكاتب، ومؤشر الكاتب يصير رقم دفعته.
     * ثم تُضبط مؤشرات بقية الأجهزة كما كانت عند كتابة اللقطة، فيكمل الجهاز من الدفعات بعدها.
     * تكرار التطبيق آمن: الدفعة المطبّقة سابقاً ترجع `AlreadyApplied`.
     */
    private fun applySnapshot(
        snapshot: JSONObject,
        storeId: String,
    ) {
        val writer = snapshot.getString("deviceId")
        val localId = localDeviceId()

        when (val result = engine.applyIncomingBatch(sqlite, snapshot, overrideLocalDeviceId = localId, overrideStoreId = storeId)) {
            is ApplyBatchResult.Success, is ApplyBatchResult.AlreadyApplied -> Unit
            is ApplyBatchResult.BatchGap -> throw IllegalStateException("لقطة بفجوة في دفعات الجهاز $writer")
            is ApplyBatchResult.Error -> throw IllegalStateException("تعذّر تطبيق اللقطة: ${result.message}")
        }

        val indicators = snapshot.optJSONObject("indicators") ?: JSONObject()
        val peers = indicators.keys()
        while (peers.hasNext()) {
            val peer = peers.next()
            if (peer == writer || peer == localId) continue
            engine.setPeerIndicator(sqlite, peer, indicators.optLong(peer, 0L))
        }
    }

    /** أحدث لقطة للمتجر نفسه تنزل وتُقرأ صحيحة. */
    private suspend fun findNewestSnapshot(storeId: String): JSONObject? {
        val prefix = snapshotPrefix(storeId)
        val candidates =
            transport
                .listAllFiles(prefix)
                .filter { it.name.startsWith(prefix) }
                .sortedByDescending { it.createdTime }

        for (file in candidates) {
            val bytes = transport.downloadFile(file.id)?.first ?: continue
            val json =
                try {
                    JSONObject(String(engine.decompressGzip(bytes), StandardCharsets.UTF_8))
                } catch (_: java.io.IOException) {
                    continue
                } catch (_: org.json.JSONException) {
                    continue
                } catch (_: IllegalArgumentException) {
                    continue
                }
            if (json.optString("storeId") == storeId) return json
        }
        return null
    }

    // ---------------------------------------------------------------- ملف المتجر والمطالبة

    private suspend fun findOldestStore(): StoreRecord? {
        val oldest = StoreDescriptor.pickOldest(transport.findFilesByName(STORE_FILE_NAME)) ?: return null
        val bytes = transport.downloadFile(oldest.id)?.first ?: throw IOException("تعذّر تنزيل store.json")
        val store =
            StoreDescriptor.fromJson(String(bytes, StandardCharsets.UTF_8))
                ?: throw IOException("store.json تالف")
        return StoreRecord(store)
    }

    /**
     * يطالب الجهاز برمز فاتورة بدءاً من [startCode]. الخاسر يجرب الرمز التالي.
     * المطالبة تحسين يقلّل التضارب، والضمان الفعلي قاعدة تعارض الأرقام في المرحلة نفسها.
     */
    private suspend fun claimDeviceCode(
        startCode: Char,
        deviceId: String,
    ): Char {
        var code: Char? = startCode
        while (code != null) {
            val current: Char = code
            ensureClaimUploaded(current, deviceId)

            when (val decision = decideWithRetries(current, deviceId)) {
                is ClaimDecision.Won -> return current
                is ClaimDecision.Lost -> code = DeviceCodeClaims.nextCode(current)
                ClaimDecision.NotVisibleYet -> throw IllegalStateException("مطالبة الرمز $current لم تظهر على Drive بعد")
            }
        }
        throw IllegalStateException("نفدت رموز الفواتير المتاحة للمتجر")
    }

    /** يقرأ قائمة المطالبات، وإن لم تظهر مطالبته بعد ينتظر ويعيد القراءة عدداً محدوداً من المرات. */
    private suspend fun decideWithRetries(
        code: Char,
        deviceId: String,
    ): ClaimDecision {
        var decision = DeviceCodeClaims.decide(code, deviceId, listClaims())
        var attempt = 1
        while (decision is ClaimDecision.NotVisibleYet && attempt < CLAIM_LIST_ATTEMPTS) {
            delay(claimRetryDelayMs)
            decision = DeviceCodeClaims.decide(code, deviceId, listClaims())
            attempt++
        }
        return decision
    }

    private suspend fun ensureClaimUploaded(
        code: Char,
        deviceId: String,
    ) {
        val name = DeviceCodeClaims.fileName(code, deviceId)
        if (transport.findFilesByName(name).isEmpty()) {
            transport.uploadFile(name, "claim".toByteArray(StandardCharsets.UTF_8), "text/plain")
        }
    }

    private suspend fun listClaims(): List<DeviceCodeClaim> =
        transport.listAllFiles(CLAIM_PREFIX).mapNotNull {
            DeviceCodeClaims.parse(it.name, it.createdTime)
        }

    // ---------------------------------------------------------------- الحالة المحلية

    private fun localDeviceId(): String = queryString("SELECT deviceId FROM device_info WHERE id = 1")

    private fun currentDeviceCode(): Char = queryString("SELECT deviceCode FROM device_info WHERE id = 1").firstOrNull()?.uppercaseChar() ?: 'A'

    private fun setLocalStoreId(storeId: String) {
        sqlite.execSQL("UPDATE device_info SET storeId = ? WHERE id = 1", arrayOf(storeId))
    }

    private fun setLocalIdentity(
        storeId: String,
        code: Char,
    ) {
        sqlite.execSQL(
            "UPDATE device_info SET storeId = ?, deviceCode = ?, syncEnabled = 1 WHERE id = 1",
            arrayOf(storeId, code.toString()),
        )
    }

    private fun setApplyingRemote(flag: Int) {
        sqlite.execSQL("UPDATE device_info SET applyingRemote = ? WHERE id = 1", arrayOf(flag))
    }

    /**
     * يُطبَّق الفرق مرة واحدة، والعلامة في `sync_state` تُكتب داخل المعاملة نفسها فلا تُزاح الأختام مرتين.
     * الختم المحلي = (ms + clockOffsetMs) × 2^16 + عدّاد، فالإزاحة بالميلي ثانية تُضرب في 2^16.
     * الفرق يُحسب عن الإزاحة المخزّنة، لأن الصفوف المكتوبة سابقاً أُختمت بها.
     */
    private fun shiftLocalClockOnce(measuredOffsetMs: Long) {
        if (isClockShiftDone()) return

        val storedOffset = queryLong("SELECT COALESCE(clockOffsetMs, 0) FROM device_info WHERE id = 1")
        val shiftMs = JoinClockPolicy.hlcShiftFor(measuredOffsetMs - storedOffset)
        val now = nowMs()

        setApplyingRemote(1)
        try {
            sqlite.beginTransaction()
            try {
                if (shiftMs != 0L) {
                    val delta = shiftMs shl HLC_COUNTER_BITS
                    for (table in SyncPolicy.syncedTables) {
                        if (hasColumn(table, "hlc")) {
                            sqlite.execSQL("UPDATE $table SET hlc = hlc + ? WHERE hlc > 0", arrayOf(delta))
                        }
                    }
                    sqlite.execSQL("UPDATE device_info SET hlcLast = hlcLast + ? WHERE id = 1 AND hlcLast > 0", arrayOf(delta))
                    // الأختام الجديدة تُولَّد بالإزاحة المخزنة، فتُحدَّث لتتسق مع ما أُزيح
                    sqlite.execSQL("UPDATE device_info SET clockOffsetMs = ? WHERE id = 1", arrayOf(measuredOffsetMs))
                }
                sqlite.execSQL(
                    "INSERT INTO sync_state (tableName, lastSyncedAt, lastAttemptAt, lastError) VALUES (?, ?, ?, NULL)",
                    arrayOf<Any>(CLOCK_SHIFT_KEY, now, now),
                )
                sqlite.setTransactionSuccessful()
            } finally {
                sqlite.endTransaction()
            }
        } finally {
            setApplyingRemote(0)
        }
    }

    private fun isClockShiftDone(): Boolean =
        sqlite.query("SELECT COUNT(*) FROM sync_state WHERE tableName = ?", arrayOf(CLOCK_SHIFT_KEY)).use {
            it.moveToFirst() && it.getLong(0) > 0L
        }

    private fun hasColumn(
        table: String,
        column: String,
    ): Boolean =
        sqlite.query("PRAGMA table_info($table)").use { cursor ->
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == column) {
                    found = true
                    break
                }
            }
            found
        }

    private fun queryString(sql: String): String = sqlite.query(sql).use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }

    private fun queryLong(sql: String): Long = sqlite.query(sql).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    companion object {
        const val STORE_FILE_NAME = "store.json"
        private const val CLAIM_PREFIX = "claim_"
        private const val CLAIM_LIST_ATTEMPTS = 3
        private const val CLAIM_RETRY_DELAY_MS = 2_000L
        private const val CLOCK_SHIFT_KEY = "__join_clock_shift"
        private const val HLC_COUNTER_BITS = 16

        fun snapshotPrefix(storeId: String): String = "snap_${storeId}_"

        fun snapshotFileName(
            storeId: String,
            deviceId: String,
            timeMs: Long,
        ): String = "${snapshotPrefix(storeId)}${deviceId}_$timeMs.json.gz"
    }
}
