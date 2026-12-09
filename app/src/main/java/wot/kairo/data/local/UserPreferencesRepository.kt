package wot.kairo.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import wot.kairo.data.network.DnsProvider

private val Context.kairoPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "kairo_preferences")

enum class ThemeMode { DARK, SYSTEM, LIGHT }
enum class PosterDensity { STANDARD, COMPACT }
enum class AvatarShape { SQUIRCLE, CIRCLE, ARCH, SHIELD }
enum class AvatarEmblem { APERTURE, REEL, PRISM, TICKET, STARLIGHT }

data class UserPreferences(
    val displayName: String = "Cinema fan",
    val avatarShape: AvatarShape = AvatarShape.SQUIRCLE,
    val avatarEmblem: AvatarEmblem = AvatarEmblem.APERTURE,
    val avatarColorIndex: Int = 0,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val posterDensity: PosterDensity = PosterDensity.STANDARD,
    val reducedMotion: Boolean = false,
    val preferredRegion: String = "US",
    val hideEpisodeSpoilers: Boolean = true,
    val includeSpecialsInProgress: Boolean = false,
    val dnsProvider: DnsProvider = DnsProvider.SYSTEM
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val AVATAR_SHAPE = stringPreferencesKey("avatar_shape")
        val AVATAR_EMBLEM = stringPreferencesKey("avatar_emblem")
        val AVATAR_COLOR_INDEX = intPreferencesKey("avatar_color_index")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val POSTER_DENSITY = stringPreferencesKey("poster_density")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PREFERRED_REGION = stringPreferencesKey("preferred_region")
        val HIDE_EPISODE_SPOILERS = booleanPreferencesKey("hide_episode_spoilers")
        val INCLUDE_SPECIALS = booleanPreferencesKey("include_specials")
        val DNS_PROVIDER = stringPreferencesKey("dns_provider")
    }

    val preferencesFlow: Flow<UserPreferences> = context.kairoPrefsDataStore.data.map { prefs ->
        UserPreferences(
            displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Cinema fan",
            avatarShape = prefs[Keys.AVATAR_SHAPE]?.let { runCatching { AvatarShape.valueOf(it) }.getOrNull() }
                ?: AvatarShape.SQUIRCLE,
            avatarEmblem = prefs[Keys.AVATAR_EMBLEM]?.let { runCatching { AvatarEmblem.valueOf(it) }.getOrNull() }
                ?: AvatarEmblem.APERTURE,
            avatarColorIndex = (prefs[Keys.AVATAR_COLOR_INDEX] ?: 0).coerceIn(0, 4),
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            posterDensity = prefs[Keys.POSTER_DENSITY]?.let { runCatching { PosterDensity.valueOf(it) }.getOrNull() }
                ?: PosterDensity.STANDARD,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            preferredRegion = prefs[Keys.PREFERRED_REGION] ?: "US",
            hideEpisodeSpoilers = prefs[Keys.HIDE_EPISODE_SPOILERS] ?: true,
            includeSpecialsInProgress = prefs[Keys.INCLUDE_SPECIALS] ?: false,
            dnsProvider = DnsProvider.fromId(prefs[Keys.DNS_PROVIDER])
        )
    }

    suspend fun updateProfile(
        displayName: String,
        shape: AvatarShape,
        emblem: AvatarEmblem,
        colorIndex: Int
    ) {
        context.kairoPrefsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = displayName.trim().ifEmpty { "Cinema fan" }.take(40)
            prefs[Keys.AVATAR_SHAPE] = shape.name
            prefs[Keys.AVATAR_EMBLEM] = emblem.name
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

    suspend fun updateRegion(region: String) {
        context.kairoPrefsDataStore.edit { it[Keys.PREFERRED_REGION] = region }
    }

    suspend fun updateHideEpisodeSpoilers(enabled: Boolean) {
        context.kairoPrefsDataStore.edit { it[Keys.HIDE_EPISODE_SPOILERS] = enabled }
    }

    suspend fun updateIncludeSpecials(enabled: Boolean) {
        context.kairoPrefsDataStore.edit { it[Keys.INCLUDE_SPECIALS] = enabled }
    }

    suspend fun updateDnsProvider(provider: DnsProvider) {
        context.kairoPrefsDataStore.edit { it[Keys.DNS_PROVIDER] = provider.id }
    }
}
