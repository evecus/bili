package com.bili.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.data.AccountRepository
import com.bili.core.data.AppSettings
import com.bili.core.data.ApiSource
import com.bili.core.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val accountRepository: AccountRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }

    fun setApiSource(source: ApiSource) = update { it.copy(apiSource = source) }
    fun setDanmakuEnabled(enabled: Boolean) = update { it.copy(danmakuEnabled = enabled) }
    fun setDanmakuScale(scale: Float) = update { it.copy(danmakuScale = scale) }
    fun setDanmakuOpacity(opacity: Float) = update { it.copy(danmakuOpacity = opacity) }
    fun setDanmakuLines(lines: Int) = update { it.copy(danmakuLines = lines) }
    fun setDanmakuTopMargin(dp: Int) = update { it.copy(danmakuTopMargin = dp) }
    fun setDefaultQuality(qn: Int) = update { it.copy(defaultQuality = qn) }
    fun setDarkMode(mode: Int) = update { it.copy(darkMode = mode) }
    fun logout() {
        viewModelScope.launch { accountRepository.logout() }
    }
}
