package com.moamen.pos.util

import android.content.Context
import androidx.core.content.edit
import org.json.JSONException
import org.json.JSONObject

/**
 * تخزين جدول التوجيه ([PrintRoutingTable]) في إعدادات الجهاز (`momen_pos_printer_prefs`) جنب المحطات:
 * الطابعات خاصة بكل جهاز، فما بتدخلش في قاعدة البيانات ولا النسخ الاحتياطي ولا المزامنة.
 * تهيئة المصنع بتمسح الملف فبيرجع الجدول فاضي (كل حاجة على الافتراضية).
 */
object PrintRoutingStore {
    private const val KEY_ROUTING = "printRouting"

    fun load(context: Context): PrintRoutingTable {
        val prefs = context.getSharedPreferences(PrinterSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        return decode(prefs.getString(KEY_ROUTING, null))
    }

    fun save(
        context: Context,
        table: PrintRoutingTable,
    ) {
        val prefs = context.getSharedPreferences(PrinterSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_ROUTING, encode(table)) }
    }

    internal fun encode(table: PrintRoutingTable): String {
        val docs = JSONObject()
        table.docRoutes.forEach { (docType, stationId) -> docs.put(docType.name, stationId) }
        val categories = JSONObject()
        table.categoryRoutes.forEach { (categoryId, stationId) -> categories.put(categoryId.toString(), stationId) }
        return JSONObject()
            .put("docs", docs)
            .put("categories", categories)
            .put("fallback", table.fallbackToDefault)
            .toString()
    }

    /** بيقرا الجدول بتسامح: أي مفتاح أو قيمة تالفة بتتجاهل، و JSON مبوّظ بيرجع جدول فاضي. */
    internal fun decode(json: String?): PrintRoutingTable {
        if (json.isNullOrBlank()) return PrintRoutingTable()
        return try {
            val root = JSONObject(json)
            val docs = mutableMapOf<PrintDocType, String>()
            root.optJSONObject("docs")?.let { o ->
                for (key in o.keys()) {
                    val docType = PrintDocType.entries.firstOrNull { it.name == key } ?: continue
                    val stationId = o.optString(key, "").trim()
                    if (stationId.isNotEmpty() && stationId != PrintStation.DEFAULT_ID) docs[docType] = stationId
                }
            }
            val categories = mutableMapOf<Long, String>()
            root.optJSONObject("categories")?.let { o ->
                for (key in o.keys()) {
                    val categoryId = key.toLongOrNull() ?: continue
                    val stationId = o.optString(key, "").trim()
                    if (stationId.isNotEmpty()) categories[categoryId] = stationId
                }
            }
            PrintRoutingTable(docs, categories, root.optBoolean("fallback", true))
        } catch (_: JSONException) {
            PrintRoutingTable()
        }
    }
}
