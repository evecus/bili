package com.bili.feature.member

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.common.AppLog
import com.bili.core.data.AccountRepository
import com.bili.core.data.BiliRepository
import com.bili.core.model.DynamicItem
import com.bili.core.model.MemberArc
import com.bili.core.model.MemberInfo
import com.bili.core.model.MemberStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 主页内 Tab，对齐 PiliNara member 页。 */
enum class MemberTab(val label: String) {
    HOME("主页"),
    DYNAMICS("动态"),
    ARCHIVE("投稿"),
}

@HiltViewModel
class MemberViewModel
    @Inject
    constructor(
        private val repository: BiliRepository,
        private val accountRepository: AccountRepository,
    ) : ViewModel() {
    val isLoggedIn: Boolean
        get() = accountRepository.isLoggedIn

    private val _info = MutableStateFlow<MemberInfo?>(null)
    val info: StateFlow<MemberInfo?> = _info

    private val _stats = MutableStateFlow(MemberStats())
    val stats: StateFlow<MemberStats> = _stats

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _tab = MutableStateFlow(MemberTab.HOME)
    val tab: StateFlow<MemberTab> = _tab

    // 投稿
    private val _arcs = MutableStateFlow<List<MemberArc>>(emptyList())
    val arcs: StateFlow<List<MemberArc>> = _arcs
    private val _arcOrder = MutableStateFlow("pubdate")
    val arcOrder: StateFlow<String> = _arcOrder
    private val _arcLoading = MutableStateFlow(false)
    val arcLoading: StateFlow<Boolean> = _arcLoading
    private val _arcHasMore = MutableStateFlow(false)
    val arcHasMore: StateFlow<Boolean> = _arcHasMore
    private var arcPage = 1

    // 动态
    private val _dyns = MutableStateFlow<List<DynamicItem>>(emptyList())
    val dyns: StateFlow<List<DynamicItem>> = _dyns
    private val _dynLoading = MutableStateFlow(false)
    val dynLoading: StateFlow<Boolean> = _dynLoading
    private val _dynHasMore = MutableStateFlow(false)
    val dynHasMore: StateFlow<Boolean> = _dynHasMore
    private var dynOffset = ""

    private var mid = 0L

    fun load(mid: Long) {
        if (this.mid == mid && _info.value != null) return
        this.mid = mid
        _loading.value = true
        _error.value = null
        _info.value = null
        _arcs.value = emptyList()
        _dyns.value = emptyList()
        arcPage = 1
        dynOffset = ""
        viewModelScope.launch {
            runCatching {
                _info.value = repository.memberInfo(mid)
                _stats.value = repository.memberCard(mid)
            }.onFailure { _error.value = it.message ?: "加载主页失败" }
            _loading.value = false
        }
        loadArcs(reset = true)
    }

    fun setTab(tab: MemberTab) {
        if (_tab.value == tab) return
        _tab.value = tab
        if (tab == MemberTab.DYNAMICS && _dyns.value.isEmpty()) loadDynamics(reset = true)
    }

    /** 关注 / 取关（需登录）。 */
    fun toggleFollow() {
        val current = _info.value ?: return
        if (!isLoggedIn) return
        viewModelScope.launch {
            runCatching { repository.followMember(mid, !current.isFollowed) }
                .onSuccess { _info.value = current.copy(isFollowed = !current.isFollowed) }
                .onFailure { AppLog.w("Member", "follow failed", it) }
        }
    }

    fun setArcOrder(order: String) {
        if (_arcOrder.value == order) return
        _arcOrder.value = order
        loadArcs(reset = true)
    }

    fun loadArcs(reset: Boolean) {
        if (mid == 0L || _arcLoading.value) return
        viewModelScope.launch {
            _arcLoading.value = true
            if (reset) {
                arcPage = 1
                _arcs.value = emptyList()
            }
            runCatching { repository.memberArcs(mid, arcPage, _arcOrder.value) }
                .onSuccess { (items, hasMore) ->
                    _arcs.value = if (reset) items else _arcs.value + items
                    _arcHasMore.value = hasMore
                    if (items.isNotEmpty()) arcPage++
                }
                .onFailure { AppLog.w("Member", "arcs failed", it) }
            _arcLoading.value = false
        }
    }

    private fun loadDynamics(reset: Boolean) {
        if (mid == 0L || _dynLoading.value) return
        viewModelScope.launch {
            _dynLoading.value = true
            if (reset) {
                dynOffset = ""
                _dyns.value = emptyList()
            }
            runCatching { repository.memberDynamics(mid, dynOffset) }
                .onSuccess {
                    _dyns.value = if (reset) it.items else _dyns.value + it.items
                    dynOffset = it.offset
                    _dynHasMore.value = it.hasMore
                }
                .onFailure { AppLog.w("Member", "member dyns failed", it) }
            _dynLoading.value = false
        }
    }

    fun loadMoreDynamics() = loadDynamics(reset = false)
}
