package com.moamen.pos.util

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/**
 * تخزين محطات الطباعة الإضافية في إعدادات الجهاز (نفس ملف `momen_pos_printer_prefs` بتاع الطابعة الحالية)
 * لأن الطابعة خاصة بكل جهاز، فما بتدخلش في قاعدة البيانات ولا النسخ الاحتياطي ولا المزامنة.
 *
 * المحطة الافتراضية مش متخزنة هنا: بتتبني دايماً من إعدادات الطابعة الحالية ([PrintStation.fromSettings])
 * فبتتولّد من جديد لو الإعدادات اتمسحت (تهيئة المصنع بتمسح الملف كله).
 * القائمة الإضافية بتتجاهلها الطباعة كلها طول ما زر «محطات الطباعة المتعددة» مقفول.
 */
object PrintStationStore {
    private const val KEY_STATIONS = "printStations"

    /** المحطات الإضافية المحفوظة، بعد تنقية أي قيمة تالفة (ما بتفشلش لو الـ JSON اتبوّظ). */
    fun loadExtras(context: Context): List<PrintStation> {
        val prefs = context.getSharedPreferences(PrinterSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        return decode(prefs.getString(KEY_STATIONS, null))
    }

    /** بيحفظ [extras] بعد التنقية (الافتراضي والمكرر والتالف بيتشالوا، والعدد بيتقصّ للحد الأقصى). */
    fun saveExtras(
        context: Context,
        extras: List<PrintStation>,
    ) {
        val prefs = context.getSharedPreferences(PrinterSettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_STATIONS, encode(sanitize(extras))) }
    }

    /**
     * كل المحطات المتاحة للطباعة: الافتراضية أولاً، ثم الإضافية لو الميزة مفعّلة.
     * الميزة مقفولة = الافتراضية بس (السلوك الحالي). محطات A4 ([PrintStation.isA4]) ما بتظهرش غير لو زر
     * «الطباعة على A4» مفعّل كمان، وبتفضل متخزنة لو الزر اتقفل (مفيش فقد بيانات).
     */
    fun allStations(
        context: Context,
        settings: PrinterSettings,
    ): List<PrintStation> {
        val default = PrintStation.fromSettings(settings)
        if (!AppSettingsManager.isMultiPrintStationsEnabled(context)) return listOf(default)
        val a4Enabled = AppSettingsManager.isA4PrintingEnabled(context)
        return listOf(default) + loadExtras(context).filter { a4Enabled || !it.isA4 }
    }

    /** معرّف جديد لمحطة إضافية (مش ممكن يساوي [PrintStation.DEFAULT_ID]). */
    fun newStationId(): String = "st_" + UUID.randomUUID().toString().take(8)

    internal fun sanitize(stations: List<PrintStation>): List<PrintStation> {
        val seen = mutableSetOf(PrintStation.DEFAULT_ID)
        val clean = mutableListOf<PrintStation>()
        for (raw in stations) {
            val id = raw.id.trim()
            if (id.isEmpty() || !seen.add(id)) continue
            if (raw.connectionType !in PrintStationRules.SUPPORTED_CONNECTIONS) continue
            clean +=
                raw.copy(
                    id = id,
                    name = raw.name.trim(),
                    networkPort = raw.networkPort.takeIf { it in 1..65535 } ?: 9100,
                    paperWidth = PrintStationRules.paperFor(raw.connectionType, raw.paperWidth),
                )
            if (clean.size >= PrintStationRules.MAX_EXTRA_STATIONS) break
        }
        return clean
    }

    internal fun encode(stations: List<PrintStation>): String {
        val array = JSONArray()
        for (s in stations) {
            array.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("connectionType", s.connectionType)
                    .put("bluetoothDeviceName", s.bluetoothDeviceName)
                    .put("bluetoothMacAddress", s.bluetoothMacAddress)
                    .put("networkIpAddress", s.networkIpAddress)
                    .put("networkPort", s.networkPort)
                    .put("paperWidth", s.paperWidth),
            )
        }
        return array.toString()
    }

    internal fun decode(json: String?): List<PrintStation> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val parsed = mutableListOf<PrintStation>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                parsed +=
                    PrintStation(
                        id = o.optString("id", ""),
                        name = o.optString("name", ""),
                        connectionType = o.optString("connectionType", ""),
                        bluetoothDeviceName = o.optString("bluetoothDeviceName", ""),
                        bluetoothMacAddress = o.optString("bluetoothMacAddress", ""),
                        networkIpAddress = o.optString("networkIpAddress", ""),
                        networkPort = o.optInt("networkPort", 9100),
                        paperWidth = o.optInt("paperWidth", 80),
                    )
            }
            sanitize(parsed)
        } catch (_: JSONException) {
            emptyList()
        }
    }
}
