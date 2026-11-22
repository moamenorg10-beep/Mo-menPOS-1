package com.moamen.pos.util.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import kotlin.coroutines.resume

/** طابعة أعلنت عن نفسها في الشبكة (mDNS): [ip] عنوانها، و[name] اسمها المعلن، و[serviceType] نوع الخدمة (`_ipp._tcp.` مثلاً). */
data class NsdPrinterHit(
    val ip: String,
    val name: String,
    val serviceType: String,
)

/**
 * بيستمع لإعلانات الطابعات في الشبكة المحلية (mDNS/DNS-SD): الطباعة الخام `_pdl-datastream` وLPD `_printer` وIPP `_ipp`.
 * IPP علامة على طابعة مكتبية، والاسم المعلن بيساعد في التخمين والتسمية. الحل (resolve) واحدة ورا التانية لأن أندرويد
 * قبل 14 بيرفض حلّين في نفس الوقت.
 */
class NsdPrinterBrowser(
    private val context: Context,
) {
    /** بيسمع [windowMs] ميلي ثانية ويبعت كل طابعة اتحلّت لـ [onHit]. مش بيفشل لو الخدمة مش متاحة. */
    suspend fun browse(
        windowMs: Long,
        onHit: suspend (NsdPrinterHit) -> Unit,
    ) {
        val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        val found = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val listeners = SERVICE_TYPES.associateWith { listenerFor(found) }
        try {
            for ((type, listener) in listeners) startDiscovery(manager, type, listener)
            withTimeoutOrNull(windowMs) {
                for (info in found) resolve(manager, info)?.let { onHit(it) }
            }
        } finally {
            for (listener in listeners.values) stopDiscovery(manager, listener)
            found.close()
        }
    }

    private fun startDiscovery(
        manager: NsdManager,
        type: String,
        listener: NsdManager.DiscoveryListener,
    ) {
        try {
            manager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: IllegalArgumentException) {
            // نوع خدمة مرفوض: نكمّل بالباقي
        } catch (_: SecurityException) {
            // مفيش إذن شبكة محلية
        }
    }

    private fun stopDiscovery(
        manager: NsdManager,
        listener: NsdManager.DiscoveryListener,
    ) {
        try {
            manager.stopServiceDiscovery(listener)
        } catch (_: IllegalArgumentException) {
            // الاستماع ما بدأش أصلاً
        }
    }

    private fun listenerFor(found: Channel<NsdServiceInfo>): NsdManager.DiscoveryListener =
        object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                found.trySend(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(
                serviceType: String,
                errorCode: Int,
            ) = Unit

            override fun onStopDiscoveryFailed(
                serviceType: String,
                errorCode: Int,
            ) = Unit
        }

    @Suppress("DEPRECATION") // resolveService وhost متاحين على كل الإصدارات؛ البدائل الجديدة من API 34 بس
    private suspend fun resolve(
        manager: NsdManager,
        info: NsdServiceInfo,
    ): NsdPrinterHit? =
        withTimeoutOrNull(RESOLVE_TIMEOUT_MS) {
            suspendCancellableCoroutine<NsdPrinterHit?> { continuation ->
                val listener =
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(
                            serviceInfo: NsdServiceInfo,
                            errorCode: Int,
                        ) {
                            if (continuation.isActive) continuation.resume(null)
                        }

                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            val host = serviceInfo.host as? Inet4Address
                            val name = serviceInfo.serviceName.orEmpty()
                            val hit = host?.hostAddress?.let { NsdPrinterHit(it, name, info.serviceType.orEmpty()) }
                            if (continuation.isActive) continuation.resume(hit)
                        }
                    }
                try {
                    manager.resolveService(info, listener)
                } catch (_: IllegalArgumentException) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }

    private companion object {
        val SERVICE_TYPES = listOf("_pdl-datastream._tcp", "_printer._tcp", "_ipp._tcp")
        const val RESOLVE_TIMEOUT_MS = 2_500L
    }
}
