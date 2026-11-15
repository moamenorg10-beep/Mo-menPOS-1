package com.moamen.pos.sync

import com.moamen.pos.util.AppDateFormatter
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.*

/**
 * معلومات ملف على Drive أو في الذاكرة.
 */
data class RemoteFileInfo(
    val id: String,
    val name: String,
    val size: Long,
    val createdTime: Long,
    val sha256Checksum: String? = null,
)

data class ListFilesResult(
    val files: List<RemoteFileInfo>,
    val nextPageToken: String? = null,
    val serverTimeMs: Long? = null,
)

data class UploadResult(
    val fileId: String,
    val serverTimeMs: Long? = null,
)

/**
 * واجهة وسيط النقل (المرحلة 5 من خطة المزامنة).
 */
interface SyncTransport {
    suspend fun listFiles(
        prefix: String? = null,
        pageSize: Int = 100,
        pageToken: String? = null,
    ): ListFilesResult

    suspend fun getFileByName(fileName: String): RemoteFileInfo?

    /**
     * كل الملفات التي اسمها يطابق [fileName] تماماً. قد يوجد أكثر من ملف بالاسم نفسه لأن Drive لا يمنع
     * تكرار الأسماء. على خلاف [getFileByName] يجب أن ترمي التنفيذات الفعلية IOException عند أي فشل
     * (شبكة أو صلاحية)، فلا تُفهم «تعذّر الاستعلام» على أنه «الملف غير موجود».
     */
    suspend fun findFilesByName(fileName: String): List<RemoteFileInfo> = listFiles(prefix = fileName, pageSize = 100).files.filter { it.name == fileName }

    suspend fun uploadFile(
        fileName: String,
        content: ByteArray,
        mimeType: String = "application/gzip",
    ): UploadResult

    suspend fun downloadFile(fileId: String): Pair<ByteArray, Long?>?

    suspend fun deleteFile(fileId: String): Boolean
}

/** خطأ HTTP من Drive مع رمز الاستجابة، ليحدد [DriveSyncTransport] هل تُعاد المحاولة. */
class DriveHttpException(
    val code: Int,
    message: String,
) : java.io.IOException(message) {
    /** 403 يأتي لحد المعدّل (يُعاد) ولنقص الصلاحية (لا يُعاد)؛ يُميَّز بسبب الخطأ في جسم الرد. */
    val isRateLimit: Boolean get() = message?.contains("RateLimitExceeded", ignoreCase = true) == true
}

/** يهرّب النص ليوضع بين علامتي اقتباس مفردتين داخل استعلام Drive. */
internal fun escapeDriveQueryLiteral(value: String): String = value.replace("\\", "\\\\").replace("'", "\\'")

private const val DRIVE_MAX_RETRIES = 4
private const val DRIVE_BACKOFF_BASE_MS = 1000L

/**
 * وسيط النقل الفعلي عبر Google Drive REST API v3 ومجلد appDataFolder.
 *
 * يعيد المحاولة بتأخير تصاعدي (1، 2، 4، 8 ثوانٍ) عند 429 و403 الخاص بحد المعدّل (rateLimitExceeded) و5xx فقط؛
 * أما 403 لنقص الصلاحية فيُرمى فوراً.
 * أخطاء الشبكة لا تُعاد هنا، لأن الدورة التالية تعيد المحاولة بالبايتات نفسها.
 *
 * [clock] اختياري: يُمرَّر نفس الكائن الذي يستعمله [SyncCoordinator]، ليُسجَّل منه وقت الخادم
 * لردود [findFilesByName] لأنها لا تُرجع وقتاً.
 */
