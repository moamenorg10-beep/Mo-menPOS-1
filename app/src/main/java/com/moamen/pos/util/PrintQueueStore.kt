package com.moamen.pos.util

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * طابور الطباعة على الجهاز: فهرس السجلات (JSON صغير في `momen_pos_printer_prefs`) وبايتات كل مستند فاشل
 * في ملف لوحده تحت `filesDir/print_queue`. خاص بالجهاز: مش في قاعدة البيانات ولا النسخ الاحتياطي.
 * التقليم بيحصل مع كل كتابة ([PrintQueueRules.trim]) ومعاه حذف بايتات المحذوف واليتيم.
 */
object PrintQueueStore {
    private const val KEY_QUEUE = "printQueue"
    private const val DIR_NAME = "print_queue"

    fun newJobId(): String {
        val raw = UUID.randomUUID().toString().replace("-", "")
        return "j_" + raw.take(12)
    }

    @Synchronized
    fun load(context: Context): List<PrintJobRecord> {
        val prefs = context.getSharedPreferences(PrinterSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        return decode(prefs.getString(KEY_QUEUE, null))
    }

    /** بيسجّل مستند فاشل مع بايتاته علشان يتعاد طباعته. لو تخزين البايتات فشل بيتسجّل من غير إمكانية إعادة (البايتات null). */
    @Synchronized
    fun addFailed(
        context: Context,
        record: PrintJobRecord,
        bytes: ByteArray,
    ) {
        writeBytes(context, record.id, bytes)
        persist(context, listOf(record) + load(context))
    }

    @Synchronized
    fun addDone(
        context: Context,
        record: PrintJobRecord,
    ) {
        persist(context, listOf(record) + load(context))
    }

    @Synchronized
    fun readBytes(
        context: Context,
        id: String,
    ): ByteArray? {
        if (!PrintQueueRules.isSafeId(id)) return null
        val file = File(queueDir(context), "$id.bin")
        return try {
            if (file.isFile) file.readBytes() else null
        } catch (_: IOException) {
            null
        }
    }

    /** المستند اتطبع (إعادة طباعة ناجحة): بيتحوّل لـ «تمت» وبايتاته بتتحذف. */
    @Synchronized
    fun markDone(
        context: Context,
        id: String,
    ) {
        persist(
            context,
            load(context).map { if (it.id == id) it.copy(status = PrintJobStatus.DONE, error = "") else it },
        )
    }

    /** إعادة الطباعة فشلت: بيفضل في الطابور بآخر سبب. */
    @Synchronized
    fun markFailed(
        context: Context,
        id: String,
        error: String,
    ) {
        persist(context, load(context).map { if (it.id == id) it.copy(error = error) else it })
    }

    /** حذف مستند من الطابور (تجاهل) مع بايتاته. */
    @Synchronized
    fun remove(
        context: Context,
        id: String,
    ) {
        persist(context, load(context).filter { it.id != id })
    }

    private fun persist(
        context: Context,
        records: List<PrintJobRecord>,
    ) {
        val trimmed = PrintQueueRules.trim(records)
        val prefs = context.getSharedPreferences(PrinterSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_QUEUE, encode(trimmed.kept)) }
        // بايتات المستند محتاجها بس لو لسه فاشل؛ أي ملف غير كده (تمّت أو اتحذفت أو يتيم) بيتحذف
        val failed = trimmed.kept.filter { it.status == PrintJobStatus.FAILED }
        val needed = failed.map { it.id }.toSet()
        queueDir(context).listFiles()?.forEach { file ->
            if (file.name.removeSuffix(".bin") !in needed) file.delete()
        }
    }

    private fun writeBytes(
        context: Context,
        id: String,
        bytes: ByteArray,
    ) {
        try {
            val dir = queueDir(context)
            if (!dir.isDirectory) dir.mkdirs()
            File(dir, "$id.bin").writeBytes(bytes)
        } catch (_: IOException) {
            // مفيش مساحة أو مشكلة تخزين: السجل بيتسجّل والإعادة هترجع «البايتات مش موجودة»
        }
    }

    private fun queueDir(context: Context): File = File(context.filesDir, DIR_NAME)

    internal fun encode(records: List<PrintJobRecord>): String {
        val array = JSONArray()
        for (r in records) {
            array.put(
                JSONObject()
                    .put("id", r.id)
                    .put("docType", r.docType.name)
                    .put("stationId", r.stationId)
                    .put("stationName", r.stationName)
                    .put("createdAt", r.createdAt)
                    .put("status", r.status.name)
                    .put("error", r.error)
                    .put("viaFallback", r.viaFallback),
            )
        }
        return array.toString()
    }

    internal fun decode(json: String?): List<PrintJobRecord> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val out = mutableListOf<PrintJobRecord>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                val docType = PrintDocType.entries.firstOrNull { it.name == o.optString("docType", "") } ?: continue
                val status = PrintJobStatus.entries.firstOrNull { it.name == o.optString("status", "") } ?: continue
                if (!PrintQueueRules.isSafeId(id)) continue
                out +=
                    PrintJobRecord(
                        id = id,
                        docType = docType,
                        stationId = o.optString("stationId", PrintStation.DEFAULT_ID),
                        stationName = o.optString("stationName", ""),
                        createdAt = o.optLong("createdAt", 0L),
                        status = status,
                        error = o.optString("error", ""),
                        viaFallback = o.optBoolean("viaFallback", false),
                    )
            }
            out
        } catch (_: JSONException) {
            emptyList()
        }
    }
}
