package wot.kairo.data.network

/**
 * In-app DNS resolution provider choices for Kairo's OkHttp and Coil network clients.
 * Applies strictly inside Kairo and never modifies system-wide DNS or creates a VPN.
 */
enum class DnsProvider(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val dohUrl: String?,
    val bootstrapIps: List<String>,
    val privacyPolicyUrl: String?,
    val mayFilterDomains: Boolean = false
) {
    SYSTEM(
        id = "system",
        displayName = "System default",
        subtitle = "Uses your Android device's current network DNS",
        dohUrl = null,
        bootstrapIps = emptyList(),
        privacyPolicyUrl = null
    ),
    CLOUDFLARE(
        id = "cloudflare",
        displayName = "Cloudflare",
        subtitle = "1.1.1.1 · DNS-over-HTTPS",
        dohUrl = "https://cloudflare-dns.com/dns-query",
        bootstrapIps = listOf("1.1.1.1", "1.0.0.1"),
        privacyPolicyUrl = "https://developers.cloudflare.com/1.1.1.1/privacy/public-dns-resolver/"
    ),
    GOOGLE(
        id = "google",
        displayName = "Google",
        subtitle = "8.8.8.8 · DNS-over-HTTPS",
        dohUrl = "https://dns.google/dns-query",
        bootstrapIps = listOf("8.8.8.8", "8.8.4.4"),
        privacyPolicyUrl = "https://developers.google.com/speed/public-dns/privacy"
    ),
    QUAD9(
        id = "quad9",
        displayName = "Quad9",
        subtitle = "9.9.9.9 · DNS-over-HTTPS",
        dohUrl = "https://dns.quad9.net/dns-query",
        bootstrapIps = listOf("9.9.9.9", "149.112.112.112"),
        privacyPolicyUrl = "https://www.quad9.net/service/privacy/"
    ),
    ADGUARD(
        id = "adguard",
        displayName = "AdGuard DNS",
        subtitle = "94.140.14.14 · DNS-over-HTTPS (filters domains)",
        dohUrl = "https://dns.adguard-dns.com/dns-query",
        bootstrapIps = listOf("94.140.14.14", "94.140.15.15"),
        privacyPolicyUrl = "https://adguard-dns.io/en/privacy.html",
        mayFilterDomains = true
    );

    companion object {
        fun fromId(raw: String?): DnsProvider =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: SYSTEM
    }
}
