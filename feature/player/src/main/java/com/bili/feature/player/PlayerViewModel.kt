package com.bili.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bili.core.data.AccountRepository
import com.bili.core.data.AppSettings
import com.bili.core.data.BiliRepository
import com.bili.core.data.DownloadRepository
import com.bili.core.data.SettingsRepository
import com.bili.core.model.ChapterSegment
import com.bili.core.model.CommentItem
import com.bili.core.model.DanmakuConfig
import com.bili.core.model.DanmakuItem
import com.bili.core.model.DownloadTask
import com.bili.core.model.MemberStats
import com.bili.core.model.PlaybackInfo
import com.bili.core.model.SubtitleCue
import com.bili.core.model.SubtitleTrack
import com.bili.core.model.VideoDetail
import com.bili.core.common.AppLog
import com.bili.core.player.BiliPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    val player: BiliPlayer,
    private val repository: BiliRepository,
    private val settingsRepository: SettingsRepository,
    private val downloadRepository: DownloadRepository,
    val account: AccountRepository,
) : ViewModel() {
    private val _detail = MutableStateFlow<VideoDetail?>(null)
    val detail: StateFlow<VideoDetail?> = _detail.asStateFlow()

    private val _playback = MutableStateFlow<PlaybackInfo?>(null)
    val playback: StateFlow<PlaybackInfo?> = _playback.asStateFlow()

    private val _subtitles = MutableStateFlow<List<SubtitleTrack>>(emptyList())
    val subtitles: StateFlow<List<SubtitleTrack>> = _subtitles.asStateFlow()

    private val _danmaku = MutableStateFlow<List<DanmakuItem>>(emptyList())
    val danmaku: StateFlow<List<DanmakuItem>> = _danmaku.asStateFlow()

    private val _danmakuConfig = MutableStateFlow(DanmakuConfig())
    val danmakuConfig: StateFlow<DanmakuConfig> = _danmakuConfig.asStateFlow()

    private val _quality = MutableStateFlow(80)
    val quality: StateFlow<Int> = _quality.asStateFlow()

    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _selectedSubtitle = MutableStateFlow<SubtitleTrack?>(null)
    val selectedSubtitle: StateFlow<SubtitleTrack?> = _selectedSubtitle.asStateFlow()

    private val _cues = MutableStateFlow<List<SubtitleCue>>(emptyList())

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _comments = MutableStateFlow<List<CommentItem>>(emptyList())
    val comments: StateFlow<List<CommentItem>> = _comments.asStateFlow()

    /** 当前视频是否已离线缓存。 */
    private val _cached = MutableStateFlow(false)
    val cached: StateFlow<Boolean> = _cached.asStateFlow()

    private val _commentLoading = MutableStateFlow(false)
    val commentLoading: StateFlow<Boolean> = _commentLoading.asStateFlow()

    // ---- 官方播放页状态 ----

    /** UP 主统计（粉丝数 / 投稿数），用于 UP 行 "7粉丝 1视频"。 */
    private val _upStats = MutableStateFlow<MemberStats?>(null)
    val upStats: StateFlow<MemberStats?> = _upStats.asStateFlow()

    /** 是否已关注 UP 主。 */
    private val _isFollowed = MutableStateFlow(false)
    val isFollowed: StateFlow<Boolean> = _isFollowed.asStateFlow()

    /** "N人正在看"（x/player/online/total）。 */
    private val _onlineText = MutableStateFlow("")
    val onlineText: StateFlow<String> = _onlineText.asStateFlow()

    /** 章节分段（view_points）。 */
    private val _chapters = MutableStateFlow<List<ChapterSegment>>(emptyList())
    val chapters: StateFlow<List<ChapterSegment>> = _chapters.asStateFlow()

    /** 视频标签，官方播放页 "# 标签" chip。 */
    private val _tags = MutableStateFlow<List<String>>(emptyList())
    val tags: StateFlow<List<String>> = _tags.asStateFlow()

    private val _liked = MutableStateFlow(false)
    val liked: StateFlow<Boolean> = _liked.asStateFlow()

    private val _coinAdded = MutableStateFlow(false)
    val coinAdded: StateFlow<Boolean> = _coinAdded.asStateFlow()

    /** 评论排序：2=按热度 0=按时间。 */
    private val _commentSort = MutableStateFlow("2")
    val commentSort: StateFlow<String> = _commentSort.asStateFlow()

    /** 一次性 toast 提示（点赞/投币/关注/弹幕结果）。 */
    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private var commentPage = 1
    private var commentHasMore = true

    private var currentBvid: String = ""
    private var currentCid: Long = 0L

    /** 当前播放源的候选直链（正规 CDN 优先）；起播失败时自动切换下一个候选。 */
    private var candidates: List<String> = emptyList()
    private var candidateIndex = 0
    private var switchingCandidate = false
    private var urlRefreshAttempted = false

    init {
        viewModelScope.launch {
            player.error.collect { err ->
                if (err == null || switchingCandidate) return@collect
                // 播放失败自动 fallback：先换下一个候选直链；候选耗尽则重新拉一次
                // playurl 获取新签名 URL（URL 染色/签名失效场景），保留进度。
                if (candidateIndex < candidates.lastIndex) {
                    switchingCandidate = true
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    candidateIndex++
                    AppLog.w("PlayerVM", "候选直链失败，切换到第 ${candidateIndex + 1} 个候选")
                    startPlayback(pos)
                    switchingCandidate = false
                } else if (!urlRefreshAttempted) {
                    switchingCandidate = true
                    urlRefreshAttempted = true
                    AppLog.w("PlayerVM", "所有候选均失败，重新拉取播放源")
                    loadStream(0L)
                    switchingCandidate = false
                }
            }
        }
    }

    fun load(
        bvid: String,
        cid: Long,
        settings: AppSettings,
        startPositionMs: Long = 0L,
    ) {
        currentBvid = bvid
        currentCid = cid
        _quality.value = settings.defaultQuality
        _danmakuConfig.value =
            DanmakuConfig(
                enabled = settings.danmakuEnabled,
                opacity = settings.danmakuOpacity,
                scale = settings.danmakuScale,
                lines = settings.danmakuLines,
                topMargin = settings.danmakuTopMargin,
            )
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            _comments.value = emptyList()
            _upStats.value = null
            _isFollowed.value = false
            _onlineText.value = ""
            _chapters.value = emptyList()
            _tags.value = emptyList()
            _liked.value = false
            _coinAdded.value = false
            commentPage = 1
            commentHasMore = true
            runCatching { repository.videoDetail(bvid) }
                .onSuccess { detail ->
                    _detail.value = detail
                    loadComments(detail.aid, append = false)
                    // 官方播放页附属信息：标签 / UP 统计与关注态
                    launch {
                        _tags.value = runCatching { repository.archiveTags(detail.aid) }.getOrDefault(emptyList())
                    }
                    launch {
                        val mid = detail.owner.mid
                        if (mid > 0L) {
                            _upStats.value = runCatching { repository.memberCard(mid) }.getOrNull()
                            _isFollowed.value =
                                runCatching { repository.memberInfo(mid) }.getOrNull()?.isFollowed ?: false
                        }
                    }
                }
                .onFailure { _error.value = it.message ?: "加载视频信息失败" }

            val resolvedCid = if (cid > 0L) cid else _detail.value?.cid ?: 0L
            currentCid = resolvedCid
            if (resolvedCid == 0L) {
                _loading.value = false
                return@launch
            }
            // 离线缓存命中：直接播本地 MP4，弹幕读本地文件，不走网络
            val cachedEntry = downloadRepository.isCached(bvid, resolvedCid)
            _cached.value = cachedEntry != null
            if (cachedEntry != null) {
                player.play(cachedEntry.filePath, startPositionMs = startPositionMs)
                player.setSpeed(_speed.value)
                if (cachedEntry.danmakuPath.isNotBlank()) {
                    _danmaku.value = downloadRepository.cachedDanmaku(cachedEntry.danmakuPath)
                }
                launch { runCatching { repository.subtitles(bvid, resolvedCid) }.onSuccess { _subtitles.value = it } }
                _loading.value = false
                return@launch
            }
            loadStream(startPositionMs)

            launch { runCatching { repository.subtitles(bvid, resolvedCid) }.onSuccess { _subtitles.value = it } }
            launch {
                runCatching { repository.danmaku(resolvedCid, _detail.value?.duration ?: 0L) }
                    .onSuccess { _danmaku.value = it }
            }
            launch {
                _chapters.value = runCatching { repository.viewPoints(bvid, resolvedCid) }.getOrDefault(emptyList())
            }
            launch {
                _onlineText.value =
                    runCatching { repository.onlineTotal(_detail.value?.aid ?: 0L, resolvedCid, bvid) }.getOrDefault("")
            }
            _loading.value = false
        }
    }

    private suspend fun loadStream(startPositionMs: Long) {
        runCatching { repository.playUrl(currentBvid, currentCid, _quality.value, fnval = 0) }
            .onSuccess { info ->
                _playback.value = info
                candidates = info.durlUrls
                candidateIndex = 0
                urlRefreshAttempted = false
                if (candidates.isNotEmpty()) {
                    startPlayback(startPositionMs)
                    player.setSpeed(_speed.value)
                } else {
                    _error.value = "未获取到可播放的视频流（${info.message}）"
                }
            }
            .onFailure { _error.value = it.message ?: "获取播放地址失败" }
    }

    private fun startPlayback(startPositionMs: Long) {
        val url = candidates.getOrNull(candidateIndex)
        if (url == null) {
            _error.value = "所有播放源均不可用"
            return
        }
        player.play(url, startPositionMs = startPositionMs)
    }

    /** 播放出错后重试：从当前进度重新拉流。 */
    fun retryPlayback() {
        viewModelScope.launch { loadStream(player.currentPosition.coerceAtLeast(0L)) }
    }

    fun changeQuality(qn: Int) {
        if (qn == _quality.value) return
        _quality.value = qn
        viewModelScope.launch {
            val keep = player.currentPosition
            loadStream(keep)
        }
    }

    /** 切换分 P：进度从 0 开始。 */
    fun changePage(pageCid: Long) {
        if (pageCid == currentCid) return
        currentCid = pageCid
        _danmaku.value = emptyList()
        _subtitles.value = emptyList()
        _selectedSubtitle.value = null
        _cues.value = emptyList()
        viewModelScope.launch {
            loadStream(0L)
            launch { runCatching { repository.subtitles(currentBvid, pageCid) }.onSuccess { _subtitles.value = it } }
            launch {
                runCatching { repository.danmaku(pageCid, _detail.value?.duration ?: 0L) }
                    .onSuccess { _danmaku.value = it }
            }
            launch {
                _chapters.value = runCatching { repository.viewPoints(currentBvid, pageCid) }.getOrDefault(emptyList())
            }
        }
    }

    fun changeSpeed(value: Float) {
        _speed.value = value
        player.setSpeed(value)
    }

    fun setDanmakuEnabled(enabled: Boolean) {
        _danmakuConfig.value = _danmakuConfig.value.copy(enabled = enabled)
        persistDanmaku()
    }

    fun setDanmakuScale(scale: Float) {
        _danmakuConfig.value = _danmakuConfig.value.copy(scale = scale)
        persistDanmaku()
    }

    fun setDanmakuOpacity(opacity: Float) {
        _danmakuConfig.value = _danmakuConfig.value.copy(opacity = opacity)
        persistDanmaku()
    }

    fun setDanmakuLines(lines: Int) {
        _danmakuConfig.value = _danmakuConfig.value.copy(lines = lines)
        persistDanmaku()
    }

    fun setDanmakuTopMargin(dp: Int) {
        _danmakuConfig.value = _danmakuConfig.value.copy(topMargin = dp)
        persistDanmaku()
    }

    private fun persistDanmaku() {
        viewModelScope.launch {
            val c = _danmakuConfig.value
            settingsRepository.update {
                it.copy(
                    danmakuEnabled = c.enabled,
                    danmakuScale = c.scale,
                    danmakuOpacity = c.opacity,
                    danmakuLines = c.lines,
                    danmakuTopMargin = c.topMargin,
                )
            }
        }
    }

    fun selectSubtitle(track: SubtitleTrack?) {
        _selectedSubtitle.value = track
        _cues.value = emptyList()
        if (track == null) return
        viewModelScope.launch {
            runCatching { repository.subtitleCues(track.subtitleUrl) }
                .onSuccess { _cues.value = it }
        }
    }

    fun currentSubtitle(positionMs: Long): String? =
        _cues.value.firstOrNull { it.fromMs <= positionMs && positionMs <= it.toMs }?.text

    // ---- 评论 ----

    fun loadMoreComments() {
        val aid = _detail.value?.aid ?: return
        if (!commentHasMore || _commentLoading.value) return
        loadComments(aid, append = true)
    }

    private fun loadComments(aid: Long, append: Boolean) {
        viewModelScope.launch {
            _commentLoading.value = true
            runCatching { repository.comments(aid, commentPage, sort = _commentSort.value) }
                .onSuccess { result ->
                    _comments.value = if (append) _comments.value + result.items else result.items
                    commentHasMore = result.hasMore
                    commentPage = result.nextPage
                }
            _commentLoading.value = false
        }
    }

    /** 切换评论排序（按热度 / 按时间），从第一页重新加载。 */
    fun setCommentSort(sort: String) {
        if (sort == _commentSort.value) return
        val aid = _detail.value?.aid ?: return
        _commentSort.value = sort
        commentPage = 1
        commentHasMore = true
        _comments.value = emptyList()
        loadComments(aid, append = false)
    }

    // ---- 互动 ----

    fun toggleLike() {
        val aid = _detail.value?.aid ?: return
        viewModelScope.launch {
            runCatching { repository.like(aid, !_liked.value) }
                .onSuccess {
                    _liked.value = !_liked.value
                    val stat = _detail.value?.stat ?: return@onSuccess
                    _detail.value = _detail.value?.copy(stat = stat.copy(like = stat.like + if (_liked.value) 1 else -1))
                    _toast.value = if (_liked.value) "已点赞" else "已取消点赞"
                }
                .onFailure { _toast.value = it.message ?: "点赞失败" }
        }
    }

    fun addCoin() {
        val aid = _detail.value?.aid ?: return
        viewModelScope.launch {
            runCatching { repository.addCoin(aid) }
                .onSuccess {
                    _coinAdded.value = true
                    val stat = _detail.value?.stat ?: return@onSuccess
                    _detail.value = _detail.value?.copy(stat = stat.copy(coin = stat.coin + 1))
                    _toast.value = "投币成功（1 枚）"
                }
                .onFailure { _toast.value = it.message ?: "投币失败" }
        }
    }

    /** 收藏到默认收藏夹（第一个创建的文件夹）。 */
    fun favoriteDefault() {
        val aid = _detail.value?.aid ?: return
        viewModelScope.launch {
            runCatching {
                val mid = account.account.value.mid
                val folder = repository.favFolders(mid).firstOrNull()
                    ?: throw com.bili.core.common.BiliException.Api(-400, "未找到可用收藏夹")
                repository.favorite(aid, folder.id, true)
            }
                .onSuccess {
                    val stat = _detail.value?.stat ?: return@onSuccess
                    _detail.value = _detail.value?.copy(stat = stat.copy(favorite = stat.favorite + 1))
                    _toast.value = "已收藏"
                }
                .onFailure { _toast.value = it.message ?: "收藏失败" }
        }
    }

    /** 关注 / 取关当前 UP 主。 */
    fun toggleFollow() {
        val mid = _detail.value?.owner?.mid ?: return
        if (mid == 0L) return
        viewModelScope.launch {
            runCatching { repository.followMember(mid, !_isFollowed.value) }
                .onSuccess {
                    _isFollowed.value = !_isFollowed.value
                    _toast.value = if (_isFollowed.value) "关注成功" else "已取消关注"
                }
                .onFailure { _toast.value = it.message ?: "操作失败" }
        }
    }

    /** 发送弹幕到当前进度。 */
    fun sendDanmaku(msg: String) {
        val text = msg.trim()
        if (text.isEmpty() || currentCid == 0L) return
        viewModelScope.launch {
            runCatching { repository.sendDanmaku(currentCid, text, player.currentPosition / 1000) }
                .onSuccess { _toast.value = "弹幕发送成功" }
                .onFailure { _toast.value = it.message ?: "弹幕发送失败" }
        }
    }

    fun consumeToast() {
        _toast.value = null
    }

    /** 当前播放位置所在的章节标题（控制层 "章节 · xxx" 标签）。 */
    fun currentChapterTitle(positionMs: Long): String? =
        _chapters.value.lastOrNull { positionMs >= it.fromMs && positionMs < it.toMs }?.title

    fun addToView() {
        viewModelScope.launch { runCatching { repository.addToView(currentBvid) } }
    }

    // ---- 离线缓存 ----

    /** 发起离线缓存（自动下载 DASH 并合成为 MP4）。 */
    fun startDownload() {
        val detail = _detail.value ?: return
        if (currentCid == 0L) return
        downloadRepository.enqueue(
            bvid = currentBvid,
            cid = currentCid,
            aid = detail.aid,
            title = detail.title,
            cover = detail.pic,
            upName = detail.owner.name,
            qn = _quality.value,
            durationSec = detail.duration,
        )
    }

    /** 当前视频的缓存任务状态（进行中/完成/失败），无则返回 null。 */
    fun downloadTask(): StateFlow<DownloadTask?> =
        downloadRepository.tasks
            .map { list -> list.lastOrNull { it.bvid == currentBvid && it.cid == currentCid } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 缓存完成后刷新本地命中状态。 */
    fun refreshCached() {
        _cached.value = downloadRepository.isCached(currentBvid, currentCid) != null
    }

    fun reportProgress() {
        val bvid = currentBvid
        val cid = currentCid
        val progress = player.currentPosition / 1000
        if (bvid.isBlank() || cid == 0L || progress <= 0L) return
        viewModelScope.launch { runCatching { repository.reportPlayProgress(bvid, cid, progress) } }
    }

    override fun onCleared() {
        reportProgress()
        super.onCleared()
    }
}
