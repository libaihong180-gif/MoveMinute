package com.example.deskminute.ui

import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.example.deskminute.data.FaceRepository
import com.example.deskminute.data.Phase
import com.example.deskminute.data.Side
import com.example.deskminute.data.TimedBeat
import kotlin.math.PI

/**
 * 瘦脸操动画视图：与节拍器共用时钟推算动作状态（带少量视觉提前量），
 * 支持两种模式：
 * 1) 跟练模式：bind(plan) + start()，由 FaceActivity 驱动；
 * 2) 首页卡片演示：startDemo()，循环演示三步动作。
 */
class FaceView @JvmOverloads constructor(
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
    private var accent: Int = FaceRepository.COLOR_PUFF

    var clock: () -> Long = { 0L }

    private var puff = 0f
    private var tongueSide = 0f
    private var circleAngle = PI.toFloat()
    private var circleAmount = 0f
    private var pulse = 0f
    private var currentStage = 0
    private var lastStage = -1

    private var active = false
    private var demo = false
    private var demoStart = 0L
    private var demoLoopMs = 1L

    /** 视觉提前量：抵消显示刷新与音频输出延迟，脚下 / 鼓包与提示音听感同拍 */
    private val visualLeadMs = 40L
    private val pulseMs = 190L

    private val choreo: Choreographer = Choreographer.getInstance()

    // ---------- 跟练模式 ----------
    fun bind(plan: List<TimedBeat>, accent: Int) {
        val lowers = plan.filter { it.phase == Phase.LOWER }.associateBy { it.actionIndex }
        cues = plan.filter { it.phase == Phase.RAISE }.map { b ->
            val c = Cue(
                stage = b.stageIndex,
                side = b.side,
                raiseAt = b.atMs,
                lowerAt = lowers[b.actionIndex]?.atMs ?: (b.atMs + 500L),
                actionIndex = b.actionIndex
            )
            c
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

    /** 节拍回调只负责催一帧；动作状态全部由时钟推算 */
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
        puff = 0f
        tongueSide = 0f
        circleAngle = PI.toFloat()
        circleAmount = 0f
        pulse = 0f
        lastStage = -1
        currentStage = cues.firstOrNull()?.stage ?: 0
        accent = FaceRepository.stages.getOrNull(currentStage)?.accent ?: accent
    }

    private fun buildDemoCues() {
        val out = ArrayList<Cue>()
        var cursor = 200L
        // 第1步：鼓腮 → 吸脸 × 2
        val b1 = 430L
        for (k in 0 until 2) {
            out.add(Cue(FaceRepository.PUFF, Side.BOTH, cursor, cursor + b1, k))
            cursor += b1 * 2
        }
        cursor += 120
        // 第2步：左顶 / 右顶 交替 × 4
        val b2 = 300L
        for (k in 0 until 4) {
            val side = if (k % 2 == 0) Side.LEFT else Side.RIGHT
            out.add(Cue(FaceRepository.TONGUE_SIDE, side, cursor, cursor + b2, k))
            cursor += b2 * 2
        }
        cursor += 120
        // 第3步：转圈两整圈（8 步 × 2）
        val b3 = 220L
        for (k in 0 until FaceRepository.CIRCLE_STEPS * 2) {
            out.add(Cue(FaceRepository.TONGUE_CIRCLE, Side.BOTH, cursor, cursor + b3, k))
            cursor += b3 * 2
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

    /** 由时间轴推算并平滑当前动画姿态 */
    private fun updatePose(t: Long) {
        if (cues.isEmpty()) return
        var st = cues.first().stage
        for (c in cues) {
            if (c.raiseAt <= t) st = c.stage else break
        }
        val stageCues = cues.filter { it.stage == st }
        if (st != lastStage) {
            lastStage = st
            puff = 0f
            tongueSide = 0f
            circleAmount = 0f
            circleAngle = PI.toFloat()
        }
        currentStage = st
        FaceRepository.stages.getOrNull(st)?.let { accent = it.accent }

        when (st) {
            FaceRepository.PUFF -> {
                var target = 0f
                for (c in stageCues) {
                    val span = (c.lowerAt - c.raiseAt) * 2
                    if (t >= c.raiseAt && t < c.lowerAt) target = 1f
                    else if (t >= c.lowerAt && t < c.raiseAt + span) target = -1f
                }
                val flip = target != 0f && target * puff < 0f
                puff += (target - puff) * if (flip) 0.40f else 0.58f
                tongueSide += (0f - tongueSide) * 0.40f
                circleAmount += (0f - circleAmount) * 0.30f
            }
            FaceRepository.TONGUE_SIDE -> {
                var target = 0f
                for (c in stageCues) {
                    if (t >= c.raiseAt && t < c.lowerAt) {
                        target = if (c.side == Side.LEFT) -1f else 1f
                    }
                }
                tongueSide += (target - tongueSide) * 0.62f
                puff += (0f - puff) * 0.40f
                circleAmount += (0f - circleAmount) * 0.30f
            }
            else -> {
                val stepAng = (2.0 * PI / FaceRepository.CIRCLE_STEPS).toFloat()
                var angle = PI.toFloat()
                var found = false
                for (c in stageCues) {
                    val span = (c.lowerAt - c.raiseAt) * 2f
                    val rel = (t - c.raiseAt).toFloat()
                    if (rel >= 0f && rel < span) {
                        angle = PI.toFloat() + (c.actionIndex + rel / span) * stepAng
                        found = true
                        break
                    }
                }
                if (!found) {
                    val last = stageCues.lastOrNull()
                    if (last != null && t >= last.raiseAt) {
                        angle = PI.toFloat() + (last.actionIndex + 1) * stepAng
                    }
                }
                circleAngle = angle
                val first = stageCues.firstOrNull()
                val targetAmt = if (first != null && t >= first.raiseAt) 1f else 0f
                circleAmount += (targetAmt - circleAmount) * 0.20f
                puff += (0f - puff) * 0.40f
                tongueSide += (0f - tongueSide) * 0.40f
            }
        }

        // 拍点脉冲：每个拍（抬 / 落）都给一次 1 → 0 的闪光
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
        FaceScene.draw(
            canvas,
            width.toFloat(),
            height.toFloat(),
            FaceScene.Pose(
                stage = currentStage,
                puff = puff,
                tongueSide = tongueSide,
                circleAngle = circleAngle,
                circleAmount = circleAmount,
                pulse = if (active) pulse else 0f,
                accent = accent
            )
        )
    }
}
