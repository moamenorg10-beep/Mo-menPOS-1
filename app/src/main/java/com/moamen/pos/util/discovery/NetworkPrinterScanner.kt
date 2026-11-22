package com.moamen.pos.util.discovery

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.moamen.pos.domain.printing.DiscoverySource
import com.moamen.pos.domain.printing.NetworkEvidence
import com.moamen.pos.domain.printing.PrinterCandidate
import com.moamen.pos.domain.printing.PrinterGuesser
import com.moamen.pos.domain.printing.SubnetPlan
import com.moamen.pos.util.AppDispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * فحص الشبكة المحلية عن الطابعات (المرحلة 9): بيجرّب الاتصال بمنافذ الطباعة ([PrinterGuesser.PROBE_PORTS]) على عناوين شبكة الجهاز
 * (/24 بحد أقصى، وشبكات خاصة بس: [SubnetPlan]) وبيسمع إعلانات mDNS ([NsdPrinterBrowser]) في نفس الوقت. بيبعت الطابعة أول ما تتلقى،
 * وبيعيد إرسالها لو اتضاف دليل جديد عنها (اسم أو نوع خدمة)، والدمج بيحتفظ بالأقوى.
 */
class NetworkPrinterScanner(
    private val context: Context,
) {
    /** [onProgress] بيتنادى بعدد العناوين اللي اتفحصت من الإجمالي. */
    fun scan(onProgress: (done: Int, total: Int) -> Unit): Flow<PrinterCandidate> =
        channelFlow {
            val hosts = localAddress()?.let { (ip, prefix) -> SubnetPlan.hostsToProbe(ip, prefix) }.orEmpty()
            val evidence = ConcurrentHashMap<String, NetworkEvidence>()
            val gate = Semaphore(MAX_PARALLEL_HOSTS)
            val done = AtomicInteger(0)
            val browsing =
                launch {
                    NsdPrinterBrowser(context).browse(NSD_WINDOW_MS) { hit ->
                        val added = NetworkEvidence(services = setOf(hit.serviceType), name = hit.name.ifBlank { null })
                        evidence.merge(hit.ip, added) { old, new -> combine(old, new) }?.let { send(candidateOf(hit.ip, it)) }
                    }
                }
            val sweeping =
                hosts.map { ip ->
                    launch {
                        gate.withPermit {
                            val probes = PrinterGuesser.PROBE_PORTS.map { port -> async { port.takeIf { isOpen(ip, it) } } }
                            val open = probes.awaitAll().filterNotNull()
                            if (open.isNotEmpty()) {
                                val added = NetworkEvidence(openPorts = open.toSet())
                                evidence.merge(ip, added) { old, new -> combine(old, new) }?.let { send(candidateOf(ip, it)) }
                            }
                            onProgress(done.incrementAndGet(), hosts.size)
                        }
                    }
                }
            sweeping.joinAll()
            browsing.join()
        }

    private fun combine(
        old: NetworkEvidence,
        new: NetworkEvidence,
    ) = NetworkEvidence(old.openPorts + new.openPorts, old.services + new.services, new.name ?: old.name)

    private fun candidateOf(
        ip: String,
        evidence: NetworkEvidence,
    ) = PrinterCandidate(DiscoverySource.NETWORK, evidence.name.orEmpty(), ip, PrinterGuesser.PORT_RAW, PrinterGuesser.network(evidence))

    private suspend fun isOpen(
        ip: String,
        port: Int,
    ): Boolean =
        withContext(AppDispatchers.io) {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ip, port), CONNECT_TIMEOUT_MS)
                    true
                }
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        }

    /** هل الجهاز على شبكة محلية (واي فاي أو إيثرنت) ينفع نفحصها؟ */
    fun isOnLocalNetwork(): Boolean = localAddress() != null

    /** عنوان IPv4 وطول بادئة شبكة الجهاز (واي فاي أو إيثرنت)، أو null لو مش متصل بشبكة محلية. */
    private fun localAddress(): Pair<String, Int>? {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        val network = connectivity.activeNetwork
        val capabilities = network?.let { connectivity.getNetworkCapabilities(it) }
        val onLan =
            capabilities?.let {
                it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            } == true
        val link =
            network
                ?.takeIf { onLan }
                ?.let { connectivity.getLinkProperties(it) }
                ?.linkAddresses
                ?.firstOrNull { it.address is Inet4Address }
        return link?.let { found -> found.address.hostAddress?.let { it to found.prefixLength } }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 400
        const val MAX_PARALLEL_HOSTS = 32
        const val NSD_WINDOW_MS = 7_000L
    }
}
