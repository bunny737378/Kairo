package wot.kairo.data.network

import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared OkHttp Dns implementation used by BOTH Kairo's catalog Retrofit/OkHttp clients
 * and Coil's artwork OkHttpClient.
 *
 * Security & correctness guarantees:
 * - Third-party providers use explicit bootstrap IPv4 hosts to avoid circular DNS resolution.
 * - Never silently falls back to System DNS when a user-selected DoH resolver fails.
 * - Never disables TLS certificate or hostname verification.
 * - Never logs DNS queries or hostnames.
 */
class KairoDnsResolver(
    initialProvider: DnsProvider = DnsProvider.SYSTEM,
    private val systemDns: Dns = Dns.SYSTEM,
    private val dohFactory: ((DnsProvider) -> Dns)? = null
) : Dns {

    private val currentProvider = AtomicReference(initialProvider)
    private val dohResolvers = ConcurrentHashMap<DnsProvider, Dns>()

    private val bootstrapClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    val activeProvider: DnsProvider
        get() = currentProvider.get()

    fun setProvider(
        provider: DnsProvider,
        connectionPoolsToEvict: List<ConnectionPool> = emptyList()
    ) {
        val previous = currentProvider.getAndSet(provider)
        if (previous != provider) {
            connectionPoolsToEvict.forEach { pool ->
                runCatching { pool.evictAll() }
            }
        }
    }

    override fun lookup(hostname: String): List<InetAddress> {
        return lookupWithProvider(currentProvider.get(), hostname)
    }

    fun lookupWithProvider(provider: DnsProvider, hostname: String): List<InetAddress> {
        if (provider == DnsProvider.SYSTEM) {
            return systemDns.lookup(hostname)
        }
        val resolver = resolverFor(provider)
        return try {
            val result = resolver.lookup(hostname)
            if (result.isEmpty()) {
                throw UnknownHostException("No DNS records returned by ${provider.displayName}")
            }
            result
        } catch (e: UnknownHostException) {
            // Strictly do NOT fall back to system DNS when a DoH provider was explicitly selected.
            throw e
        } catch (e: Exception) {
            throw UnknownHostException("DNS-over-HTTPS lookup failed via ${provider.displayName}").apply {
                initCause(e)
            }
        }
    }

    fun bootstrapAddressesFor(provider: DnsProvider): List<InetAddress> {
        return provider.bootstrapIps.map { ip -> InetAddress.getByName(ip) }
    }

    private fun resolverFor(provider: DnsProvider): Dns {
        if (provider == DnsProvider.SYSTEM) return systemDns
        return dohResolvers.computeIfAbsent(provider) { p ->
            dohFactory?.invoke(p) ?: buildDohResolver(p)
        }
    }

    private fun buildDohResolver(provider: DnsProvider): DnsOverHttps {
        val url = requireNotNull(provider.dohUrl) {
            "DoH URL required for ${provider.displayName}"
        }.toHttpUrl()
        val bootstrapHosts = bootstrapAddressesFor(provider)
        require(bootstrapHosts.isNotEmpty()) {
            "Bootstrap DNS hosts required for ${provider.displayName}"
        }
        return DnsOverHttps.Builder()
            .client(bootstrapClient)
            .url(url)
            .bootstrapDnsHosts(bootstrapHosts)
            .includeIPv6(false)
            .resolvePrivateAddresses(false)
            .build()
    }
}
