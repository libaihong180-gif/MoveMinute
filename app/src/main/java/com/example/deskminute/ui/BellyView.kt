package com.example.deskminute.ui

import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.example.deskminute.data.BellyRepository
import com.example.deskminute.data.Phase
import com.example.deskminute.data.TimedBeat

/**
 * 瘦肚子动画视图：与节拍器共用时钟推算吸肚子状态（带少量视觉提前量），
 * 支持跟练模式 bind(plan) + start() 与首页卡片循环演示 startDemo()。
 */
class BellyView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), Choreographer.FrameCallback {

    private data class Cue(
        val raiseAt: Long,
        val lowerAt: Long
    )

    private var cues: List<Cue> = emptyList()
    private var accent: Int = BellyRepository.COLOR

    var clock: () -> Long = { 0L }

    private var suck = 0f
    private var pulse = 0f

    private var active = false
    private var demo = false
    private var demoStart = 0L
    private var demoLoopMs = 1L

    /** 视觉提前量：抵消显示刷新与音频输出延迟 */
    private val visualLeadMs = 40L
    private val pulseMs = 190L

    private val choreo: Choreographer = Choreographer.getInstance()

    // ---------- 跟练模式 ----------
    fun bind(plan: List<TimedBeat>, accent: Int) {
        val lowers = plan.filter { it.phase == Phase.LOWER }.associateBy { it.actionIndex }
        cues = plan.filter { it.phase == Phase.RAISE }.map { b ->
            Cue(
                raiseAt = b.atMs,
                lowerAt = lowers[b.actionIndex]?.atMs ?: (b.atMs + 500L)
            )
        }
        this.accent = accent
        resetState()
        invalidate()
    }

    fun start() {
        if (active) return
        demo = false
        active = true
        choreo.postFrameCallback(this)
    }

    fun stop() {
        active = false
        choreo.removeFrameCallback(this)
    }

    @Suppress("UNUSED_PARAMETER")
    fun onBeat(beat: TimedBeat) {
        invalidate()
    }

    // ---------- 首页演示模式 ----------
    fun startDemo() {
        demo = true
        buildDemoCues()
        resetState()
        demoStart = SystemClock.uptimeMillis()
        if (!active) {
            active = true
            choreo.postFrameCallback(this)
        }
    }

    fun stopDemo() {
        if (!demo) return
        demo = false
        active = false
        choreo.removeFrameCallback(this)
    }

    private fun resetState() {
        suck = 0f
        pulse = 0f
        accent = BellyRepository.COLOR
    }

    private fun buildDemoCues() {
        val out = ArrayList<Cue>()
        var cursor = 200L
        val b = 400L
        for (k in 0 until 3) {
            out.add(Cue(cursor, cursor + b))
            cursor += b * 2
        }
        cursor += 300
        cues = out
        demoLoopMs = cursor
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (active) {
            val t = if (demo) {
                (SystemClock.uptimeMillis() - demoStart) % demoLoopMs
            } else {
                clock() + visualLeadMs
            }
            updatePose(t)
        }
        invalidate()
        if (active) choreo.postFrameCallback(this)
    }

    private fun updatePose(t: Long) {
        if (cues.isEmpty()) return
        var target = 0f
        for (c in cues) {
            if (t >= c.raiseAt && t < c.lowerAt) target = 1f
            if (c.raiseAt > t) break
        }
        suck += (target - suck) * if (target > suck) 0.56f else 0.42f

        var best = 0f
        for (c in cues) {
            for (at in longArrayOf(c.raiseAt, c.lowerAt)) {
                val d = t - at
                if (d in 0 until pulseMs) {
                    val p = 1f - d.toFloat() / pulseMs
                    if (p > best) best = p
                }
            }
        }
        pulse = best
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        BellyScene.draw(
            canvas,
            width.toFloat(),
            height.toFloat(),
            BellyScene.Pose(
                suck = suck,
                pulse = if (active) pulse else 0f,
                accent = accent
            )
        )
    }
}
