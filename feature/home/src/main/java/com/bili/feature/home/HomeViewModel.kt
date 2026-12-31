package com.bili.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.cachedIn
import com.bili.core.data.AccountRepository
import com.bili.core.data.BiliRepository
import com.bili.core.data.VideoCardPagingSource
import com.bili.core.model.AccountInfo
import com.bili.core.model.VideoCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.bili.core.common.AppLog
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: BiliRepository,
    private val accountRepository: AccountRepository,
) : ViewModel() {
    private val _tab = MutableStateFlow(1)
    val tab: StateFlow<Int> = _tab.asStateFlow()

    private val _defaultSearch = MutableStateFlow("搜索你感兴趣的内容")
    val defaultSearch: StateFlow<String> = _defaultSearch.asStateFlow()

    /** 顶栏头像（官方样式：左侧用户头像）。 */
    val account: StateFlow<AccountInfo> = accountRepository.account

    /** 消息未读数（登录后显示红点角标）。 */
    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repository.searchDefault() }
                .onSuccess { if (it.isNotBlank()) _defaultSearch.value = it }
                .onFailure { AppLog.w("Home", "searchDefault failed", it) }
            runCatching { accountRepository.refresh() }
            if (account.value.isLogin) {
                runCatching { _unread.value = repository.msgUnread() }
            }
        }
    }

    fun addToView(bvid: String) {
        viewModelScope.launch {
            runCatching { repository.addToView(bvid) }
                .onFailure { AppLog.w("Home", "addToView failed", it) }
        }
    }

    val recommend: Flow<PagingData<VideoCard>> =
        Pager(PagingConfig(pageSize = 20, prefetchDistance = 3)) {
            object : PagingSource<Int, VideoCard>() {
                override fun getRefreshKey(state: PagingState<Int, VideoCard>): Int? = null
                override suspend fun load(params: LoadParams<Int>): LoadResult<Int, VideoCard> =
                    try {
                        val idx = params.key ?: 1
                        val items = repository.recommend(idx)
                        LoadResult.Page(data = items, prevKey = null, nextKey = if (items.isNotEmpty()) idx + 1 else null)
                    } catch (e: Exception) {
                        LoadResult.Error(e)
                    }
            }
        }.flow.cachedIn(viewModelScope)

    val popular: Flow<PagingData<VideoCard>> =
        Pager(PagingConfig(pageSize = 20)) { VideoCardPagingSource { repository.popular(it) } }
            .flow.cachedIn(viewModelScope)

    fun selectTab(index: Int) {
        _tab.value = index
    }
}
