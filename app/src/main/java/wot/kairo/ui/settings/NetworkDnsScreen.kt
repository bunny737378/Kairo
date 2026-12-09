package wot.kairo.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import wot.kairo.R
import wot.kairo.data.network.ConnectionTestState
import wot.kairo.data.network.DnsProvider
import wot.kairo.ui.components.KairoGlassIconButton
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoSegmentRow
import wot.kairo.ui.components.KairoSegmentedGroup
import wot.kairo.ui.profile.ProfileViewModel
import wot.kairo.ui.theme.LocalKairoLiquid

@Composable
fun NetworkDnsScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val selectedProvider = state.preferences.dnsProvider
    val liquid = LocalKairoLiquid.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("network_dns_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "dns_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KairoGlassIconButton(
                    onClick = onBack,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.testTag("dns_back_button")
                )
                Column {
                    Text(
                        text = stringResource(R.string.dns_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Active: ${selectedProvider.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Honest scope explanation
        item(key = "dns_scope_card") {
            KairoGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.dns_scope_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Single-choice segmented provider list
        item(key = "dns_providers") {
            val providers = DnsProvider.entries
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "DNS resolver",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                KairoSegmentedGroup {
                    providers.forEachIndexed { idx, provider ->
                        KairoSegmentRow(
                            index = idx,
                            totalCount = providers.size,
                            title = provider.displayName,
                            subtitle = provider.subtitle,
                            leadingIcon = Icons.Rounded.Dns,
                            selected = provider == selectedProvider,
                            showChevron = false,
                            onClick = { viewModel.selectDnsProvider(provider) },
                            modifier = Modifier.testTag("dns_provider_${provider.id}")
                        )
                    }
                }

                // AdGuard explicit filtering disclaimer when selected or visible
                if (selectedProvider.mayFilterDomains) {
                    Text(
                        text = stringResource(R.string.dns_adguard_filter_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // Connection Test & Reset Controls
        item(key = "dns_test_section") {
            KairoGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Connectivity check",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Resolves the catalog host using ${selectedProvider.displayName} (no hidden fallback to system DNS) and performs a real HTTPS reachability check.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = viewModel::testCurrentDnsConnection,
                            enabled = state.dnsTestState !is ConnectionTestState.Testing,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("dns_test_connection_button")
                        ) {
                            if (state.dnsTestState is ConnectionTestState.Testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.dns_test_connection))
                        }

                        if (selectedProvider != DnsProvider.SYSTEM) {
                            OutlinedButton(
                                onClick = viewModel::resetDnsToDefault,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dns_reset_button")
                            ) {
                                Text("Reset")
                            }
                        }
                    }

                    // Live test feedback
                    when (val result = state.dnsTestState) {
                        is ConnectionTestState.Idle -> Unit
                        is ConnectionTestState.Testing -> {
                            Text(
                                text = "Testing ${result.provider.displayName}…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is ConnectionTestState.Success -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = liquid.mintAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Connected via ${result.provider.displayName} · ${result.resolvedIpCount} IP(s) resolved · HTTP ${result.httpStatusCode} in ${result.latencyMs}ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        is ConnectionTestState.Failure -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = result.error.userMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = viewModel::testCurrentDnsConnection) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.action_retry))
                                    }
                                    if (result.provider != DnsProvider.SYSTEM) {
                                        TextButton(onClick = viewModel::resetDnsToDefault) {
                                            Text(stringResource(R.string.dns_reset_default))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Third-Party Resolver Privacy Policies
        item(key = "dns_privacy_links") {
            val thirdPartyProviders = DnsProvider.entries.filter { it.privacyPolicyUrl != null }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Provider privacy policies",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                KairoSegmentedGroup {
                    thirdPartyProviders.forEachIndexed { idx, provider ->
                        KairoSegmentRow(
                            index = idx,
                            totalCount = thirdPartyProviders.size,
                            title = "${provider.displayName} privacy policy",
                            subtitle = provider.dohUrl,
                            showChevron = false,
                            onClick = {
                                provider.privacyPolicyUrl?.let { url ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            },
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open privacy policy",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
