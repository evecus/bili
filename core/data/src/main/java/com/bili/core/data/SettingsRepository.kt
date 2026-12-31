package com.bili.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class ApiSource(val value: String) {
    WEB("web"),
    APP("app"),
}

data class AppSettings(
    val apiSource: ApiSource = ApiSource.WEB,
    val danmakuEnabled: Boolean = true,
    val danmakuOpacity: Float = 1f,
    val danmakuScale: Float = 1f,
    val danmakuLines: Int = 3,
    val danmakuTopMargin: Int = 0,
    val defaultQuality: Int = 80,
    val autoPlay: Boolean = true,
    val darkMode: Int = 0, // 0 跟随系统, 1 浅色, 2 深色
)

private val Context.dataStore by preferencesDataStore(name = "bili_settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object Keys {
        val API_SOURCE = stringPreferencesKey("api_source")
        val DANMAKU_ENABLED = booleanPreferencesKey("danmaku_enabled")
        val DANMAKU_OPACITY = floatPreferencesKey("danmaku_opacity")
        val DANMAKU_SCALE = floatPreferencesKey("danmaku_scale")
        val DANMAKU_LINES = intPreferencesKey("danmaku_lines")
        val DANMAKU_TOP_MARGIN = intPreferencesKey("danmaku_top_margin")
        val DEFAULT_QUALITY = intPreferencesKey("default_quality")
        val AUTO_PLAY = booleanPreferencesKey("auto_play")
        val DARK_MODE = intPreferencesKey("dark_mode")
    }

    val settings: Flow<AppSettings> =
        context.applicationContext.dataStore.data.map { prefs ->
            AppSettings(
                apiSource = runCatching { ApiSource.valueOf(prefs[Keys.API_SOURCE]?.uppercase().orEmpty()) }.getOrDefault(ApiSource.WEB),
                danmakuEnabled = prefs[Keys.DANMAKU_ENABLED] ?: true,
                danmakuOpacity = prefs[Keys.DANMAKU_OPACITY] ?: 1f,
                danmakuScale = prefs[Keys.DANMAKU_SCALE] ?: 1f,
                danmakuLines = prefs[Keys.DANMAKU_LINES] ?: 3,
                danmakuTopMargin = prefs[Keys.DANMAKU_TOP_MARGIN] ?: 0,
                defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: 80,
                autoPlay = prefs[Keys.AUTO_PLAY] ?: true,
                darkMode = prefs[Keys.DARK_MODE] ?: 0,
            )
        }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.applicationContext.dataStore.edit { prefs ->
            val current =
                AppSettings(
                    apiSource = runCatching { ApiSource.valueOf(prefs[Keys.API_SOURCE]?.uppercase().orEmpty()) }.getOrDefault(ApiSource.WEB),
                    danmakuEnabled = prefs[Keys.DANMAKU_ENABLED] ?: true,
                    danmakuOpacity = prefs[Keys.DANMAKU_OPACITY] ?: 1f,
                    danmakuScale = prefs[Keys.DANMAKU_SCALE] ?: 1f,
                    danmakuLines = prefs[Keys.DANMAKU_LINES] ?: 3,
                    danmakuTopMargin = prefs[Keys.DANMAKU_TOP_MARGIN] ?: 0,
                    defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: 80,
                    autoPlay = prefs[Keys.AUTO_PLAY] ?: true,
                    darkMode = prefs[Keys.DARK_MODE] ?: 0,
                )
            val next = transform(current)
            prefs[Keys.API_SOURCE] = next.apiSource.value
            prefs[Keys.DANMAKU_ENABLED] = next.danmakuEnabled
            prefs[Keys.DANMAKU_OPACITY] = next.danmakuOpacity
            prefs[Keys.DANMAKU_SCALE] = next.danmakuScale
            prefs[Keys.DANMAKU_LINES] = next.danmakuLines
            prefs[Keys.DANMAKU_TOP_MARGIN] = next.danmakuTopMargin
            prefs[Keys.DEFAULT_QUALITY] = next.defaultQuality
            prefs[Keys.AUTO_PLAY] = next.autoPlay
            prefs[Keys.DARK_MODE] = next.darkMode
        }
    }
}
