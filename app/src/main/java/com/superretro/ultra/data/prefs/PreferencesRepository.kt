package com.superretro.ultra.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.superretro.ultra.data.db.SuperRetroDbHelper
import com.superretro.ultra.domain.model.AppPreferences
import com.superretro.ultra.domain.model.AspectRatioMode
import com.superretro.ultra.domain.model.ControlOrientation
import com.superretro.ultra.domain.model.LibraryViewMode
import com.superretro.ultra.domain.model.RetroThemePreset
import com.superretro.ultra.domain.model.TouchControlLayout
import com.superretro.ultra.domain.model.VideoFilterMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.superRetroDataStore by preferencesDataStore(name = "superretro_prefs")

class PreferencesRepository(
    private val context: Context,
    private val db: SuperRetroDbHelper
) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val GRID_COLS = intPreferencesKey("grid_cols")
        val VIDEO_FILTER = stringPreferencesKey("video_filter")
        val ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val SHOW_HUD = booleanPreferencesKey("show_hud")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    }

    val preferencesFlow: Flow<AppPreferences> = context.superRetroDataStore.data.map { prefs ->
        AppPreferences(
            themeId = prefs[Keys.THEME_ID] ?: RetroThemePreset.CLASSICBOY_GOLD.id,
            viewMode = runCatching {
                LibraryViewMode.valueOf(prefs[Keys.VIEW_MODE] ?: LibraryViewMode.CARTRIDGE_GRID.name)
            }.getOrDefault(LibraryViewMode.CARTRIDGE_GRID),
            gridDensityColumns = prefs[Keys.GRID_COLS] ?: 0,
            videoFilter = runCatching {
                VideoFilterMode.valueOf(prefs[Keys.VIDEO_FILTER] ?: VideoFilterMode.CRT_SCANLINES.name)
            }.getOrDefault(VideoFilterMode.CRT_SCANLINES),
            aspectMode = runCatching {
                AspectRatioMode.valueOf(prefs[Keys.ASPECT_MODE] ?: AspectRatioMode.FIT_DAR.name)
            }.getOrDefault(AspectRatioMode.FIT_DAR),
            showHudTelemetry = prefs[Keys.SHOW_HUD] ?: true,
            playerName = prefs[Keys.PLAYER_NAME] ?: "Jugador1",
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true
        )
    }

    val selectedCoresFlow: Flow<Map<String, String>> = context.superRetroDataStore.data.map { prefs ->
        val out = mutableMapOf<String, String>()
        for ((key, value) in prefs.asMap()) {
            if (key.name.startsWith(SELECTED_CORE_PREFIX) && value is String) {
                out[key.name.removePrefix(SELECTED_CORE_PREFIX)] = value
            }
        }
        out
    }

    suspend fun setSelectedCore(consoleId: String, coreId: String) {
        val key = stringPreferencesKey("$SELECTED_CORE_PREFIX$consoleId")
        context.superRetroDataStore.edit { it[key] = coreId }
    }

    suspend fun setTheme(themeId: String) {
        context.superRetroDataStore.edit { it[Keys.THEME_ID] = themeId }
    }

    suspend fun setViewMode(mode: LibraryViewMode) {
        context.superRetroDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setGridDensityColumns(cols: Int) {
        context.superRetroDataStore.edit { it[Keys.GRID_COLS] = cols.coerceIn(0, 6) }
    }

    suspend fun setVideoFilter(filter: VideoFilterMode) {
        context.superRetroDataStore.edit { it[Keys.VIDEO_FILTER] = filter.name }
    }

    suspend fun setAspectMode(mode: AspectRatioMode) {
        context.superRetroDataStore.edit { it[Keys.ASPECT_MODE] = mode.name }
    }

    suspend fun setShowHudTelemetry(show: Boolean) {
        context.superRetroDataStore.edit { it[Keys.SHOW_HUD] = show }
    }

    suspend fun setPlayerName(name: String) {
        context.superRetroDataStore.edit { it[Keys.PLAYER_NAME] = name.trim().ifBlank { "Jugador1" } }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.superRetroDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    fun loadTouchLayout(consoleId: String, orientation: ControlOrientation): TouchControlLayout =
        db.loadTouchLayout(consoleId, orientation)

    fun saveTouchLayout(layout: TouchControlLayout) {
        db.saveTouchLayout(layout)
    }

    companion object {
        private const val SELECTED_CORE_PREFIX = "selected_core_"
    }
}
