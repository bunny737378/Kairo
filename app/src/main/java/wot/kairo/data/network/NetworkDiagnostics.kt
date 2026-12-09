package wot.kairo.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

interface ConnectivityChecker {
    fun isOnline(): Boolean
}

class AndroidConnectivityChecker(private val context: Context) : ConnectivityChecker {
    override fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }
}

sealed class CatalogError(
    val userMessage: String,
    val isDnsRelated: Boolean = false,
    val isRetryable: Boolean = true,
    val retryAfterSeconds: Int? = null
) {
    data object Offline : CatalogError(
        userMessage = "You're offline. Showing saved items where available.",
        isDnsRelated = false,
        isRetryable = true
    )

    data object DnsFailure : CatalogError(
        userMessage = "Could not resolve the catalog server. Check your connection or try another DNS provider in Profile → Network & DNS.",
        isDnsRelated = true,
        isRetryable = true
    )

    data object TimeoutOrRefused : CatalogError(
        userMessage = "The catalog server didn't respond in time. Try again.",
        isDnsRelated = false,
        isRetryable = true
    )

    data object HttpUnauthorized : CatalogError(
        userMessage = "Catalog service authorization failed (HTTP 401).",
        isDnsRelated = false,
        isRetryable = false
    )

    data object HttpForbidden : CatalogError(
        userMessage = "The catalog server declined this request (HTTP 403).",
        isDnsRelated = false,
        isRetryable = false
    )

    data class HttpRateLimited(val retryAfter: Int? = null) : CatalogError(
        userMessage = if (retryAfter != null && retryAfter > 0) {
            "Too many requests right now. Wait ${retryAfter}s and try again."
        } else {
            "Too many requests right now. Wait a moment and try again."
        },
        isDnsRelated = false,
        isRetryable = true,
        retryAfterSeconds = retryAfter
    )

    data class HttpServerError(val code: Int) : CatalogError(
        userMessage = "The catalog service is temporarily unavailable.",
        isDnsRelated = false,
        isRetryable = true
    )

    data object TlsError : CatalogError(
        userMessage = "Secure connection failed. Check device date/time or network interception.",
        isDnsRelated = false,
        isRetryable = true
    )

    data object RegionalRestriction : CatalogError(
        userMessage = "The catalog service reported a regional restriction for this request.",
        isDnsRelated = false,
        isRetryable = false
    )

    data class Unknown(val reason: String? = null) : CatalogError(
        userMessage = "Could not load catalog data. Try again.",
        isDnsRelated = false,
        isRetryable = true
    )
}

object CatalogErrorMapper {

    fun map(throwable: Throwable, isOnline: Boolean): CatalogError {
        // Explicit HTTP errors always reflect a server response (device is online).
        if (throwable is HttpException) {
            return mapHttpCode(
                code = throwable.code(),
                retryAfterHeader = throwable.response()?.headers()?.get("Retry-After"),
                errorBodySnippet = runCatching { throwable.response()?.errorBody()?.string()?.take(300) }.getOrNull()
            )
        }

        // Check cause chain for TLS, DNS, and Timeout errors cleanly.
        val chain = generateSequence(throwable) { it.cause }.take(6).toList()

        if (chain.any { it is SSLException || it is CertificateException }) {
            return CatalogError.TlsError
        }

        if (!isOnline && chain.any { it is IOException }) {
            return CatalogError.Offline
        }

        if (chain.any { it is UnknownHostException }) {
            return CatalogError.DnsFailure
        }

        if (chain.any { it is SocketTimeoutException || it is ConnectException || it is NoRouteToHostException }) {
            return CatalogError.TimeoutOrRefused
        }

        if (!isOnline) {
            return CatalogError.Offline
        }

        return CatalogError.Unknown(throwable.message)
    }

    fun mapHttpCode(
        code: Int,
        retryAfterHeader: String? = null,
        errorBodySnippet: String? = null
    ): CatalogError {
        return when (code) {
            401 -> CatalogError.HttpUnauthorized
            403 -> {
                val body = errorBodySnippet.orEmpty().lowercase()
                if (body.contains("geo") && (body.contains("restrict") || body.contains("region") || body.contains("country"))) {
                    CatalogError.RegionalRestriction
                } else {
                    CatalogError.HttpForbidden
                }
            }
            429 -> CatalogError.HttpRateLimited(retryAfterHeader?.trim()?.toIntOrNull())
            451 -> CatalogError.RegionalRestriction
            in 500..599 -> CatalogError.HttpServerError(code)
            else -> CatalogError.Unknown("HTTP $code")
        }
    }
}

sealed class ConnectionTestState {
    data object Idle : ConnectionTestState()
    data class Testing(val provider: DnsProvider) : ConnectionTestState()
    data class Success(
        val provider: DnsProvider,
        val resolvedIpCount: Int,
        val latencyMs: Long,
        val httpStatusCode: Int
    ) : ConnectionTestState()
    data class Failure(
        val provider: DnsProvider,
        val error: CatalogError
    ) : ConnectionTestState()
}

class NetworkConnectionTester(
    private val dnsResolver: KairoDnsResolver,
    private val connectivityChecker: ConnectivityChecker
) {
    companion object {
        const val TEST_HOST = "api.tvmaze.com"
        const val TEST_URL = "https://api.tvmaze.com/shows/1"
    }

    suspend fun testProvider(provider: DnsProvider): ConnectionTestState = withContext(Dispatchers.IO) {
        if (!connectivityChecker.isOnline()) {
            return@withContext ConnectionTestState.Failure(provider, CatalogError.Offline)
        }
        val started = System.nanoTime()
        try {
            val resolved = dnsResolver.lookupWithProvider(provider, TEST_HOST)
            val testClient = OkHttpClient.Builder()
                .dns(object : okhttp3.Dns {
                    override fun lookup(hostname: String) = dnsResolver.lookupWithProvider(provider, hostname)
                })
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .callTimeout(12, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()

            val request = Request.Builder()
                .url(TEST_URL)
                .get()
                .header("Accept", "application/json")
                .build()

            testClient.newCall(request).execute().use { response ->
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started).coerceAtLeast(1L)
                if (response.isSuccessful) {
                    ConnectionTestState.Success(
                        provider = provider,
                        resolvedIpCount = resolved.size,
                        latencyMs = elapsedMs,
                        httpStatusCode = response.code
                    )
                } else {
                    val snippet = runCatching { response.body?.string()?.take(300) }.getOrNull()
                    ConnectionTestState.Failure(
                        provider = provider,
                        error = CatalogErrorMapper.mapHttpCode(
                            code = response.code,
                            retryAfterHeader = response.header("Retry-After"),
                            errorBodySnippet = snippet
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            ConnectionTestState.Failure(
                provider = provider,
                error = CatalogErrorMapper.map(t, connectivityChecker.isOnline())
            )
        }
    }
}
