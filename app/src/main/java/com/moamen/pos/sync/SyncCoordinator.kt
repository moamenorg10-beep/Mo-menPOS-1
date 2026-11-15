package com.moamen.pos.sync

import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.coroutines.cancellation.CancellationException

/**
 * منسق المزامنة بين الأجهزة (المرحلة 6 من خطة المزامنة).
 *
 * بلا قفل موزَّع (Drive لا يضمن إنشاءً حصرياً)، فكل جهاز يكتب في مساره `log_<deviceId>_*` وحده
 * ويقرأ مسارات غيره فقط.
 *
 * الإرسال: الدفعة تُثبَّت في `sync_outbox` قبل رفعها وتُرفع بالبايتات نفسها ولا تُعاد بناؤها أبداً.
 * الاستقبال: لكل جهاز مرسل تُطلب الدفعة التالية **بالاسم** (`lastBatchApplied + 1`) وتُطبَّق بالترتيب فقط.
 *
 * ملاحظة للمرحلة 8: التزامن داخل النسخة الواحدة محمي بـ [Mutex]، فيجب أن يكون للجهاز منسق واحد
 * (أو أن يمر الاستدعاء من نقطة واحدة) حتى لا تتداخل دورتان على القاعدة نفسها.
 */
class SyncCoordinator(
    private val db: SupportSQLiteDatabase,
    private val engine: SyncMergeEngine,
    private val transport: SyncTransport,
    private val clockCalculator: ClockOffsetCalculator = ClockOffsetCalculator(),
    private val storeId: String,
    private val deviceId: String,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        /** مهلة تحويل «دفعة ناقصة» إلى تنبيه للمدير (من أول رصد). */
        const val MISSING_BATCH_ALERT_AFTER_MS = 10 * 60 * 1000L

        /** سقف الدفعات المرفوعة في الدورة الواحدة؛ ما بقي يُرفع في الدورة التالية. */
        const val MAX_PUSH_BATCHES_PER_CYCLE = 20

        /** سقف الدفعات المسحوبة من جهاز واحد في الدورة الواحدة؛ ما بقي يُسحب في الدورة التالية. */
        const val MAX_PULL_BATCHES_PER_PEER = 200

        /** بادئة مفاتيح تتبّع الدفعات الناقصة في جدول sync_state (لا تتعارض مع أسماء الجداول الحقيقية). */
        private const val GAP_KEY_PREFIX = "gap:"

        private val LOG_FILE_REGEX = Regex("^log_(.+)_(\\d{8})\\.json\\.gz$")

        /** اسم ملف الدفعة. `Locale.ROOT` لتبقى الأرقام لاتينية على أي لغة جهاز. */
        fun batchFileName(
            deviceId: String,
            batchNo: Long,
        ): String = "log_${deviceId}_${String.format(Locale.ROOT, "%08d", batchNo)}.json.gz"

        /** يفكك اسم ملف دفعة إلى (المعرّف، رقم الدفعة)، أو null إن لم يكن اسم دفعة. */
        fun parseBatchFileName(name: String): Pair<String, Long>? {
            val match = LOG_FILE_REGEX.matchEntire(name) ?: return null
            return Pair(match.groupValues[1], match.groupValues[2].toLong())
        }
    }

    private class OutboxRow(
        val batchNo: Long,
        val fileName: String,
        val payload: ByteArray,
        val rowCount: Int,
    )

    private class UploadConflictException(
        val batchNo: Long,
        message: String,
    ) : Exception(message)

    private class PullAccumulator {
        var batches = 0
        var rows = 0
        val alerts = mutableListOf<SyncAlert>()
    }

    private val cycleMutex = Mutex()

    // ---------------------------------------------------------------- الإرسال

    /**
     * يرفع كل ما في `sync_outbox` بحالة PENDING بالترتيب التصاعدي وبالبايتات نفسها، ثم يجمّع ما في
     * `sync_queue` في دفعات جديدة ويرفعها. عند أول فشل يتوقف الإرسال (فلا تُرفع دفعة أحدث قبل أقدم)
     * وتبقى الدفعة المعلّقة كما هي لتُعاد بالبايتات نفسها في الدورة التالية.
     */
    // يبقي ترتيب الرفع والتعارضات وفشل التخزين والنقل في تقرير دورة واحد.
    @Suppress("CyclomaticComplexMethod", "NestedBlockDepth")
    suspend fun pushLocalChanges(): PushReport {
        var batches = 0
        var rows = 0
        val alerts = mutableListOf<SyncAlert>()
        var error: String? = null

        try {
            while (batches < MAX_PUSH_BATCHES_PER_CYCLE) {
                var pending: OutboxRow? = nextPendingOutbox()
                if (pending == null) {
                    // لا دفعة معلّقة: نجمّع ما في الطابور، وإن كان فارغاً ننتهي
                    if (engine.packageOutboxBatch(db, deviceId, overrideStoreId = storeId) == null) break
                    pending = nextPendingOutbox()
                }
                if (pending == null) break

                uploadOutboxBatch(pending)
                batches++
                rows += pending.rowCount
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UploadConflictException) {
            alerts.add(SyncAlert(SyncAlertType.UPLOAD_CONFLICT, deviceId, e.batchNo, e.message ?: "UPLOAD_CONFLICT"))
            error = "UPLOAD_CONFLICT"
        } catch (e: java.io.IOException) {
            error = e.message ?: "PUSH_ERROR"
        } catch (e: android.database.sqlite.SQLiteException) {
            error = e.message ?: "PUSH_ERROR"
        } catch (e: IllegalArgumentException) {
            error = e.message ?: "PUSH_ERROR"
        } catch (e: IllegalStateException) {
            error = e.message ?: "PUSH_ERROR"
        } catch (e: SecurityException) {
            error = e.message ?: "PUSH_ERROR"
        }

        return PushReport(batches, rows, alerts, error)
    }

    /** مثل [pushLocalChanges] لكن تحت قفل الدورة نفسه، فلا تتداخل مع دورة مزامنة جارية. */
    suspend fun pushLocalChangesLocked(): PushReport = cycleMutex.withLock { pushLocalChanges() }

    private fun nextPendingOutbox(): OutboxRow? =
        db
            .query(
                "SELECT batchNo, fileName, payload, rowCount FROM sync_outbox WHERE status = 'PENDING' ORDER BY batchNo ASC LIMIT 1",
            ).use {
                if (it.moveToFirst()) OutboxRow(it.getLong(0), it.getString(1), it.getBlob(2), it.getInt(3)) else null
            }

    /**
     * رفع دفعة واحدة من `sync_outbox`. قبل الرفع يُبحث عن ملف بالاسم نفسه: إن وُجد ومجموعه مطابق فالرفع
     * السابق نجح وفشل التعليم، فلا رفع ثانٍ. إن وُجد بمحتوى مختلف يتوقف الإرسال بتنبيه ولا يُختار أحدهما.
     * لا تُحذف الدفعة من `sync_outbox` إلا بعد التأكد من وجودها على Drive.
     */
    private suspend fun uploadOutboxBatch(row: OutboxRow) {
        val localSha = sha256Hex(row.payload)
        val existing = transport.findFilesByName(row.fileName)

        if (existing.isEmpty()) {
            val start = System.currentTimeMillis()
            val res = transport.uploadFile(row.fileName, row.payload, "application/gzip")
            res.serverTimeMs?.let { recordClockSample(start, it) }
        } else {
            for (file in existing) {
                val download =
                    transport.downloadFile(file.id)
                        ?: throw java.io.IOException("تعذّر تنزيل ${file.name} لمقارنته بالدفعة المعلّقة")
                if (sha256Hex(download.first) != localSha) {
                    throw UploadConflictException(
                        row.batchNo,
                        "ملف ${row.fileName} موجود على Drive بمحتوى مختلف عن الدفعة المثبَّتة محلياً",
                    )
                }
            }
        }

        db.execSQL("DELETE FROM sync_outbox WHERE batchNo = ?", arrayOf(row.batchNo))
    }

    // ---------------------------------------------------------------- الاستقبال

    /**
     * سحب وتطبيق الدفعات الواردة. لكل جهاز مرسل تُطلب الدفعة التالية بالاسم حتى لا يوجد ملف.
     * سرد `log_` يُستعمل لاكتشاف الأجهزة الجديدة ولرصد الدفعات الناقصة فقط، لا لتحديد ما يُطبَّق.
     */
    suspend fun pullRemoteChanges(): PullReport {
        val acc = PullAccumulator()
        var error: String? = null

        // 1) اكتشاف الأجهزة وأعلى رقم دفعة ظاهر لكل منها
        val maxSeen = HashMap<String, Long>()
        try {
            var pageToken: String? = null
            do {
                val start = System.currentTimeMillis()
                val res = transport.listFiles(prefix = "log_", pageSize = 100, pageToken = pageToken)
                res.serverTimeMs?.let { recordClockSample(start, it) }

                for (file in res.files) {
                    val match = LOG_FILE_REGEX.matchEntire(file.name) ?: continue
                    val peer = match.groupValues[1]
                    val batchNo = match.groupValues[2].toLongOrNull() ?: continue
                    if (peer == deviceId) continue
                    val current = maxSeen[peer]
                    if (current == null || batchNo > current) maxSeen[peer] = batchNo
                }
                pageToken = res.nextPageToken
            } while (pageToken != null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.io.IOException) {
            error = listFilesFailedMessage(e)
        } catch (e: android.database.sqlite.SQLiteException) {
            error = listFilesFailedMessage(e)
        } catch (e: IllegalStateException) {
            error = listFilesFailedMessage(e)
        } catch (e: SecurityException) {
            error = listFilesFailedMessage(e)
        }

        // 2) الأجهزة المعروفة + المكتشفة
        val peers = (knownPeers() + maxSeen.keys).toSortedSet()
        peers.remove(deviceId)

        // 3) كل جهاز على حدة: فشل جهاز لا يوقف غيره
        for (peer in peers) {
            try {
                pullFromPeer(peer, maxSeen[peer], acc)
            } catch (e: CancellationException) {
                throw e
            } catch (e: java.io.IOException) {
                if (error == null) error = pullFailedMessage(peer, e)
            } catch (e: android.database.sqlite.SQLiteException) {
                if (error == null) error = pullFailedMessage(peer, e)
            } catch (e: IllegalStateException) {
                if (error == null) error = pullFailedMessage(peer, e)
            } catch (e: SecurityException) {
                if (error == null) error = pullFailedMessage(peer, e)
            }
        }

        return PullReport(acc.batches, acc.rows, acc.alerts, error)
    }

    private fun knownPeers(): List<String> =
        db.query("SELECT deviceId FROM sync_peers").use {
            val list = mutableListOf<String>()
            while (it.moveToNext()) list.add(it.getString(0))
            list
        }

    private fun lastBatchApplied(peer: String): Long =
        db.query("SELECT lastBatchApplied FROM sync_peers WHERE deviceId = ?", arrayOf(peer)).use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }

    private suspend fun pullFromPeer(
        peer: String,
        seenMax: Long?,
        acc: PullAccumulator,
    ) {
        var lastApplied = lastBatchApplied(peer)
        var reachedEnd = false
        var stopped = false
        var fetched = 0

        while (fetched < MAX_PULL_BATCHES_PER_PEER) {
            val expected = lastApplied + 1
            val files = transport.findFilesByName(batchFileName(peer, expected))
            if (files.isEmpty()) {
                reachedEnd = true
                break
            }

            val bytes = fetchBatchBytes(files, peer, expected, acc)
            if (bytes == null) {
                stopped = true
                break
            }

            val batchJson =
                try {
                    JSONObject(decompressGzip(bytes))
                } catch (e: java.io.IOException) {
                    acc.alerts.add(stopAlert(peer, expected, corruptBatchMessage(e)))
                    stopped = true
                    break
                } catch (e: org.json.JSONException) {
                    acc.alerts.add(stopAlert(peer, expected, corruptBatchMessage(e)))
                    stopped = true
                    break
                } catch (e: IllegalArgumentException) {
                    acc.alerts.add(stopAlert(peer, expected, corruptBatchMessage(e)))
                    stopped = true
                    break
                }

            if (batchJson.optString("deviceId", "") != peer || batchJson.optLong("batchNo", -1L) != expected) {
                acc.alerts.add(stopAlert(peer, expected, "محتوى الدفعة لا يطابق اسم ملفها"))
                stopped = true
                break
            }

            val result: ApplyBatchResult =
                try {
                    engine.applyIncomingBatch(db, batchJson, overrideLocalDeviceId = deviceId, overrideStoreId = storeId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: android.database.sqlite.SQLiteException) {
                    ApplyBatchResult.Error(e.message ?: "apply failed", e)
                } catch (e: IllegalArgumentException) {
                    ApplyBatchResult.Error(e.message ?: "apply failed", e)
                } catch (e: IllegalStateException) {
                    ApplyBatchResult.Error(e.message ?: "apply failed", e)
                }

            when (result) {
                is ApplyBatchResult.Success -> {
                    // مؤشر الجهاز يتقدم داخل معاملة التطبيق نفسها؛ نتحقق منه ولا نفترضه
                    val now = lastBatchApplied(peer)
                    if (now == expected) {
                        acc.batches++
                        acc.rows += result.appliedCount
                        lastApplied = now
                        fetched++
                    } else {
                        acc.alerts.add(stopAlert(peer, expected, "لم يتقدم مؤشر الجهاز بعد تطبيق الدفعة"))
                        stopped = true
                    }
                }

                is ApplyBatchResult.AlreadyApplied -> {
                    acc.alerts.add(stopAlert(peer, expected, "الدفعة مسجّلة كمطبَّقة مع أن مؤشر الجهاز لم يتجاوزها"))
                    stopped = true
                }

                is ApplyBatchResult.BatchGap -> {
                    acc.alerts.add(
                        stopAlert(peer, expected, "فجوة: المتوقع ${result.expectedBatchNo} والمستلم ${result.receivedBatchNo}"),
                    )
                    stopped = true
                }

                is ApplyBatchResult.Error -> {
                    acc.alerts.add(stopAlert(peer, expected, result.message))
                    stopped = true
                }
            }
            if (stopped) break
        }

        // رصد الدفعات الناقصة: فقط إن انتهى السحب لأن التالية غير موجودة (لا لخطأ ولا لبلوغ السقف)
        if (reachedEnd && !stopped) {
            trackMissingBatch(peer, lastApplied, seenMax, acc)
        }
    }

    private fun stopAlert(
        peer: String,
        batchNo: Long,
        message: String,
    ) = SyncAlert(SyncAlertType.PEER_STOPPED, peer, batchNo, message)

    /**
     * تنزيل كل الملفات المسمّاة باسم الدفعة. ملفان متماثلا المجموع ⇒ يُستعمل أحدهما، ومختلفان ⇒ يتوقف
     * مسار الجهاز بتنبيه. فشل التنزيل نفسه خطأ شبكة عابر يُعاد في الدورة التالية، لا تنبيه.
     */
    private suspend fun fetchBatchBytes(
        files: List<RemoteFileInfo>,
        peer: String,
        batchNo: Long,
        acc: PullAccumulator,
    ): ByteArray? {
        var firstBytes: ByteArray? = null
        var firstSha: String? = null

        for (file in files) {
            val start = System.currentTimeMillis()
            val download =
                transport.downloadFile(file.id)
                    ?: throw java.io.IOException("تعذّر تنزيل ${file.name}")
            download.second?.let { recordClockSample(start, it) }

            val sha = sha256Hex(download.first)
            if (firstBytes == null) {
                firstBytes = download.first
                firstSha = sha
            } else if (sha != firstSha) {
                acc.alerts.add(
                    SyncAlert(
                        SyncAlertType.DUPLICATE_MISMATCH,
                        peer,
                        batchNo,
                        "ملفان باسم ${file.name} ومحتواهما مختلف",
                    ),
                )
                return null
            }
        }
        return firstBytes
    }

    /**
     * إن رُصدت دفعة بأعلى من التالية المتوقعة ولم تظهر التالية، يُسجَّل وقت أول رصد في `sync_state`
     * (مفتاح `gap:<deviceId>:<الرقم المتوقع>`) ليصمد عبر إعادة تشغيل التطبيق، ويصير تنبيهاً بعد
     * [MISSING_BATCH_ALERT_AFTER_MS]. الدفعة لا تُتخطى أبداً.
     */
    private fun trackMissingBatch(
        peer: String,
        lastApplied: Long,
        seenMax: Long?,
        acc: PullAccumulator,
    ) {
        val prefix = "$GAP_KEY_PREFIX$peer:"
        val expected = lastApplied + 1

        if (seenMax == null || seenMax <= lastApplied) {
            db.execSQL("DELETE FROM sync_state WHERE substr(tableName, 1, ?) = ?", arrayOf<Any>(prefix.length, prefix))
            return
        }

        val key = "$prefix$expected"
        val now = correctedNowMs()

        var firstSeen: Long? =
            db.query("SELECT lastAttemptAt FROM sync_state WHERE tableName = ?", arrayOf(key)).use {
                if (it.moveToFirst()) it.getLong(0) else null
            }
        if (firstSeen == null) {
            db.execSQL(
                "INSERT OR IGNORE INTO sync_state (tableName, lastSyncedAt, lastAttemptAt, lastError) VALUES (?, 0, ?, 'MISSING_BATCH')",
                arrayOf<Any>(key, now),
            )
            firstSeen = now
        }

        // أي رقم متوقع قديم لنفس الجهاز لم يعد ذا صلة
        db.execSQL(
            "DELETE FROM sync_state WHERE substr(tableName, 1, ?) = ? AND tableName != ?",
            arrayOf<Any>(prefix.length, prefix, key),
        )

        if (now - firstSeen >= MISSING_BATCH_ALERT_AFTER_MS) {
            acc.alerts.add(
                SyncAlert(
                    SyncAlertType.MISSING_BATCH,
                    peer,
                    expected,
                    "الدفعة $expected ناقصة من الجهاز $peer مع ظهور دفعات أحدث منها (أعلى رقم ظاهر: $seenMax)",
                ),
            )
        }
    }

    // ---------------------------------------------------------------- الدورة الكاملة

    /**
     * دورة مزامنة كاملة: رفع ثم سحب. فشل أحدهما لا يمنع الآخر. دورتان متزامنتان على المنسق نفسه
     * تُنفَّذان بالتتابع.
     */
    suspend fun performSyncCycle(): SyncResult =
        cycleMutex.withLock {
            val push = pushLocalChanges()
            val pull = pullRemoteChanges()

            SyncResult(
                pushedBatches = push.batches,
                pulledBatches = pull.batches,
                rowsPushed = push.rows,
                rowsPulled = pull.rows,
                clockOffsetMs = clockCalculator.getMedianOffset(),
                error = push.error ?: pull.error,
                alerts = push.alerts + pull.alerts,
            )
        }

    // ---------------------------------------------------------------- مساعدات

    private fun correctedNowMs(): Long = nowMs() + (clockCalculator.getMedianOffset() ?: 0L)

    private fun recordClockSample(
        requestStartMs: Long,
        serverTimeMs: Long,
    ) {
        val end = System.currentTimeMillis()
        clockCalculator.recordSample(end - requestStartMs, serverTimeMs, end)
    }

    private fun sha256Hex(data: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    private fun decompressGzip(compressed: ByteArray): String =
        GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(StandardCharsets.UTF_8).use {
            it.readText()
        }
}
