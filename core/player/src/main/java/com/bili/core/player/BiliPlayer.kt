package com.bili.core.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.ExoPlayer
import com.bili.core.common.AppLog
import com.bili.core.network.BiliHttpClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 基于 Media3 ExoPlayer 的播放内核；P1 使用 B站 durl 直链，清晰度切换保持进度。 */
@Singleton
class BiliPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    http: BiliHttpClient,
) {
    val exoPlayer: ExoPlayer

    private val _error = MutableStateFlow<String?>(null)

    /** 最近一次播放错误（UI 可观察）；设置新播放源时清空。 */
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        val okHttpFactory =
            OkHttpDataSource.Factory(http.mediaOkHttpClient())
                .setUserAgent(http.cdnUserAgent)
                .setDefaultRequestProperties(mapOf("Referer" to "https://www.bilibili.com/"))
        // DefaultDataSource 让 file://（离线缓存的本地 MP4）与 https://（CDN 直链）都能播
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(dataSourceFactory)
        exoPlayer =
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(mediaSourceFactory)
                .setHandleAudioBecomingNoisy(true)
                .build()
        exoPlayer.addListener(
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    AppLog.e("Player", "playback error ${error.errorCodeName} code=${error.errorCode}", error)
                    val cause = error.cause?.message?.takeIf { it.isNotBlank() }?.let { "（$it）" }.orEmpty()
                    _error.value = "播放失败：${error.errorCodeName}$cause"
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) _error.value = null
                }
            },
        )
    }

    fun play(
        url: String,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true,
    ) {
        _error.value = null
        exoPlayer.stop()
        exoPlayer.setMediaItem(MediaItem.fromUri(url))
        exoPlayer.playWhenReady = autoPlay
        exoPlayer.prepare()
        if (startPositionMs > 0L) exoPlayer.seekTo(startPositionMs)
    }

    fun switchUrl(url: String, keepPositionMs: Long) = play(url, keepPositionMs, exoPlayer.playWhenReady)

    fun setSpeed(speed: Float) {
        exoPlayer.playbackParameters = exoPlayer.playbackParameters.withSpeed(speed)
    }

    /** 停止播放并清空媒体项（退出播放页时调用，不做后台播放）。 */
    fun stop() {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
    }

    val currentPosition: Long get() = exoPlayer.currentPosition
    val duration: Long get() = exoPlayer.duration
    val isPlaying: Boolean get() = exoPlayer.isPlaying

    fun release() = exoPlayer.release()
}
