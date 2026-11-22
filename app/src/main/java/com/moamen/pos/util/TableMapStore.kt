package com.moamen.pos.util

import android.content.Context
import androidx.core.content.edit
import com.moamen.pos.data.model.TableDef
import com.moamen.pos.data.model.TableMapRules
import com.moamen.pos.data.model.TableShape
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * تخزين خريطة الطاولات (الأرقام والأشكال وعدد المقاعد والحجز اليدوي) في إعدادات الجهاز، زي محطات الطباعة:
 * خاصة بكل جهاز، فما بتدخلش في قاعدة البيانات ولا النسخ الاحتياطي ولا المزامنة. تهيئة المصنع بتمسحها
 * (`BackupOperations`). الطلب المفتوح فضل هو المصدر الوحيد لحالة «مشغولة»؛ الخريطة بتحدد الشكل والحجز بس.
 */
object TableMapStore {
    const val PREFS_NAME = "momen_pos_table_map_prefs"
    private const val KEY_TABLES = "tables"

    /** الطاولات المحفوظة بعد التنقية (ما بتفشلش لو الـ JSON اتبوّظ). */
    fun load(context: Context): List<TableDef> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return decode(prefs.getString(KEY_TABLES, null))
    }

    /** بيحفظ [tables] بعد التنقية وبيرجّع اللي اتحفظ فعلاً. */
    fun save(
        context: Context,
        tables: List<TableDef>,
    ): List<TableDef> {
        val clean = TableMapRules.sanitize(tables)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putString(KEY_TABLES, encode(clean)) }
        return clean
    }

    internal fun encode(tables: List<TableDef>): String {
        val array = JSONArray()
        for (t in tables) {
            array.put(
                JSONObject()
                    .put("number", t.number)
                    .put("shape", t.shape)
                    .put("seats", t.seats)
                    .put("reserved", t.reserved),
            )
        }
        return array.toString()
    }

    internal fun decode(json: String?): List<TableDef> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val parsed = mutableListOf<TableDef>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                parsed +=
                    TableDef(
                        number = o.optString("number", ""),
                        shape = o.optString("shape", TableShape.SQUARE),
                        seats = o.optInt("seats", TableMapRules.DEFAULT_SEATS),
                        reserved = o.optBoolean("reserved", false),
                    )
            }
            TableMapRules.sanitize(parsed)
        } catch (_: JSONException) {
            emptyList()
        }
    }
}
