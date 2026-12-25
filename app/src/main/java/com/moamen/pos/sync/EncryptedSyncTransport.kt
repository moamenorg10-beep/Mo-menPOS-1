package com.moamen.pos.sync

import java.io.IOException
import java.security.GeneralSecurityException

private const val GZIP_FIRST: Byte = 0x1f
private const val GZIP_SECOND: Byte = 0x8b.toByte()

/** رسائل تصل للمستخدم كخطأ مزامنة (من strings.xml). */
class SyncCipherMessages(
    val plainRejected: String,
    val passwordNeeded: String,
    val wrongPassword: String,
    val passwordUnreadable: String,
)

/**
 * يشفّر كل ما يُرفع ويفك كل ما يُنزَّل حين توجد كلمة مرور مزامنة، فلا يتغير شيء في بقية المزامنة.
 *
 * مع وجود كلمة مرور تُرفض الدفعات واللقطات غير المشفرة (gzip صريح)، حتى لا يمكن دسّ دفعة في المجلد.
 * ملف المتجر (JSON صغير من متجر أقدم) يبقى مقروءاً: لا يحمل بيانات، وما بعده لا يُقبل إلا مشفراً.
 */
class EncryptedSyncTransport(
    private val delegate: SyncTransport,
    private val messages: SyncCipherMessages,
    /** null = المزامنة بلا تشفير. */
    private val password: () -> String?,
) : SyncTransport by delegate {
    private var cipher: SyncFileCipher? = null

    override suspend fun uploadFile(
        fileName: String,
        content: ByteArray,
        mimeType: String,
    ): UploadResult {
        val active = activeCipher()
        return delegate.uploadFile(fileName, active?.encrypt(content) ?: content, mimeType)
    }

    override suspend fun downloadFile(fileId: String): Pair<ByteArray, Long?>? {
        val (bytes, serverTime) = delegate.downloadFile(fileId) ?: return null
        return open(bytes) to serverTime
    }

    private fun open(bytes: ByteArray): ByteArray {
        val active = activeCipher()
        return if (SyncFileCipher.isEncrypted(bytes)) decrypt(active, bytes) else acceptPlain(active, bytes)
    }

    private fun decrypt(
        active: SyncFileCipher?,
        bytes: ByteArray,
    ): ByteArray {
        val required = active ?: throw IOException(messages.passwordNeeded)
        return try {
            required.decrypt(bytes)
        } catch (e: GeneralSecurityException) {
            throw IOException(messages.wrongPassword, e)
        }
    }

    /** ملف غير مشفر: مقبول إلا إن كان التشفير مفعّلاً والملف دفعة مضغوطة. */
    private fun acceptPlain(
        active: SyncFileCipher?,
        bytes: ByteArray,
    ): ByteArray {
        if (active != null && isGzip(bytes)) throw IOException(messages.plainRejected)
        return bytes
    }

    /** تعذر قراءة كلمة المرور يوقف العملية، ولا يُرفع شيء صريحاً بالخطأ. */
    private fun activeCipher(): SyncFileCipher? {
        val current =
            try {
                password()
            } catch (e: GeneralSecurityException) {
                throw IOException(messages.passwordUnreadable, e)
            } catch (e: IllegalArgumentException) {
                throw IOException(messages.passwordUnreadable, e)
            } ?: return null
        return synchronized(this) {
            cipher?.takeIf { it.matches(current) } ?: SyncFileCipher(current).also { cipher = it }
        }
    }

    private fun isGzip(bytes: ByteArray): Boolean = bytes.size > 1 && bytes[0] == GZIP_FIRST && bytes[1] == GZIP_SECOND
}
