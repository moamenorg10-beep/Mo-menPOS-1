package com.moamen.pos.util

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * الاتصال بخادم الفترة التجريبية (Google Apps Script داخل Google Sheet).
 * الخادم يسجّل كل جهاز عند أول اتصال ويحتفظ بوقت البداية بتوقيته هو،
 * فلا يفيد العميل مسح بيانات التطبيق أو إعادة تثبيته أو تغيير تاريخ الموبايل.
 *
 * مهم: sync تعمل شبكة، فلا تُستدعى أبداً من الـ Main thread (استعملها داخل Dispatchers.IO).
 */
object TrialServer {
    // يضعهما المالك (رابط النشر المنتهي بـ /exec، والنص السري نفسه الموجود في سكربت جوجل)
    private const val SERVER_URL = "https://script.google.com/macros/s/AKfycbzGR5mVdU77jGE9zL_kLP6WRZ4pjbEJKpFXE2NkJ_XQRtUDizUFIjbDdZWDbspFj0WG/exec"
    private const val SERVER_KEY = "Mo3menPOSTrialSecretKey2026"

    private const val CONNECT_TIMEOUT_MS = 6000
    private const val READ_TIMEOUT_MS = 8000

    fun isConfigured(): Boolean = SERVER_URL.startsWith("https://script.google.com/macros/s/") && !SERVER_KEY.startsWith("PASTE_")

    /** يزامن الفترة التجريبية مع الخادم ويحفظ الرد. يرجع true لو نجحت المزامنة. */
    fun sync(context: Context): Boolean {
        if (!isConfigured()) return false
        var conn: HttpURLConnection? = null
        try {
            val device = URLEncoder.encode(LicenseManager.deviceCode(context), "UTF-8")
            val key = URLEncoder.encode(SERVER_KEY, "UTF-8")
            val c = URL("$SERVER_URL?action=trial&device=$device&key=$key").openConnection() as HttpURLConnection
            conn = c
            c.requestMethod = "GET"
            c.connectTimeout = CONNECT_TIMEOUT_MS
            c.readTimeout = READ_TIMEOUT_MS
            c.instanceFollowRedirects = true
            if (c.responseCode != HttpURLConnection.HTTP_OK) return false
            val body = c.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            if (!json.optBoolean("ok", false)) return false
            return LicenseManager.applyTrialReply(
                context,
                serverNow = json.getLong("now"),
                start = json.getLong("start"),
                end = json.getLong("end"),
            )
        } catch (_: java.io.IOException) {
            return false
        } catch (_: org.json.JSONException) {
            return false
        } catch (_: IllegalArgumentException) {
            return false
        } catch (_: SecurityException) {
            return false
        } finally {
            conn?.disconnect()
        }
    }
}
