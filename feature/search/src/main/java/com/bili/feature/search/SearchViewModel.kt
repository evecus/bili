package com.bili.feature.search

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.data.BiliRepository
import com.bili.core.model.PageResult
import com.bili.core.model.VideoCard
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: BiliRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val prefs = context.applicationContext.getSharedPreferences("bili_search_history", Context.MODE_PRIVATE)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _hint = MutableStateFlow("搜索你感兴趣的内容")
    val hint: StateFlow<String> = _hint.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _trending = MutableStateFlow<List<String>>(emptyList())
    val trending: StateFlow<List<String>> = _trending.asStateFlow()

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    private val _result = MutableStateFlow<PageResult<VideoCard>>(PageResult(emptyList(), false, 1))
    val result: StateFlow<PageResult<VideoCard>> = _result.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var hasSearched = false

    init {
        viewModelScope.launch {
            runCatching { repository.searchDefault() }.onSuccess { _hint.value = it }
            runCatching { repository.searchTrending() }.onSuccess { _trending.value = it }
        }
    }

    private fun loadHistory(): List<String> =
        prefs.getString("items", "").orEmpty().split('\n').filter(String::isNotBlank).take(20)

    private fun saveHistory(list: List<String>) {
        prefs.edit().putString("items", list.joinToString("\n")).apply()
        _history.value = list
    }

    fun addHistory(keyword: String) {
        val next = (listOf(keyword) + loadHistory().filter { it != keyword }).distinct().take(20)
        saveHistory(next)
    }

    fun removeHistory(keyword: String) = saveHistory(loadHistory().filter { it != keyword })
    fun clearHistory() = saveHistory(emptyList())

    fun onQueryChange(value: String) {
        _query.value = value
        viewModelScope.launch {
            runCatching { repository.searchSuggest(value) }.onSuccess { _suggestions.value = it }
        }
    }

    fun search(keyword: String = _query.value) {
        if (keyword.isBlank()) return
        _query.value = keyword
        _suggestions.value = emptyList()
        addHistory(keyword)
        hasSearched = true
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            runCatching { repository.search(keyword, 1) }
                .onSuccess { _result.value = it }
                .onFailure { _error.value = it.message ?: "搜索失败" }
            _loading.value = false
        }
    }

    fun loadMore() {
        val keyword = _query.value
        val nextPage = _result.value.nextPage
        if (!hasSearched || !_result.value.hasMore || _loading.value) return
        viewModelScope.launch {
            _loading.value = true
            runCatching { repository.search(keyword, nextPage) }
                .onSuccess { res ->
                    _result.value = _result.value.copy(
                        items = _result.value.items + res.items,
                        hasMore = res.hasMore,
                        nextPage = res.nextPage,
                    )
                }
                .onFailure { _error.value = it.message ?: "加载更多失败" }
            _loading.value = false
        }
    }
}
