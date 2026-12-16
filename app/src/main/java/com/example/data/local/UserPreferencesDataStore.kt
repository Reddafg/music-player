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
import com.example.data.model.AccentPreset
import com.example.data.model.RepeatMode
import com.example.data.model.SortOrder
import com.example.data.model.ThemeMode
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pulse_music_prefs")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPreset: AccentPreset = AccentPreset.GALAXY_VIOLET,
    val dynamicAlbumColor: Boolean = true,
    val sortOrder: SortOrder = SortOrder.TITLE_ASC,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Normal",
    val eqBandLevels: List<Int> = emptyList(),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val appLanguage: AppLanguage = LocaleHelper.detectDeviceDefaultLanguage()
)

data class PlaybackSnapshot(
    val lastSongId: Long? = null,
    val lastPositionMs: Long = 0L,
    val queueSongIds: List<Long> = emptyList()
)

class UserPreferencesDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val DYNAMIC_ALBUM_COLOR = booleanPreferencesKey("dynamic_album_color")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val QUEUE_SONG_IDS = stringPreferencesKey("queue_song_ids")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_NAME = stringPreferencesKey("eq_preset_name")
        val EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels")
        val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        val VIRTUALIZER_STRENGTH = intPreferencesKey("virtualizer_strength")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            accentPreset = prefs[Keys.ACCENT_PRESET]?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() }
                ?: AccentPreset.GALAXY_VIOLET,
            dynamicAlbumColor = prefs[Keys.DYNAMIC_ALBUM_COLOR] ?: true,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
                ?: SortOrder.TITLE_ASC,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE]?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                ?: RepeatMode.OFF,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetName = prefs[Keys.EQ_PRESET_NAME] ?: "Normal",
            eqBandLevels = prefs[Keys.EQ_BAND_LEVELS]
                ?.split(",")
                ?.mapNotNull { it.toIntOrNull() }
                ?: emptyList(),
            bassBoostStrength = prefs[Keys.BASS_BOOST_STRENGTH] ?: 0,
            virtualizerStrength = prefs[Keys.VIRTUALIZER_STRENGTH] ?: 0,
            appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE])
                ?: LocaleHelper.getSavedLanguageSync(context)
        )
    }

    suspend fun getPlaybackSnapshot(): PlaybackSnapshot {
        val prefs = context.dataStore.data.first()
        val lastSongId = prefs[Keys.LAST_SONG_ID]
        val lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L
        val queueIds = prefs[Keys.QUEUE_SONG_IDS]
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() }
            ?: emptyList()
        return PlaybackSnapshot(lastSongId, lastPositionMs, queueIds)
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun saveAccentPreset(preset: AccentPreset) {
        context.dataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun saveDynamicAlbumColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_ALBUM_COLOR] = enabled }
    }

    suspend fun saveSortOrder(order: SortOrder) {
        context.dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun saveShuffleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun saveRepeatMode(mode: RepeatMode) {
        context.dataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun savePlaybackSnapshot(songId: Long, positionMs: Long, queueIds: List<Long>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SONG_ID] = songId
            prefs[Keys.LAST_POSITION_MS] = positionMs
            prefs[Keys.QUEUE_SONG_IDS] = queueIds.take(300).joinToString(",")
        }
    }

    suspend fun saveEqualizerSettings(
        enabled: Boolean,
        presetName: String,
        bandLevels: List<Int>,
        bassBoost: Int,
        virtualizer: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = enabled
            prefs[Keys.EQ_PRESET_NAME] = presetName
            prefs[Keys.EQ_BAND_LEVELS] = bandLevels.joinToString(",")
            prefs[Keys.BASS_BOOST_STRENGTH] = bassBoost
            prefs[Keys.VIRTUALIZER_STRENGTH] = virtualizer
        }
    }

    suspend fun saveAppLanguage(language: AppLanguage) {
        LocaleHelper.saveLanguageSync(context, language)
        LocaleHelper.updateResourcesLocale(context.applicationContext, language)
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.code
        }
    }
}