class DriveSyncTransport(
    private val getAccessToken: suspend () -> String?,
    private val clock: ClockOffsetCalculator? = null,
) : SyncTransport {
    private val baseUrl = "https://www.googleapis.com/drive/v3/files"
    private val uploadUrl = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"

    override suspend fun listFiles(
        prefix: String?,
        pageSize: Int,
        pageToken: String?,
    ): ListFilesResult = withDriveRetry { listFilesOnce(prefix, pageSize, pageToken) }

    private suspend fun listFilesOnce(
        prefix: String?,
        pageSize: Int,
        pageToken: String?,
    ): ListFilesResult {
        val token = getAccessToken() ?: throw java.io.IOException("Missing Drive access token")
        var query = "'appDataFolder' in parents and trashed = false"
        if (!prefix.isNullOrEmpty()) {
            query += " and name contains '${escapeDriveQueryLiteral(prefix)}'"
        }

        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        var urlStr = "$baseUrl?spaces=appDataFolder&q=$encodedQuery&pageSize=$pageSize&orderBy=createdTime&fields=nextPageToken,files(id,name,size,createdTime)"
        if (!pageToken.isNullOrEmpty()) {
            urlStr += "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}"
        }

        val conn =
            (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 10000
                readTimeout = 15000
            }

        val responseCode = conn.responseCode
        val serverTime = parseDateHeader(conn.getHeaderField("Date"))

        if (responseCode !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            conn.disconnect()
            throw DriveHttpException(responseCode, "Drive listFiles error $responseCode: $err")
        }

        val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val json = JSONObject(jsonStr)
        val nextPageToken = json.optString("nextPageToken").takeIf { it.isNotEmpty() }
        val filesArray = json.optJSONArray("files") ?: JSONArray()
        val list = mutableListOf<RemoteFileInfo>()

        for (i in 0 until filesArray.length()) {
            val f = filesArray.getJSONObject(i)
            val createdTimeStr = f.optString("createdTime")
            val createdTimeMs = parseRfc3339(createdTimeStr)
            list.add(
                RemoteFileInfo(
                    id = f.optString("id"),
                    name = f.optString("name"),
                    size = f.optLong("size", 0L),
                    createdTime = createdTimeMs,
                ),
            )
        }

        return ListFilesResult(list, nextPageToken, serverTime)
    }

    override suspend fun getFileByName(fileName: String): RemoteFileInfo? = withDriveRetry { getFileByNameOnce(fileName) }

    private suspend fun getFileByNameOnce(fileName: String): RemoteFileInfo? {
        val token = getAccessToken() ?: throw java.io.IOException("Missing Drive access token")
        val query = "'appDataFolder' in parents and trashed = false and name = '${escapeDriveQueryLiteral(fileName)}'"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val urlStr = "$baseUrl?spaces=appDataFolder&q=$encodedQuery&pageSize=1&fields=files(id,name,size,createdTime)"

        val conn =
            (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 10000
                readTimeout = 15000
            }

        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            conn.disconnect()
            throw DriveHttpException(code, "Drive getFileByName error $code: $err")
        }

        val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val filesArray = JSONObject(jsonStr).optJSONArray("files") ?: JSONArray()
        if (filesArray.length() == 0) return null

        val f = filesArray.getJSONObject(0)
        return RemoteFileInfo(
            id = f.optString("id"),
            name = f.optString("name"),
            size = f.optLong("size", 0L),
            createdTime = parseRfc3339(f.optString("createdTime")),
        )
    }

    override suspend fun findFilesByName(fileName: String): List<RemoteFileInfo> = withDriveRetry { findFilesByNameOnce(fileName) }

    private suspend fun findFilesByNameOnce(fileName: String): List<RemoteFileInfo> {
        val token = getAccessToken() ?: throw java.io.IOException("Missing Drive access token")
        val query = "'appDataFolder' in parents and trashed = false and name = '${escapeDriveQueryLiteral(fileName)}'"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val urlStr = "$baseUrl?spaces=appDataFolder&q=$encodedQuery&pageSize=100&fields=files(id,name,size,createdTime)"

        val requestStart = System.currentTimeMillis()
        val conn =
            (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 10000
                readTimeout = 15000
            }

        val responseCode = conn.responseCode
        recordServerTime(requestStart, conn.getHeaderField("Date"))
        if (responseCode !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            conn.disconnect()
            throw DriveHttpException(responseCode, "Drive findFilesByName error $responseCode: $err")
        }

        val jsonStr = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val filesArray = JSONObject(jsonStr).optJSONArray("files") ?: JSONArray()
        val list = mutableListOf<RemoteFileInfo>()
        for (i in 0 until filesArray.length()) {
            val f = filesArray.getJSONObject(i)
            if (f.optString("name") != fileName) continue
            list.add(
                RemoteFileInfo(
                    id = f.optString("id"),
                    name = f.optString("name"),
                    size = f.optLong("size", 0L),
                    createdTime = parseRfc3339(f.optString("createdTime")),
                ),
            )
        }
        return list.sortedBy { it.createdTime }
    }

    override suspend fun uploadFile(
        fileName: String,
        content: ByteArray,
        mimeType: String,
    ): UploadResult = withDriveRetry { uploadFileOnce(fileName, content, mimeType) }

    private suspend fun uploadFileOnce(
        fileName: String,
        content: ByteArray,
        mimeType: String,
    ): UploadResult {
        val token = getAccessToken() ?: throw java.io.IOException("Missing Drive access token")

        val boundary = "====" + UUID.randomUUID().toString() + "===="
        val conn =
            (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/related; boundary=\"$boundary\"")
                connectTimeout = 15000
                readTimeout = 20000
            }

        val metadataJson =
            JSONObject().apply {
                put("name", fileName)
                put("parents", JSONArray().put("appDataFolder"))
            }

        val out = ByteArrayOutputStream()
        val lineEnd = "\r\n"
        out.write(("--$boundary$lineEnd").toByteArray(StandardCharsets.UTF_8))
        out.write(("Content-Type: application/json; charset=UTF-8$lineEnd$lineEnd").toByteArray(StandardCharsets.UTF_8))
        out.write(metadataJson.toString().toByteArray(StandardCharsets.UTF_8))
        out.write(("$lineEnd--$boundary$lineEnd").toByteArray(StandardCharsets.UTF_8))
        out.write(("Content-Type: $mimeType$lineEnd$lineEnd").toByteArray(StandardCharsets.UTF_8))
        out.write(content)
        out.write(("$lineEnd--$boundary--$lineEnd").toByteArray(StandardCharsets.UTF_8))

        conn.outputStream.use { it.write(out.toByteArray()) }

        val responseCode = conn.responseCode
        val serverTime = parseDateHeader(conn.getHeaderField("Date"))

        if (responseCode !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            conn.disconnect()
            throw DriveHttpException(responseCode, "Drive upload error $responseCode: $err")
        }

        val respStr = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val fileId = JSONObject(respStr).optString("id")
        return UploadResult(fileId, serverTime)
    }

    override suspend fun downloadFile(fileId: String): Pair<ByteArray, Long?>? = withDriveRetry { downloadFileOnce(fileId) }

    private suspend fun downloadFileOnce(fileId: String): Pair<ByteArray, Long?>? {
        val token = getAccessToken() ?: throw java.io.IOException("Missing Drive access token")
        val urlStr = "$baseUrl/$fileId?alt=media"

        val conn =
            (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 15000
                readTimeout = 30000
            }

        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            conn.disconnect()
            if (code == 404) return null
            throw DriveHttpException(code, "Drive download error $code: $err")
        }

        val serverTime = parseDateHeader(conn.getHeaderField("Date"))
        val data = conn.inputStream.use { it.readBytes() }
        conn.disconnect()
        return Pair(data, serverTime)
    }

    override suspend fun deleteFile(fileId: String): Boolean = withDriveRetry { deleteFileOnce(fileId) }

    private suspend fun deleteFileOnce(fileId: String): Boolean {
        val token = getAccessToken() ?: throw java.io.IOException("Missing Drive access token")
        val urlStr = "$baseUrl/$fileId"

        val conn =
            (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 10000
                readTimeout = 15000
            }

        val code = conn.responseCode
        conn.disconnect()
        if (code == 404) return false
        if (code !in 200..299) throw DriveHttpException(code, "Drive delete error $code")
        return true
    }

    /**
     * يعيد تنفيذ [block] عند أخطاء Drive العابرة (429، 403 لحد المعدّل، 5xx) بتأخير تصاعدي.
     * أي خطأ آخر يُرمى فوراً.
     */
    private suspend fun <T> withDriveRetry(block: suspend () -> T): T {
        for (attempt in 0..DRIVE_MAX_RETRIES) {
            try {
                return block()
            } catch (e: DriveHttpException) {
                val retryable = e.code == 429 || (e.code == 403 && e.isRateLimit) || e.code in 500..599
                if (!retryable || attempt == DRIVE_MAX_RETRIES) throw e
                kotlinx.coroutines.delay(DRIVE_BACKOFF_BASE_MS shl attempt)
            }
        }
        throw IllegalStateException("unreachable: retry loop always returns or throws")
    }

    /** يسجّل قياس وقت الخادم من ترويسة Date للطلبات التي لا تُرجع وقتاً في نتيجتها. */
    private fun recordServerTime(
        requestStartMs: Long,
        dateHeader: String?,
    ) {
        val serverTime = parseDateHeader(dateHeader) ?: return
        val end = System.currentTimeMillis()
        clock?.recordSample(end - requestStartMs, serverTime, end)
    }

    private fun parseDateHeader(dateStr: String?): Long? {
        if (dateStr.isNullOrEmpty()) return null
        return try {
            AppDateFormatter("EEE, dd MMM yyyy HH:mm:ss z", Locale.US).parseToEpochMillis(dateStr)
        } catch (_: java.time.DateTimeException) {
            null
        }
    }

    private fun parseRfc3339(dateStr: String?): Long {
        if (dateStr.isNullOrEmpty()) return System.currentTimeMillis()
        return try {
            AppDateFormatter("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US, AppDateFormatter.UTC).parseToEpochMillis(dateStr)
                ?: System.currentTimeMillis()
        } catch (_: java.time.DateTimeException) {
            System.currentTimeMillis()
        }
    }
}
