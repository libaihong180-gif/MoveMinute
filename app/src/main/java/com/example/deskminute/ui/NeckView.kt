package com.example.deskminute.ui

import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.example.deskminute.data.NeckRepository
import com.example.deskminute.data.Phase
import com.example.deskminute.data.Side
import com.example.deskminute.data.TimedBeat
import kotlin.math.PI

/**
 * 颈部运动动画视图：与节拍器共用时钟推算动作状态（带少量视觉提前量），
 * 支持跟练模式 bind(plan) + start() 与首页卡片演示 startDemo()。
 */
class NeckView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), Choreographer.FrameCallback {

    private data class Cue(
        val stage: Int,
        val side: Side,
        val raiseAt: Long,
        val lowerAt: Long,
        val actionIndex: Int
    )

    private var cues: List<Cue> = emptyList()
    private var accent: Int = NeckRepository.COLOR_FORWARD

    var clock: () -> Long = { 0L }

    private var forward = 0f
    private var side = 0f
    private var dirX = 0f
    private var dirY = 0f
    private var pulse = 0f
    private var currentStage = 0
    private var lastStage = -1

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
                stage = b.stageIndex,
                side = b.side,
                raiseAt = b.atMs,
                lowerAt = lowers[b.actionIndex]?.atMs ?: (b.atMs + 500L),
                actionIndex = b.actionIndex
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
        forward = 0f
        side = 0f
        dirX = 0f
        dirY = 0f
        pulse = 0f
        lastStage = -1
        currentStage = cues.firstOrNull()?.stage ?: 0
        accent = NeckRepository.stages.getOrNull(currentStage)?.accent ?: accent
    }

    private fun buildDemoCues() {
        val out = ArrayList<Cue>()
        var cursor = 200L
        // 第1步：伸脖 → 收回 × 2
        val b1 = 420L
        for (k in 0 until 2) {
            out.add(Cue(NeckRepository.NECK_FORWARD, Side.BOTH, cursor, cursor + b1, k))
            cursor += b1 * 2
        }
        cursor += 140
        // 第2步：左横 / 右横 × 4
        val b2 = 300L
        for (k in 0 until 4) {
            val sd = if (k % 2 == 0) Side.LEFT else Side.RIGHT
            out.add(Cue(NeckRepository.NECK_SIDE, sd, cursor, cursor + b2, k))
            cursor += b2 * 2
        }
        cursor += 140
        // 第3步：米字拉伸 8 个方向
        val b3 = 280L
        for (k in 0 until 8) {
            out.add(Cue(NeckRepository.NECK_STAR, Side.BOTH, cursor, cursor + b3, k))
            cursor += b3 * 2
        }
        cursor += 320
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
        var st = cues.first().stage
        for (c in cues) {
            if (c.raiseAt <= t) st = c.stage else break
        }
        val stageCues = cues.filter { it.stage == st }
        if (st != lastStage) {
            lastStage = st
            forward = 0f
            side = 0f
            dirX = 0f
            dirY = 0f
        }
        currentStage = st
        NeckRepository.stages.getOrNull(st)?.let { accent = it.accent }

        when (st) {
            NeckRepository.NECK_FORWARD -> {
                // 乌龟伸脖：抬拍向前探出，落拍收回
                var target = 0f
                for (c in stageCues) {
                    if (t >= c.raiseAt && t < c.lowerAt) target = 1f
                }
                forward += (target - forward) * if (target > forward) 0.58f else 0.42f
                side += (0f - side) * 0.40f
                dirX += (0f - dirX) * 0.40f
                dirY += (0f - dirY) * 0.40f
            }
            NeckRepository.NECK_SIDE -> {
                // 新疆横脖子舞：头左右水平横移，直接切换不回中
                var target = 0f
                for (c in stageCues) {
                    if (c.raiseAt <= t) {
                        target = if (c.side == Side.LEFT) -1f else 1f
                    } else {
                        break
                    }
                }
                side += (target - side) * 0.56f
                forward += (0f - forward) * 0.40f
                dirX += (0f - dirX) * 0.40f
                dirY += (0f - dirY) * 0.40f
            }
            else -> {
                // 米字拉伸：依次向上、右上、右、右下、下、左下、左、左上拉伸
                var tx = 0f
                var ty = 0f
                for (c in stageCues) {
                    if (c.raiseAt <= t) {
                        val idx = c.actionIndex % 8
                        tx = NeckRepository.STAR_DX[idx]
                        ty = NeckRepository.STAR_DY[idx]
                    } else {
                        break
                    }
                }
                dirX += (tx - dirX) * 0.46f
                dirY += (ty - dirY) * 0.46f
                forward += (0f - forward) * 0.40f
                side += (0f - side) * 0.40f
            }
        }

        var best = 0f
        for (c in stageCues) {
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
        NeckScene.draw(
            canvas,
            width.toFloat(),
            height.toFloat(),
            NeckScene.Pose(
                stage = currentStage,
                forward = forward,
                side = side,
                dirX = dirX,
                dirY = dirY,
                pulse = if (active) pulse else 0f,
                accent = accent
            )
        )
    }
}
