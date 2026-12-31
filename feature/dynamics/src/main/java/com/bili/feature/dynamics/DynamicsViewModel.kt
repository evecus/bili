package com.bili.feature.dynamics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.common.AppLog
import com.bili.core.data.AccountRepository
import com.bili.core.data.BiliRepository
import com.bili.core.model.DynUp
import com.bili.core.model.DynamicItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 动态 Tab，对齐 PiliNara DynamicsTabType（type 为 feed/all 的 type 参数）。 */
enum class DynTab(val label: String, val type: String) {
    ALL("全部", "all"),
    VIDEO("投稿", "video"),
    PGC("番剧", "pgc"),
    ARTICLE("专栏", "article"),
}

@HiltViewModel
class DynamicsViewModel @Inject constructor(
    private val repository: BiliRepository,
    private val accountRepository: AccountRepository,
) : ViewModel() {
    val isLogin: StateFlow<Boolean> =
        accountRepository.account.map { it.isLogin }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _tab = MutableStateFlow(DynTab.ALL)
    val tab: StateFlow<DynTab> = _tab

    /** 关注 UP 横向头像列表（portal.up_list）；点击过滤单个 UP 的动态。 */
    private val _ups = MutableStateFlow<List<DynUp>>(emptyList())
    val ups: StateFlow<List<DynUp>> = _ups

    /** 0 = 全部 UP，否则为该 UP 的 mid。 */
    private val _upMid = MutableStateFlow(0L)
    val upMid: StateFlow<Long> = _upMid

    private val _items = MutableStateFlow<List<DynamicItem>>(emptyList())
    val items: StateFlow<List<DynamicItem>> = _items

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _hasMore = MutableStateFlow(false)
    val hasMore: StateFlow<Boolean> = _hasMore

    private var offset = ""

    init {
        viewModelScope.launch { runCatching { accountRepository.refresh() } }
    }

    fun refresh() {
        if (!isLogin.value || _loading.value) return
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            offset = ""
            runCatching {
                val feed = repository.dynamics(type = _tab.value.type, hostMid = _upMid.value)
                // UP 面板只在首次（全部 Tab）拉取，避免每次刷新都请求 portal
                if (_ups.value.isEmpty() && _upMid.value == 0L) {
                    runCatching { repository.dynPortal() }
                        .onSuccess { _ups.value = it }
                        .onFailure { AppLog.w("Dynamics", "portal failed", it) }
                }
                feed
            }
                .onSuccess {
                    _items.value = it.items
                    offset = it.offset
                    _hasMore.value = it.hasMore
                }
                .onFailure { _error.value = it.message ?: "加载动态失败" }
            _loading.value = false
        }
    }

    fun loadMore() {
        if (!isLogin.value || !_hasMore.value || _loading.value) return
        viewModelScope.launch {
            _loading.value = true
            runCatching { repository.dynamics(offset, _tab.value.type, _upMid.value) }
                .onSuccess {
                    _items.value = _items.value + it.items
                    offset = it.offset
                    _hasMore.value = it.hasMore
                }
                .onFailure { _error.value = it.message ?: "加载更多失败" }
            _loading.value = false
        }
    }

    /** 切换 Tab（全部/投稿/番剧/专栏），重置并重新加载。 */
    fun setTab(tab: DynTab) {
        if (_tab.value == tab) return
        _tab.value = tab
        _items.value = emptyList()
        _hasMore.value = false
        refresh()
    }

    /** 切换 UP 过滤（头像点击）。 */
    fun setUp(mid: Long) {
        if (_upMid.value == mid) return
        _upMid.value = mid
        _items.value = emptyList()
        _hasMore.value = false
        refresh()
    }
}
