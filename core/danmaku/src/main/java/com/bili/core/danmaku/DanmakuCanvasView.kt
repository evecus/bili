package com.bili.core.danmaku

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.bili.core.model.DanmakuConfig
import com.bili.core.model.DanmakuItem

/** 自绘弹幕画布：每帧只计算可见窗口，避免 Compose 逐条重组。 */
class DanmakuCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    val engine = DanmakuEngine()
    var config: DanmakuConfig = DanmakuConfig()
    var positionProvider: () -> Long = { 0L }
    var speedProvider: () -> Float = { 1f }

    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            strokeWidth = 2f
            letterSpacing = 0f
        }

    init {
        engine.setMeasureText { text, size ->
            paint.textSize = size
            paint.measureText(text)
        }
    }

    fun submit(items: List<DanmakuItem>) = engine.submit(items)

    fun clear() = engine.clear()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val active =
            engine.activeAt(
                positionMs = positionProvider(),
                widthPx = width,
                heightPx = height,
                config = config,
                playbackSpeed = speedProvider(),
            )
        for (a in active) {
            val baseline = a.y + a.fontSizePx
            paint.textSize = a.fontSizePx
            paint.alpha = (a.alpha * 255).toInt().coerceIn(0, 255)
            paint.style = Paint.Style.STROKE
            paint.color = Color.BLACK
            canvas.drawText(a.item.content, a.x + 1f, baseline + 1f, paint)
            paint.style = Paint.Style.FILL
            paint.color = a.item.color
            canvas.drawText(a.item.content, a.x, baseline, paint)
        }
        postInvalidateOnAnimation()
    }
}
