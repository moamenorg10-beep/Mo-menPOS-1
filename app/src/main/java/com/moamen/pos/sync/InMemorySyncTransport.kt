package com.moamen.pos.sync

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * محاكي وسيط النقل في الذاكرة لاختبارات الدمج والتزامن بدون Google (المرحلة 5).
 */
class InMemorySyncTransport(
    private var simulatedLatencyMs: Long = 0L,
    private var shouldFailUpload: Boolean = false,
    private var timeDriftMs: Long = 0L,
) : SyncTransport {
    private val files = ConcurrentHashMap<String, InMemoryFile>()
    private val sequence = AtomicLong()

    data class InMemoryFile(
        val id: String,
        val name: String,
        val content: ByteArray,
        val createdTime: Long,
        val sha256: String,
        /** رقم تسلسلي يكسر تعادل [createdTime] ليبقى ترتيب الصفحات ثابتاً كما في Drive. */
        val seq: Long = 0L,
    )

    fun setFailUpload(fail: Boolean) {
        shouldFailUpload = fail
    }

    fun setTimeDrift(drift: Long) {
        timeDriftMs = drift
    }

    private fun currentServerTime(): Long = System.currentTimeMillis() + timeDriftMs

    override suspend fun listFiles(
        prefix: String?,
        pageSize: Int,
        pageToken: String?,
    ): ListFilesResult {
        if (simulatedLatencyMs > 0) kotlinx.coroutines.delay(simulatedLatencyMs)

        var matched = files.values.toList()
        if (!prefix.isNullOrEmpty()) {
            matched = matched.filter { it.name.startsWith(prefix) }
        }
        matched = matched.sortedWith(compareBy<InMemoryFile> { it.createdTime }.thenBy { it.seq })

        val startIndex = pageToken?.toIntOrNull() ?: 0
        val endIndex = (startIndex + pageSize).coerceAtMost(matched.size)
        val pagedList = if (startIndex < matched.size) matched.subList(startIndex, endIndex) else emptyList()

        val nextToken = if (endIndex < matched.size) endIndex.toString() else null
        val remoteFiles =
            pagedList.map {
                RemoteFileInfo(
                    id = it.id,
                    name = it.name,
                    size = it.content.size.toLong(),
                    createdTime = it.createdTime,
                    sha256Checksum = it.sha256,
                )
            }
        return ListFilesResult(remoteFiles, nextToken, currentServerTime())
    }

    override suspend fun getFileByName(fileName: String): RemoteFileInfo? {
        if (simulatedLatencyMs > 0) kotlinx.coroutines.delay(simulatedLatencyMs)
        val file = files.values.firstOrNull { it.name == fileName } ?: return null
        return RemoteFileInfo(
            id = file.id,
            name = file.name,
            size = file.content.size.toLong(),
            createdTime = file.createdTime,
            sha256Checksum = file.sha256,
        )
    }

    override suspend fun findFilesByName(fileName: String): List<RemoteFileInfo> {
        if (simulatedLatencyMs > 0) kotlinx.coroutines.delay(simulatedLatencyMs)
        return files.values
            .filter { it.name == fileName }
            .sortedWith(compareBy<InMemoryFile> { it.createdTime }.thenBy { it.seq })
            .map {
                RemoteFileInfo(
                    id = it.id,
                    name = it.name,
                    size = it.content.size.toLong(),
                    createdTime = it.createdTime,
                    sha256Checksum = it.sha256,
                )
            }
    }

    override suspend fun uploadFile(
        fileName: String,
        content: ByteArray,
        mimeType: String,
    ): UploadResult {
        if (simulatedLatencyMs > 0) kotlinx.coroutines.delay(simulatedLatencyMs)
        if (shouldFailUpload) {
            throw java.io.IOException("Simulated network upload failure")
        }

        val fileId = "file_${UUID.randomUUID()}"
        val sha256 =
            java.security.MessageDigest
                .getInstance("SHA-256")
                .digest(content)
                .joinToString("") { "%02x".format(it) }

        val inMemory =
            InMemoryFile(
                id = fileId,
                name = fileName,
                content = content.copyOf(),
                createdTime = currentServerTime(),
                sha256 = sha256,
                seq = sequence.incrementAndGet(),
            )
        files[fileId] = inMemory
        return UploadResult(fileId, currentServerTime())
    }

    override suspend fun downloadFile(fileId: String): Pair<ByteArray, Long?>? {
        if (simulatedLatencyMs > 0) kotlinx.coroutines.delay(simulatedLatencyMs)
        val file = files[fileId] ?: return null
        return Pair(file.content.copyOf(), currentServerTime())
    }

    override suspend fun deleteFile(fileId: String): Boolean {
        if (simulatedLatencyMs > 0) kotlinx.coroutines.delay(simulatedLatencyMs)
        return files.remove(fileId) != null
    }
}
