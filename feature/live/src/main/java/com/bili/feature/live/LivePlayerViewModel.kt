package com.bili.feature.live

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.common.AppLog
import com.bili.core.data.LiveRepository
import com.bili.core.model.LiveRoomInfo
import com.bili.core.model.LiveStreamInfo
import com.bili.core.player.BiliPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LivePlayerViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val repository: LiveRepository,
        val player: BiliPlayer,
    ) : ViewModel() {
        val roomId: Long = savedStateHandle["roomId"] ?: 0L

        private val _info = MutableStateFlow<LiveRoomInfo?>(null)
        val info: StateFlow<LiveRoomInfo?> = _info.asStateFlow()

        private val _stream = MutableStateFlow<LiveStreamInfo?>(null)
        val stream: StateFlow<LiveStreamInfo?> = _stream.asStateFlow()

        private val _loading = MutableStateFlow(true)
        val loading: StateFlow<Boolean> = _loading.asStateFlow()

        private val _error = MutableStateFlow<String?>(null)
        val error: StateFlow<String?> = _error.asStateFlow()

        /** 当前清晰度（qn）；null 表示默认原画。 */
        private val _qn = MutableStateFlow<Int?>(null)
        val qn: StateFlow<Int?> = _qn.asStateFlow()

        /** 当前播放源的候选直链；起播失败自动切换下一个。 */
        private var candidates: List<String> = emptyList()
        private var candidateIndex = 0

        init {
            load()
        }

        fun retry() = load()

        private fun load() {
            viewModelScope.launch {
                _loading.value = true
                _error.value = null
                runCatching { repository.roomInfo(roomId) }
                    .onSuccess { _info.value = it }
                    .onFailure { AppLog.w("LivePlayerVM", "房间信息加载失败", it) }
                runCatching { repository.streamInfo(roomId, _qn.value ?: 10000) }
                    .onSuccess { info ->
                        _stream.value = info
                        if (info.liveStatus != 1) {
                            _error.value = if (info.liveStatus == 0) "主播当前未开播" else "直播间状态异常"
                            candidates = emptyList()
                        } else if (info.urls.isEmpty()) {
                            _error.value = "未获取到可用的直播流"
                        } else {
                            candidates = info.urls
                            candidateIndex = 0
                            startPlayback()
                        }
                    }
                    .onFailure { _error.value = it.message ?: "获取直播流失败" }
                _loading.value = false
            }
        }

        private fun startPlayback() {
            val url = candidates.getOrNull(candidateIndex) ?: return
            player.play(url, startPositionMs = 0L)
        }

        /** 播放错误自动切下一个候选；全部失败则提示重试。 */
        fun onPlaybackError() {
            if (candidateIndex < candidates.lastIndex) {
                candidateIndex++
                AppLog.w("LivePlayerVM", "直播流失败，切换到第 ${candidateIndex + 1} 个候选")
                startPlayback()
            } else {
                _error.value = "直播流播放失败，请重试"
            }
        }

        /** 切换清晰度（保持直播间，重新拉流）。 */
        fun switchQn(qn: Int) {
            _qn.value = qn
            load()
        }

        fun clearError() {
            _error.value = null
        }

        override fun onCleared() {
            // 直播页销毁时停播，避免后台占用带宽（播放器为单例，随后进点播页会重新 play）
            runCatching { player.exoPlayer.stop() }
            super.onCleared()
        }
    }
