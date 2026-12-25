package com.example.deskminute.ui

import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.example.deskminute.data.ActionKind
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** 首页动作卡片的循环演示动画：左右脚交替做勾脚尖 / 抬脚跟 */
class PreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), Choreographer.FrameCallback {

    private var kind: ActionKind = ActionKind.DORSIFLEX
    private var accent: Int = Palette.LIME
    private val choreo = Choreographer.getInstance()
    private var running = false
    private var startAt = 0L

    fun bind(kind: ActionKind, accent: Int) {
        this.kind = kind
        this.accent = accent
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAt = SystemClock.uptimeMillis()
        start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stop()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && isAttachedToWindow) start() else stop()
    }

    private fun start() {
        if (running) return
        running = true
        choreo.postFrameCallback(this)
    }

    private fun stop() {
        running = false
        choreo.removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        invalidate()
        if (running) choreo.postFrameCallback(this)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val period = 2000f
        val t = ((SystemClock.uptimeMillis() - startAt) % period.toLong()) / period
        val wave = sin(2.0 * Math.PI * t).toFloat()
        val liftLeft = max(0f, wave).pow(0.8f)
        val liftRight = max(0f, -wave).pow(0.8f)
        CoachScene.draw(
            canvas = canvas,
            viewW = width.toFloat(),
            viewH = height.toFloat(),
            kind = kind,
            liftLeft = liftLeft,
            liftRight = liftRight,
            activeLeft = liftLeft > 0.02f,
            activeRight = liftRight > 0.02f,
            accent = accent,
            flashLeft = 0f,
            flashRight = 0f,
            zoom = 1.2f
        )
    }
}
