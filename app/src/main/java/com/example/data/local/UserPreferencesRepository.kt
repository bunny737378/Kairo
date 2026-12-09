package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.TmdbImageConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kairoPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "kairo_preferences")

enum class ThemeMode { DARK, SYSTEM, LIGHT }
enum class PosterDensity { STANDARD, COMPACT }
enum class AvatarShape { CIRCLE, ROUNDED_SQUARE, ARCH, DIAMOND }

data class UserPreferences(
    val displayName: String = "Movie lover",
    val avatarShape: AvatarShape = AvatarShape.CIRCLE,
    val avatarColorIndex: Int = 0,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val posterDensity: PosterDensity = PosterDensity.STANDARD,
    val reducedMotion: Boolean = false,
    val preferredLanguage: String = "en-US",
    val preferredRegion: String = "US",
    val hideEpisodeSpoilers: Boolean = true,
    val includeSpecialsInProgress: Boolean = false,
    val imageConfig: TmdbImageConfig = TmdbImageConfig(),
    val imageConfigUpdatedAt: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val AVATAR_SHAPE = stringPreferencesKey("avatar_shape")
        val AVATAR_COLOR_INDEX = intPreferencesKey("avatar_color_index")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val POSTER_DENSITY = stringPreferencesKey("poster_density")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val PREFERRED_REGION = stringPreferencesKey("preferred_region")
        val HIDE_EPISODE_SPOILERS = booleanPreferencesKey("hide_episode_spoilers")
        val INCLUDE_SPECIALS = booleanPreferencesKey("include_specials")
        val IMAGE_BASE_URL = stringPreferencesKey("image_base_url")
        val POSTER_SIZES = stringPreferencesKey("poster_sizes")
        val BACKDROP_SIZES = stringPreferencesKey("backdrop_sizes")
        val PROFILE_SIZES = stringPreferencesKey("profile_sizes")
        val STILL_SIZES = stringPreferencesKey("still_sizes")
        val IMAGE_CONFIG_UPDATED_AT = longPreferencesKey("image_config_updated_at")
    }

    val preferencesFlow: Flow<UserPreferences> = context.kairoPrefsDataStore.data.map { prefs ->
        val defaultConfig = TmdbImageConfig()
        UserPreferences(
            displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Movie lover",
            avatarShape = prefs[Keys.AVATAR_SHAPE]?.let { runCatching { AvatarShape.valueOf(it) }.getOrNull() }
                ?: AvatarShape.CIRCLE,
            avatarColorIndex = (prefs[Keys.AVATAR_COLOR_INDEX] ?: 0).coerceIn(0, 4),
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            posterDensity = prefs[Keys.POSTER_DENSITY]?.let { runCatching { PosterDensity.valueOf(it) }.getOrNull() }
                ?: PosterDensity.STANDARD,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "en-US",
            preferredRegion = prefs[Keys.PREFERRED_REGION] ?: "US",
            hideEpisodeSpoilers = prefs[Keys.HIDE_EPISODE_SPOILERS] ?: true,
            includeSpecialsInProgress = prefs[Keys.INCLUDE_SPECIALS] ?: false,
            imageConfig = TmdbImageConfig(
                secureBaseUrl = prefs[Keys.IMAGE_BASE_URL] ?: defaultConfig.secureBaseUrl,
                posterSizes = prefs[Keys.POSTER_SIZES]?.split(",")?.filter { it.isNotBlank() }
                    ?: defaultConfig.posterSizes,
                backdropSizes = prefs[Keys.BACKDROP_SIZES]?.split(",")?.filter { it.isNotBlank() }
                    ?: defaultConfig.backdropSizes,
                profileSizes = prefs[Keys.PROFILE_SIZES]?.split(",")?.filter { it.isNotBlank() }
                    ?: defaultConfig.profileSizes,
                stillSizes = prefs[Keys.STILL_SIZES]?.split(",")?.filter { it.isNotBlank() }
                    ?: defaultConfig.stillSizes
            ),
            imageConfigUpdatedAt = prefs[Keys.IMAGE_CONFIG_UPDATED_AT] ?: 0L
        )
    }

    suspend fun updateProfile(displayName: String, shape: AvatarShape, colorIndex: Int) {
        context.kairoPrefsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = displayName.trim().ifEmpty { "Movie lover" }.take(40)
            prefs[Keys.AVATAR_SHAPE] = shape.name
            prefs[Keys.AVATAR_COLOR_INDEX] = colorIndex.coerceIn(0, 4)
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.kairoPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updatePosterDensity(density: PosterDensity) {
        context.kairoPrefsDataStore.edit { it[Keys.POSTER_DENSITY] = density.name }
    }

    suspend fun updateReducedMotion(enabled: Boolean) {
        context.kairoPrefsDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun updateLanguage(language: String) {
        context.kairoPrefsDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language }
    }

    suspend fun updateRegion(region: String) {
        context.kairoPrefsDataStore.edit { it[Keys.PREFERRED_REGION] = region }
    }

    suspend fun updateHideEpisodeSpoilers(enabled: Boolean) {
        context.kairoPrefsDataStore.edit { it[Keys.HIDE_EPISODE_SPOILERS] = enabled }
    }

    suspend fun updateIncludeSpecials(enabled: Boolean) {
        context.kairoPrefsDataStore.edit { it[Keys.INCLUDE_SPECIALS] = enabled }
    }

    suspend fun saveImageConfig(config: TmdbImageConfig, updatedAt: Long) {
        context.kairoPrefsDataStore.edit { prefs ->
            prefs[Keys.IMAGE_BASE_URL] = config.secureBaseUrl
            prefs[Keys.POSTER_SIZES] = config.posterSizes.joinToString(",")
            prefs[Keys.BACKDROP_SIZES] = config.backdropSizes.joinToString(",")
            prefs[Keys.PROFILE_SIZES] = config.profileSizes.joinToString(",")
            prefs[Keys.STILL_SIZES] = config.stillSizes.joinToString(",")
            prefs[Keys.IMAGE_CONFIG_UPDATED_AT] = updatedAt
        }
    }
}
