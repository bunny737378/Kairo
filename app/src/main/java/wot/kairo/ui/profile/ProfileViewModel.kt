package wot.kairo.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import wot.kairo.data.local.AvatarEmblem
import wot.kairo.data.local.AvatarShape
import wot.kairo.data.local.PosterDensity
import wot.kairo.data.local.ThemeMode
import wot.kairo.data.local.UserPreferences
import wot.kairo.data.local.UserPreferencesRepository
import wot.kairo.data.network.ConnectionTestState
import wot.kairo.data.network.DnsProvider
import wot.kairo.data.network.NetworkConnectionTester
import wot.kairo.data.repository.BackupValidationResult
import wot.kairo.data.repository.CatalogSource
import wot.kairo.data.repository.ImportMode
import wot.kairo.data.repository.KairoBackupManager
import wot.kairo.data.repository.LibraryRepository
import wot.kairo.data.repository.ProfileStats

data class ProfileUiState(
    val preferences: UserPreferences = UserPreferences(),
    val stats: ProfileStats = ProfileStats(0, 0, 0, false),
    val dnsTestState: ConnectionTestState = ConnectionTestState.Idle,
    val statusBanner: String? = null
)

class ProfileViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val libraryRepository: LibraryRepository,
    private val catalogSource: CatalogSource,
    private val backupManager: KairoBackupManager,
    private val connectionTester: NetworkConnectionTester,
    private val applyDnsNow: (DnsProvider) -> Unit
) : ViewModel() {

    private val dnsTestFlow = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    private val statusBannerFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        preferencesRepository.preferencesFlow,
        libraryRepository.profileStatsFlow,
        dnsTestFlow,
        statusBannerFlow
    ) { prefs, stats, dnsTest, banner ->
        ProfileUiState(
            preferences = prefs,
            stats = stats,
            dnsTestState = dnsTest,
            statusBanner = banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun clearBanner() {
        statusBannerFlow.value = null
    }

    fun updateProfile(name: String, shape: AvatarShape, emblem: AvatarEmblem, colorIndex: Int) {
        viewModelScope.launch {
            preferencesRepository.updateProfile(name, shape, emblem, colorIndex)
            statusBannerFlow.value = "Profile updated."
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.updateThemeMode(mode) }
    }

    fun updatePosterDensity(density: PosterDensity) {
        viewModelScope.launch { preferencesRepository.updatePosterDensity(density) }
    }

    fun updateReducedMotion(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateReducedMotion(enabled) }
    }

    fun updateRegion(region: String) {
        viewModelScope.launch { preferencesRepository.updateRegion(region) }
    }

    fun updateHideEpisodeSpoilers(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateHideEpisodeSpoilers(enabled) }
    }

    fun updateIncludeSpecials(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateIncludeSpecials(enabled) }
    }

    fun selectDnsProvider(provider: DnsProvider) {
        viewModelScope.launch {
            applyDnsNow(provider)
            preferencesRepository.updateDnsProvider(provider)
            dnsTestFlow.value = ConnectionTestState.Idle
        }
    }

    fun resetDnsToDefault() {
        selectDnsProvider(DnsProvider.SYSTEM)
    }

    fun testCurrentDnsConnection() {
        val provider = uiState.value.preferences.dnsProvider
        viewModelScope.launch {
            dnsTestFlow.value = ConnectionTestState.Testing(provider)
            dnsTestFlow.value = connectionTester.testProvider(provider)
        }
    }

    suspend fun generateBackupJson(): String = backupManager.exportToJson()

    fun validateBackupJson(rawJson: String): BackupValidationResult = backupManager.validateJson(rawJson)

    fun importBackupJson(rawJson: String, mode: ImportMode) {
        viewModelScope.launch {
            when (val res = backupManager.validateJson(rawJson)) {
                is BackupValidationResult.Invalid -> statusBannerFlow.value = res.reason
                is BackupValidationResult.Valid -> {
                    backupManager.importValidated(res.backup, mode)
                    statusBannerFlow.value = if (mode == ImportMode.REPLACE) {
                        "Library restored from backup (replaced)."
                    } else {
                        "Backup merged into your library."
                    }
                }
            }
        }
    }

    fun clearNetworkCache(clearImageCache: () -> Unit) {
        viewModelScope.launch {
            catalogSource.clearNetworkCache()
            clearImageCache()
            statusBannerFlow.value = "Network and image caches cleared. Personal library untouched."
        }
    }

    fun clearPersonalLibrary() {
        viewModelScope.launch {
            libraryRepository.clearPersonalLibrary()
            statusBannerFlow.value = "Personal library cleared."
        }
    }

    companion object {
        fun factory(
            preferencesRepository: UserPreferencesRepository,
            libraryRepository: LibraryRepository,
            catalogSource: CatalogSource,
            backupManager: KairoBackupManager,
            connectionTester: NetworkConnectionTester,
            applyDnsNow: (DnsProvider) -> Unit
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProfileViewModel(
                    preferencesRepository,
                    libraryRepository,
                    catalogSource,
                    backupManager,
                    connectionTester,
                    applyDnsNow
                ) as T
            }
        }
    }
}
