package vn.lobie.universemusic.data.repositories

import android.content.Context
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import vn.lobie.universemusic.BuildConfig
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.cache.PlaylistCache
import vn.lobie.universemusic.core.helpers.LogHelper
import vn.lobie.universemusic.core.helpers.UniverseHelper.isNullOrInvalidId
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.APP_VOLUME
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.AUTO_UPDATE
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.COOKIES
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.DATA_SYNC_ID
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.DOWNLOAD_LOCATION
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.DOWNLOAD_ON_METERED
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.EXOPLAYER_CACHE_SIZE
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.KEEP_SCREEN_ON
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.OFFLINE_MODE
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.PLAYLIST_DISPLAY
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.SEND_PLAYBACK_DATA
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.THEME_MODE
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.THUMBNAIL_CACHE_SIZE
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.UPDATE_CHANNEL
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.USE_AUDIO_OFFLOAD
import vn.lobie.universemusic.data.repositories.DatastoreRepository.PreferenceKeys.USE_SPECIAL_LANGUAGE
import vn.lobie.universemusic.models.Cookies
import vn.lobie.universemusic.models.UniverseSettings
import vn.lobie.universemusic.models.enums.PlaylistDisplay
import vn.lobie.universemusic.models.enums.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map


val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = Constants.Datastore.NAME)

class DatastoreRepository(private val context: Context) {
    object PreferenceKeys {
        val COOKIES = stringPreferencesKey(Constants.Datastore.COOKIES_KEY)
        val DATA_SYNC_ID = stringPreferencesKey(Constants.Datastore.DATA_SYNC_ID)
        val UPDATE_CHANNEL = stringPreferencesKey(Constants.Datastore.UPDATE_CHANNEL_KEY)
        val USE_SPECIAL_LANGUAGE = booleanPreferencesKey(Constants.Datastore.USE_SPECIAL_LANGUAGE)
        val USE_AUDIO_OFFLOAD = booleanPreferencesKey(Constants.Datastore.USE_AUDIO_OFFLOAD)
        val KEEP_SCREEN_ON = booleanPreferencesKey(Constants.Datastore.KEEP_SCREEN_ON)
        val AUTO_UPDATE = booleanPreferencesKey(Constants.Datastore.AUTO_UPDATE)
        val SEND_PLAYBACK_DATA = booleanPreferencesKey(Constants.Datastore.SEND_PLAYBACK_DATA)
        val DOWNLOAD_ON_METERED = booleanPreferencesKey(Constants.Datastore.DOWNLOAD_ON_METERED)
        val OFFLINE_MODE = booleanPreferencesKey(Constants.Datastore.OFFLINE_MODE)
        val EXOPLAYER_CACHE_SIZE = intPreferencesKey(Constants.Datastore.EXOPLAYER_CACHE_SIZE_KEY)
        val THUMBNAIL_CACHE_SIZE = intPreferencesKey(Constants.Datastore.THUMBNAIL_CACHE_SIZE_KEY)
        val APP_VOLUME = intPreferencesKey(Constants.Datastore.APP_VOLUME_KEY)
        val THEME_MODE = stringPreferencesKey(Constants.Datastore.THEME_MODE_KEY)
        val DOWNLOAD_LOCATION = stringPreferencesKey(Constants.Datastore.DOWNLOAD_LOCATION)
        val PLAYLIST_DISPLAY = stringPreferencesKey(Constants.Datastore.PLAYLIST_DISPLAY)
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
    }

    /** Recent search queries, newest first, capped at 20. */
    val searchHistory: Flow<List<String>> = context.dataStore.data.map {
        it[PreferenceKeys.SEARCH_HISTORY]
            ?.split("\n")
            ?.filter { query -> query.isNotBlank() }
            ?: emptyList()
    }

