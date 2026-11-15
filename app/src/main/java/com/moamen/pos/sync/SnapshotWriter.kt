package com.moamen.pos.sync

import androidx.sqlite.db.SupportSQLiteDatabase
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.SyncPolicy
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPOutputStream

/**
 * يكتب لقطة كاملة للمتجر على Drive (المرحلة 7). تُستعمل عند إنشاء المتجر، وكل 200 دفعة أو أسبوعياً.
 *
 * اللقطة بصيغة الدفعات: كل صف بـ `uuid` مع محتواه، ومعها `batchNo` (آخر دفعة رفعها هذا الجهاز)
 * ومؤشرات بقية الأجهزة كما هي وقت الالتقاط. بذلك ينزلها جهاز جديد ثم يكمّل من الدفعات بعدها.
 */
class SnapshotWriter(
    private val db: AppDatabase,
    private val transport: SyncTransport,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val sqlite: SupportSQLiteDatabase
        get() = db.openHelper.writableDatabase

    /** يرفع لقطة الآن ويعيد اسم الملف. */
    suspend fun write(
        storeId: String,
        deviceId: String,
    ): String {
        val now = nowMs()
        val snapshot = buildSnapshot(storeId, deviceId, now)
        val name = SyncJoinService.snapshotFileName(storeId, deviceId, now)
        transport.uploadFile(
            name,
            gzip(snapshot.toString().toByteArray(StandardCharsets.UTF_8)),
            "application/gzip",
        )
        return name
    }

    /**
     * كل الصفوف المتزامنة، مع مؤشرات كل جهاز وقت الالتقاط.
     * تُقرأ داخل معاملة واحدة حتى لا تأتي اللقطة نصفها قبل تعديل ونصفها بعده.
     */
    private fun buildSnapshot(
        storeId: String,
        deviceId: String,
        createdAt: Long,
    ): JSONObject {
        sqlite.beginTransactionNonExclusive()
        try {
            val batchNo = queryLong("SELECT COALESCE(lastBatchNo, 0) FROM device_info WHERE id = 1")

            val items = JSONArray()
            for (table in SyncPolicy.syncedTables) {
                val uuids = mutableListOf<String>()
                sqlite.query("SELECT uuid FROM $table").use { cursor ->
                    while (cursor.moveToNext()) uuids.add(cursor.getString(0))
                }
                for (uuid in uuids) {
                    val row = SyncPayloadConverter.rowToJson(sqlite, table, uuid) ?: continue
                    items.put(
                        JSONObject()
                            .put("tableName", table)
                            .put("rowUuid", uuid)
                            .put("operation", "SNAPSHOT")
                            .put("payload", row),
                    )
                }
            }

            val indicators = JSONObject()
            sqlite.query("SELECT deviceId, lastBatchApplied FROM sync_peers").use { cursor ->
                while (cursor.moveToNext()) indicators.put(cursor.getString(0), cursor.getLong(1))
            }

            val snapshot =
                JSONObject()
                    .put("storeId", storeId)
                    .put("deviceId", deviceId)
                    .put("batchNo", batchNo)
                    .put("createdAt", createdAt)
                    .put("rowCount", items.length())
                    .put("items", items)
                    .put("indicators", indicators)

            sqlite.setTransactionSuccessful()
            return snapshot
        } finally {
            sqlite.endTransaction()
        }
    }

    private fun queryLong(sql: String): Long = sqlite.query(sql).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    private fun gzip(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }
}
