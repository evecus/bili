package com.bili.core.danmaku

import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import com.bili.core.model.DanmakuConfig
import com.bili.core.model.DanmakuItem
import master.flame.danmaku.controller.DrawHandler
import master.flame.danmaku.danmaku.model.BaseDanmaku
import master.flame.danmaku.danmaku.model.DanmakuTimer
import master.flame.danmaku.danmaku.model.IDanmakus
import master.flame.danmaku.danmaku.model.IDisplayer
import master.flame.danmaku.danmaku.model.android.DanmakuContext
import master.flame.danmaku.danmaku.model.android.Danmakus
import master.flame.danmaku.danmaku.parser.BaseDanmakuParser
import master.flame.danmaku.ui.widget.DanmakuView
import kotlin.math.abs

private const val BASE_TEXT_DP = 18f
private const val SCROLL_DURATION_MS = 8500f
private const val TICK_MS = 100L

/**
 * 基于 DanmakuFlameMaster 的弹幕视图。
 * DFM 自带时钟不感知倍速 / 暂停 / 拖动，这里在主线程采样播放器状态，让 DFM 时钟跟随播放进度。
 */
class DanmakuCanvasView(context: Context) : DanmakuView(context) {
    var positionProvider: () -> Long = { 0L }
    var speedProvider: () -> Float = { 1f }
    var playingProvider: () -> Boolean = { false }

    /** rate 为 0 表示暂停。主线程写，DFM 线程读。 */
    private class Clock(val positionMs: Long, val atMs: Long, val rate: Float) {
        fun now(maxElapsedMs: Long = Long.MAX_VALUE): Long =
            positionMs + (minOf(SystemClock.uptimeMillis() - atMs, maxElapsedMs) * rate).toLong()
    }

    @Volatile
    private var clock = Clock(0L, 0L, 0f)
    private var running = false
    private var items: List<DanmakuItem> = emptyList()
    private var appliedConfig = DanmakuConfig()
    private val danmakuContext = DanmakuContext.create()

    private val ticker =
        object : Runnable {
            override fun run() {
                sync()
                postDelayed(this, TICK_MS)
            }
        }

    init {
        danmakuContext
            .setDanmakuStyle(IDisplayer.DANMAKU_STYLE_STROKEN, 3f)
            .setDuplicateMergingEnabled(false)
            .setScrollSpeedFactor(SCROLL_DURATION_MS / 9000f)
            .preventOverlapping(
                mapOf(
                    BaseDanmaku.TYPE_SCROLL_RL to true,
                    BaseDanmaku.TYPE_SCROLL_LR to true,
                    BaseDanmaku.TYPE_FIX_TOP to true,
                    BaseDanmaku.TYPE_FIX_BOTTOM to true,
                ),
            )
        applyStyle(appliedConfig)
        enableDanmakuDrawingCache(true)
        setCallback(
            object : DrawHandler.Callback {
                override fun prepared() {
                    post {
                        if (isPrepared) {
                            start(positionProvider())
                            running = true
                        }
                    }
                }

                override fun updateTimer(timer: DanmakuTimer) {
                    timer.update(clock.now(maxElapsedMs = 300L))
                }

                override fun danmakuShown(danmaku: BaseDanmaku) = Unit

                override fun drawingFinished() = Unit
            },
        )
    }

    fun submit(newItems: List<DanmakuItem>) {
        if (newItems === items) return
        items = newItems
        rebuild()
    }

    fun applyConfig(newConfig: DanmakuConfig) {
        if (newConfig == appliedConfig) return
        val old = appliedConfig
        appliedConfig = newConfig
        applyStyle(newConfig)
        if (old.blockWords != newConfig.blockWords) rebuild()
    }

    private fun applyStyle(value: DanmakuConfig) {
        val lines = value.lines.coerceAtLeast(1)
        danmakuContext
            .setScaleTextSize(value.scale)
            .setDanmakuTransparency(value.opacity)
            .setMaximumLines(
                mapOf(
                    BaseDanmaku.TYPE_SCROLL_RL to lines,
                    BaseDanmaku.TYPE_SCROLL_LR to lines,
                    BaseDanmaku.TYPE_FIX_TOP to lines,
                    BaseDanmaku.TYPE_FIX_BOTTOM to lines,
                ),
            )
        if (value.enabled) show() else hide()
    }

    private fun rebuild() {
        release()
        running = false
        invalidate()
        if (items.isNotEmpty()) prepare(ListParser(items, appliedConfig.blockWords), danmakuContext)
    }

    private fun sync() {
        val position = positionProvider()
        val playing = playingProvider()
        val jumped = abs(position - clock.now()) > 1500L
        clock = Clock(position, SystemClock.uptimeMillis(), if (playing) speedProvider() else 0f)
        if (!isPrepared) return
        if (jumped) {
            seekTo(position) // seekTo 会让 DFM 恢复运行，若处于暂停，下一次采样再停下
            running = true
        } else if (playing != running) {
            if (playing) resume() else pause()
            running = playing
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    private class ListParser(
        private val items: List<DanmakuItem>,
        private val blockWords: Set<String>,
    ) : BaseDanmakuParser() {
        // 让滚动时长与屏幕宽度无关（取 DFM 上限 9000ms，再乘速度系数）
        override fun getViewportSizeFactor(): Float = 100f

        override fun parse(): IDanmakus {
            val result = Danmakus(IDanmakus.ST_BY_TIME, false, mContext.baseComparator)
            val density = mDispDensity
            items.forEachIndexed { i, item ->
                if (blockWords.any { it.isNotBlank() && item.content.contains(it, ignoreCase = true) }) return@forEachIndexed
                // 只支持滚动与顶部/底部弹幕，其余类型按右向左滚动处理
                val type = if (item.mode in intArrayOf(1, 4, 5, 6)) item.mode else BaseDanmaku.TYPE_SCROLL_RL
                val danmaku = mContext.mDanmakuFactory.createDanmaku(type, mContext) ?: return@forEachIndexed
                danmaku.time = item.timeMs
                danmaku.text = item.content
                danmaku.textSize = BASE_TEXT_DP * density * (item.fontSize / 25f)
                danmaku.textColor = Color.WHITE
                danmaku.textShadowColor = Color.BLACK
                danmaku.padding = (2 * density).toInt()
                danmaku.index = i
                danmaku.setTimer(mTimer)
                danmaku.flags = mContext.mGlobalFlagValues
                result.addItem(danmaku)
            }
            return result
        }
    }
}
