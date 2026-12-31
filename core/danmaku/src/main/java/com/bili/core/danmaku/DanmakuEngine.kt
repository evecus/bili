package com.bili.core.danmaku

import com.bili.core.model.DanmakuConfig
import com.bili.core.model.DanmakuItem

/** 弹幕排版与生命周期计算，独立于 Android View，便于单测。 */
class DanmakuEngine {
    data class ActiveItem(
        val item: DanmakuItem,
        val x: Float,
        val y: Float,
        val widthPx: Float,
        val fontSizePx: Float,
        val alpha: Float,
    )

    private var sortedItems: List<DanmakuItem> = emptyList()
    private var measureText: (String, Float) -> Float = { text, size -> text.length * size }

    fun setMeasureText(measurer: (String, Float) -> Float) {
        measureText = measurer
    }

    fun submit(items: List<DanmakuItem>) {
        sortedItems = items.sortedBy { it.timeMs }
    }

    fun clear() {
        sortedItems = emptyList()
    }

    fun activeAt(
        positionMs: Long,
        widthPx: Int,
        heightPx: Int,
        config: DanmakuConfig,
        playbackSpeed: Float = 1f,
    ): List<ActiveItem> {
        if (widthPx <= 0 || heightPx <= 0 || !config.enabled) return emptyList()
        val baseSize = (25f * config.scale).coerceIn(10f, 60f)
        val lineHeight = baseSize * 1.35f
        val scrollTracks = ((heightPx * config.area) / lineHeight).toInt().coerceIn(1, 24)
        val fixedTracks = ((heightPx * 0.25f) / lineHeight).toInt().coerceIn(1, 6)
        val scrollFreeAt = LongArray(scrollTracks)
        val topFreeAt = LongArray(fixedTracks)
        val bottomFreeAt = LongArray(fixedTracks)
        val result = mutableListOf<ActiveItem>()

        // 只扫描当前时间前 12 秒窗口内的弹幕，避免随播放时长线性退化。
        val upper = upperBound(positionMs)
        val windowStart = positionMs - 12_000L
        val start = maxOf(0, upper - 600)
        for (i in start until upper) {
            val item = sortedItems[i]
            if (item.timeMs < windowStart) continue
            if (config.blockWords.any { it.isNotBlank() && item.content.contains(it, ignoreCase = true) }) continue

            val fontSize = (item.fontSize * config.scale * 0.85f + baseSize * 0.15f).coerceIn(10f, 72f)
            val textWidth = measureText(item.content, fontSize)
            val elapsed = positionMs - item.timeMs

            when (item.mode) {
                5 -> {
                    val track = findFreeTrack(topFreeAt, item.timeMs, 4500L)
                    if (track < 0 || elapsed > 4500L) continue
                    topFreeAt[track] = item.timeMs + 4500L
                    result += ActiveItem(item, (widthPx - textWidth) / 2f, track * lineHeight, textWidth, fontSize, config.opacity)
                }
                4 -> {
                    val track = findFreeTrack(bottomFreeAt, item.timeMs, 4500L)
                    if (track < 0 || elapsed > 4500L) continue
                    bottomFreeAt[track] = item.timeMs + 4500L
                    result += ActiveItem(
                        item,
                        (widthPx - textWidth) / 2f,
                        heightPx - (track + 1) * lineHeight,
                        textWidth,
                        fontSize,
                        config.opacity,
                    )
                }
                else -> {
                    val speed = (widthPx + textWidth) / 8.5f * config.speed * playbackSpeed
                    val duration = ((widthPx + textWidth) / speed * 1000f).toLong().coerceAtLeast(2500L)
                    if (elapsed > duration) continue
                    val track = findFreeTrack(scrollFreeAt, item.timeMs, ((textWidth + 80f) / speed * 1000L).toLong())
                    if (track < 0) continue
                    val x = widthPx - elapsed / 1000f * speed
                    result += ActiveItem(item, x, track * lineHeight, textWidth, fontSize, config.opacity)
                }
            }
        }
        return result
    }

    private fun upperBound(positionMs: Long): Int {
        var low = 0
        var high = sortedItems.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (sortedItems[mid].timeMs <= positionMs) low = mid + 1 else high = mid
        }
        return low
    }

    private fun findFreeTrack(freeAt: LongArray, startMs: Long, occupyMs: Long): Int {
        val targetEnd = startMs + occupyMs
        for (i in freeAt.indices) {
            if (freeAt[i] <= startMs) {
                freeAt[i] = targetEnd
                return i
            }
        }
        return -1
    }
}
