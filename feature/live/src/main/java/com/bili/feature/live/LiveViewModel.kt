package com.bili.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.common.AppLog
import com.bili.core.data.LiveRepository
import com.bili.core.model.LiveArea
import com.bili.core.model.LiveRoom
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LiveViewModel
    @Inject
    constructor(
        private val repository: LiveRepository,
    ) : ViewModel() {
        private val _areas = MutableStateFlow(defaultAreas)
        val areas: StateFlow<List<LiveArea>> = _areas.asStateFlow()

        private val _selectedArea = MutableStateFlow(defaultAreas.first())
        val selectedArea: StateFlow<LiveArea> = _selectedArea.asStateFlow()

        private val _rooms = MutableStateFlow<List<LiveRoom>>(emptyList())
        val rooms: StateFlow<List<LiveRoom>> = _rooms.asStateFlow()

        private val _loading = MutableStateFlow(false)
        val loading: StateFlow<Boolean> = _loading.asStateFlow()

        private val _appending = MutableStateFlow(false)
        val appending: StateFlow<Boolean> = _appending.asStateFlow()

        private val _error = MutableStateFlow<String?>(null)
        val error: StateFlow<String?> = _error.asStateFlow()

        private var page = 1
        private var hasMore = true

        init {
            viewModelScope.launch {
                // 一级分区接口仅用于补充真实分区（"推荐"为固定首项）
                runCatching { repository.areas() }
                    .onSuccess { list ->
                        if (list.isNotEmpty()) {
                            _areas.value = (listOf(defaultAreas.first()) + list.filter { it.id != 0L }).distinctBy { it.id }
                            if (_selectedArea.value.id == 0L) _selectedArea.value = _areas.value.first()
                        }
                    }
                    .onFailure { AppLog.w("LiveVM", "分区加载失败", it) }
            }
            refresh()
        }

        fun selectArea(area: LiveArea) {
            if (_selectedArea.value.id == area.id) return
            _selectedArea.value = area
            refresh()
        }

        fun retry() = refresh()

        fun refresh() {
            viewModelScope.launch {
                _loading.value = true
                _error.value = null
                runCatching { repository.rooms(1, _selectedArea.value.id) }
                    .onSuccess {
                        _rooms.value = it
                        page = 1
                        hasMore = it.isNotEmpty()
                    }
                    .onFailure { _error.value = it.message ?: "加载直播列表失败" }
                _loading.value = false
            }
        }

        fun loadMore() {
            if (_loading.value || _appending.value || !hasMore) return
            viewModelScope.launch {
                _appending.value = true
                runCatching { repository.rooms(page + 1, _selectedArea.value.id) }
                    .onSuccess {
                        if (it.isNotEmpty()) {
                            _rooms.value = _rooms.value + it
                            page++
                        }
                        hasMore = it.size >= 20
                    }
                    .onFailure { AppLog.w("LiveVM", "加载更多失败", it) }
                _appending.value = false
            }
        }

        private companion object {
            val defaultAreas = listOf(LiveArea(0, "推荐"))
        }
    }
