package com.example.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AvatarShape
import com.example.data.local.PosterDensity
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.BackupValidationResult
import com.example.data.repository.CatalogRepository
import com.example.data.repository.ImportMode
import com.example.data.repository.KairoBackupManager
import com.example.data.repository.KairoBackupV1
import com.example.data.repository.LibraryRepository
import com.example.data.repository.ProfileStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryCounts(
    val watchlistCount: Int = 0,
    val historyCount: Int = 0,
    val listsCount: Int = 0,
    val calendarCount: Int = 0
)

class ProfileViewModel(
    private val catalogRepo: CatalogRepository,
    private val libraryRepo: LibraryRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val backupManager: KairoBackupManager
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isTmdbConnected: StateFlow<Boolean> = catalogRepo.hasTokenFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val stats: StateFlow<ProfileStats> = libraryRepo.profileStatsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileStats(0, 0, 0, false))

    val libraryCounts: StateFlow<LibraryCounts> = combine(
        libraryRepo.watchlistDisplayFlow,
        libraryRepo.watchHistoryFlow,
        libraryRepo.customListSummariesFlow,
        libraryRepo.calendarEventsFlow
    ) { watchlist, history, lists, calendar ->
        LibraryCounts(
            watchlistCount = watchlist.size,
            historyCount = history.size,
            listsCount = lists.size,
            calendarCount = calendar.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryCounts())

    private val _pendingImportBackup = MutableStateFlow<KairoBackupV1?>(null)
    val pendingImportBackup: StateFlow<KairoBackupV1?> = _pendingImportBackup.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun updateProfile(name: String, shape: AvatarShape, colorIndex: Int) {
        viewModelScope.launch {
            prefsRepo.updateProfile(name, shape, colorIndex)
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.updateThemeMode(mode) }
    }

    fun updatePosterDensity(density: PosterDensity) {
        viewModelScope.launch { prefsRepo.updatePosterDensity(density) }
    }

    fun updateReducedMotion(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateReducedMotion(enabled) }
    }

    fun updateLanguage(language: String) {
        viewModelScope.launch { prefsRepo.updateLanguage(language) }
    }

    fun updateRegion(region: String) {
        viewModelScope.launch { prefsRepo.updateRegion(region) }
    }

    fun updateHideEpisodeSpoilers(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateHideEpisodeSpoilers(enabled) }
    }

    suspend fun generateExportJson(): String = backupManager.exportToJson()

    fun validateImportJson(rawJson: String) {
        when (val result = backupManager.validateJson(rawJson)) {
            is BackupValidationResult.Valid -> _pendingImportBackup.value = result.backup
            is BackupValidationResult.Invalid -> _statusMessage.value = result.reason
        }
    }

    fun cancelPendingImport() {
        _pendingImportBackup.value = null
    }

    fun confirmImport(mode: ImportMode) {
        val backup = _pendingImportBackup.value ?: return
        _pendingImportBackup.value = null
        viewModelScope.launch {
            runCatching {
                backupManager.importValidated(backup, mode)
            }.onSuccess {
                _statusMessage.value = if (mode == ImportMode.REPLACE) {
                    "Library replaced from backup."
                } else {
                    "Backup merged into your library."
                }
            }.onFailure {
                _statusMessage.value = "Import failed: ${it.message ?: "unexpected error"}"
            }
        }
    }

    fun clearPersonalLibrary() {
        viewModelScope.launch {
            libraryRepo.clearPersonalLibrary()
            _statusMessage.value = "Personal library cleared."
        }
    }
}
