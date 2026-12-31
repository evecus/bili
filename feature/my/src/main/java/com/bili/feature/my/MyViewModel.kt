package com.bili.feature.my

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.data.AccountRepository
import com.bili.core.data.AppSettings
import com.bili.core.data.BiliRepository
import com.bili.core.data.SettingsRepository
import com.bili.core.model.AccountInfo
import com.bili.core.model.FavFolder
import com.bili.core.model.UserStat
import com.bili.core.model.VideoCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MyViewModel @Inject constructor(
    private val repository: BiliRepository,
    private val accountRepository: AccountRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val account: StateFlow<AccountInfo> = accountRepository.account
    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    /** 我的页用户统计：动态/关注/粉丝（PiliNara userStatOwner）。 */
    private val _userStat = MutableStateFlow(UserStat())
    val userStat: StateFlow<UserStat> = _userStat

    fun setDarkMode(mode: Int) {
        viewModelScope.launch { settingsRepository.update { it.copy(darkMode = mode) } }
    }

    fun refreshAccount() {
        viewModelScope.launch {
            runCatching { accountRepository.refresh() }
            if (account.value.isLogin) {
                runCatching { _userStat.value = repository.userStat() }
            } else {
                _userStat.value = UserStat()
            }
        }
    }

    fun logout() {
        viewModelScope.launch { accountRepository.logout() }
    }

    suspend fun history(page: Int) = repository.history(page)
    suspend fun toview() = repository.toview()
    suspend fun favFolders(mid: Long): List<FavFolder> = repository.favFolders(mid)
    suspend fun favResources(folderId: Long, page: Int) = repository.favResources(folderId, page)
    suspend fun removeFromToview(bvid: String) = repository.removeFromView(bvid)
}
