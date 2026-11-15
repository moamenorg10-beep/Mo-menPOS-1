package com.moamen.pos

import com.moamen.pos.sync.ClockOffsetCalculator
import com.moamen.pos.sync.DriveHttpException
import com.moamen.pos.sync.DriveSyncTransport
import com.moamen.pos.sync.InMemorySyncTransport
import com.moamen.pos.sync.escapeDriveQueryLiteral
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncTransportStage5Test {
    @Test
    fun inMemoryTransport_uploadDownloadListDelete() =
        runBlocking {
            val transport = InMemorySyncTransport()
            val data = "test batch content".toByteArray(Charsets.UTF_8)

            // رفع
            val uploadRes = transport.uploadFile("log_dev1_00000001.json.gz", data)
            assertNotNull(uploadRes.fileId)
            assertNotNull(uploadRes.serverTimeMs)

            // سرد الملفات
            val listRes = transport.listFiles("log_dev1")
            assertEquals(1, listRes.files.size)
            assertEquals("log_dev1_00000001.json.gz", listRes.files[0].name)
            assertEquals(data.size.toLong(), listRes.files[0].size)

            // جلب بالاسم
            val fileByName = transport.getFileByName("log_dev1_00000001.json.gz")
            assertNotNull(fileByName)
            assertEquals(uploadRes.fileId, fileByName!!.id)

            // تنزيل
            val downloadRes = transport.downloadFile(uploadRes.fileId)
            assertNotNull(downloadRes)
            assertArrayEquals(data, downloadRes!!.first)

            // حذف
            val deleted = transport.deleteFile(uploadRes.fileId)
            assertTrue(deleted)
            val listAfter = transport.listFiles("log_dev1")
            assertEquals(0, listAfter.files.size)
        }

    @Test
    fun inMemoryTransport_simulatedFailure_throwsIoException() =
        runBlocking {
            val transport = InMemorySyncTransport()
            transport.setFailUpload(true)

            try {
                transport.uploadFile("fail.json.gz", ByteArray(10))
                fail("Expected IOException")
            } catch (e: java.io.IOException) {
                assertTrue(e.message?.contains("Simulated") == true)
            }
        }

    @Test
    fun clockOffsetCalculator_measuresMedianOffsetAndIgnoresSlowRequests() {
        val calc = ClockOffsetCalculator()
        val localNow = 1000000L

        // عينة 1: زمن 200 مللي ثانية، وقت الخادم متقدم 5000 مللي ثانية
        calc.recordSample(requestDurationMs = 200L, serverTimeMs = localNow + 5000L, localTimeMs = localNow)

        // عينة 2: زمن 400 مللي ثانية، فرق 5200
        calc.recordSample(requestDurationMs = 400L, serverTimeMs = localNow + 5200L, localTimeMs = localNow)

        // عينة 3: طلب بطيء استغرق 3500 مللي ثانية (أكبر من 3000) -> يجب إهماله!
        calc.recordSample(requestDurationMs = 3500L, serverTimeMs = localNow + 20000L, localTimeMs = localNow)

        val median = calc.getMedianOffset()
        assertNotNull(median)
        // الوسيط بين (5000 + 100) و (5200 + 200) = ~5200
        assertTrue("Offset should be around 5100-5400, got $median", median!! in 5000L..5500L)
    }

    @Test
    fun inMemoryTransport_paginationWorks() =
        runBlocking {
            val transport = InMemorySyncTransport()
            for (i in 1..25) {
                transport.uploadFile("log_dev1_${String.format("%08d", i)}.json.gz", ByteArray(i))
            }

            // صفحة 1 (10 عناصر)
            val page1 = transport.listFiles(prefix = "log_dev1", pageSize = 10)
            assertEquals(10, page1.files.size)
            assertNotNull(page1.nextPageToken)

            // صفحة 2 (10 عناصر)
            val page2 = transport.listFiles(prefix = "log_dev1", pageSize = 10, pageToken = page1.nextPageToken)
            assertEquals(10, page2.files.size)
            assertNotNull(page2.nextPageToken)

            // صفحة 3 (5 عناصر أخيرة)
            val page3 = transport.listFiles(prefix = "log_dev1", pageSize = 10, pageToken = page2.nextPageToken)
            assertEquals(5, page3.files.size)
            assertNull(page3.nextPageToken)
        }

    @Test
    fun inMemoryTransport_sameCreatedTime_keepsUploadOrderAcrossPages() =
        runBlocking {
            val transport = InMemorySyncTransport()
            val names = (1..30).map { "log_dev1_${String.format("%08d", it)}.json.gz" }
            names.forEach { transport.uploadFile(it, ByteArray(1)) }

            val seen = mutableListOf<String>()
            var token: String? = null
            do {
                val page = transport.listFiles(prefix = "log_dev1", pageSize = 7, pageToken = token)
                seen += page.files.map { it.name }
                token = page.nextPageToken
            } while (token != null)

            // الأسماء تتكرر ولا تضيع، والترتيب هو ترتيب الرفع حتى لو تساوى createdTime
            assertEquals(names, seen)
        }

    @Test
    fun escapeDriveQueryLiteral_escapesQuotesAndBackslashes() {
        assertEquals("plain.json", escapeDriveQueryLiteral("plain.json"))
        assertEquals("it\\'s", escapeDriveQueryLiteral("it's"))
        assertEquals("a\\\\b", escapeDriveQueryLiteral("a\\b"))
    }

    @Test
    fun driveHttpException_only403RateLimitIsRetryable() {
        val rate = DriveHttpException(403, "error 403: {\"reason\": \"userRateLimitExceeded\"}")
        val permission = DriveHttpException(403, "error 403: {\"reason\": \"insufficientFilePermissions\"}")
        assertTrue(rate.isRateLimit)
        assertFalse(permission.isRateLimit)
    }

    @Test
    fun driveTransport_missingToken_throwsIoExceptionInsteadOfLookingLikeNotFound() =
        runBlocking {
            val transport = DriveSyncTransport(getAccessToken = { null })
            val calls: List<suspend () -> Unit> =
                listOf(
                    { transport.listFiles() },
                    { transport.getFileByName("store.json") },
                    { transport.findFilesByName("store.json") },
                    { transport.uploadFile("x.json.gz", ByteArray(1)) },
                    { transport.downloadFile("id") },
                    { transport.deleteFile("id") },
                )
            for (call in calls) {
                try {
                    call()
                    fail("Expected IOException for a missing token")
                } catch (e: java.io.IOException) {
                    assertTrue(e.message?.contains("token") == true)
                }
            }
        }
}