    suspend fun addSearchHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[PreferenceKeys.SEARCH_HISTORY]
                ?.split("\n")
                ?.filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
                ?: emptyList()
            prefs[PreferenceKeys.SEARCH_HISTORY] =
                (listOf(trimmed) + current).take(20).joinToString("\n")
        }
    }

    suspend fun removeSearchHistory(query: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[PreferenceKeys.SEARCH_HISTORY]
                ?.split("\n")
                ?.filter { it.isNotBlank() && it != query }
                ?: emptyList()
            prefs[PreferenceKeys.SEARCH_HISTORY] = current.joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { it.remove(PreferenceKeys.SEARCH_HISTORY) }
    }

    suspend fun <T> save(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit {
            it[key] = value
        }
    }

    val settings = context.dataStore.data.map {
        // App defaults
        val updateChannel = it[UPDATE_CHANNEL]?.let { value -> UpdateChannel.valueOf(value) }
            ?: if (BuildConfig.IS_BETA) {
                UpdateChannel.Beta
            } else {
                UpdateChannel.Stable
            }
        val useSpecialLanguage = it[USE_SPECIAL_LANGUAGE] ?: false
        val useAudioOffload = it[USE_AUDIO_OFFLOAD] ?: false
        val keepScreenOn = it[KEEP_SCREEN_ON] ?: false
        val updateChecking = it[AUTO_UPDATE] ?: true
        val sendPlaybackData = it[SEND_PLAYBACK_DATA] ?: false
        val downloadOnMetered = it[DOWNLOAD_ON_METERED] ?: false
        val offlineMode = it[OFFLINE_MODE] ?: false
        val exoPlayerCacheSize =
            it[EXOPLAYER_CACHE_SIZE] ?: Constants.Cache.Audio.DEFAULT_SIZE_MB
        val thumbnailCacheSize =
            it[THUMBNAIL_CACHE_SIZE] ?: Constants.Cache.Thumbnail.DEFAULT_SIZE_MB
        val appVolume = it[APP_VOLUME] ?: Constants.Player.Volume.DEFAULT_PERCENT
        val themeMode =
            it[THEME_MODE]?.let { modeStr -> ThemeMode.fromString(modeStr) } ?: ThemeMode.SYSTEM
        val cookies = cookies.first()
        val dataSyncId = dataSyncId.first()
        val downloadLocation = it[DOWNLOAD_LOCATION]
            ?.takeIf { loc -> loc.isNotBlank() }
            ?.let { loc -> runCatching { loc.toUri() }.getOrNull() }
        val playlistDisplay =
            PlaylistDisplay.entries.find { s -> s.name == it[PLAYLIST_DISPLAY] }
                ?: PlaylistDisplay.CARD

        UniverseSettings(
            updateChannel = updateChannel,
            cookies = cookies,
            dataSyncId = dataSyncId,
            useSpecialLanguage = useSpecialLanguage,
            useAudioOffload = useAudioOffload,
            keepScreenOn = keepScreenOn,
            sendPlaybackData = sendPlaybackData,
            updateChecking = updateChecking,
            downloadOnMetered = downloadOnMetered,
            offlineMode = offlineMode,
            exoPlayerCacheSizeMB = exoPlayerCacheSize,
            thumbnailCacheSizeMB = thumbnailCacheSize,
            appVolume = appVolume,
            themeMode = themeMode,
            downloadLocation = downloadLocation,
            playlistDisplay = playlistDisplay,
        )
    }

    suspend fun getSettings(): UniverseSettings {
        return settings.first()
    }

    val cookies = context.dataStore.data.map {
        Cookies(it[COOKIES] ?: String())
    }

    val dataSyncId: Flow<String?> = flow {
        context.dataStore.data.collect { prefs ->
            val id = prefs[DATA_SYNC_ID]
            if (id.isNullOrInvalidId()) {
                if (id != null) {
                    context.dataStore.edit { it.remove(DATA_SYNC_ID) }
                }
                emit(null)
            } else {
                emit(id)
            }
        }
    }

    suspend fun saveCookies(cookies: Cookies) {
        context.dataStore.edit {
            it[COOKIES] = cookies.toRawCookie()
        }
    }

    suspend fun logOut() {
        saveCookies(Cookies())
        saveDataSyncId("")
        PlaylistCache.clear()
    }

    suspend fun saveDataSyncId(newId: String) {
        if (newId.isNullOrInvalidId()) {
            context.dataStore.edit { it.remove(DATA_SYNC_ID) }
            return
        }
        context.dataStore.edit {
            it[DATA_SYNC_ID] = newId
        }
    }

    suspend fun debugPrintAllPreferences() {
        val prefs = context.dataStore.data.first()
        LogHelper.printd("=== All preferences ===")
        prefs.asMap().forEach { (key, value) ->
            LogHelper.printd("  $key = $value")
        }
        LogHelper.printd("========================")
    }


    enum class UpdateChannel {
        Stable,
        Beta
    }

}