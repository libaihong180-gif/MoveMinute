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
    /** 舌头转圈周期：固定 1.3 秒转完一圈口腔，与节拍动作数解耦 */
    private val circlePeriodMs = 1300f
    /** 正转圈数：正转 20 圈后反向再转 20 圈 */
    private val circleTurns = 20f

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
                // 左顶完直接换右顶，中间不收回：保持上一次的顶腮方向直到下一拍切换
                var target = 0f
                for (c in stageCues) {
                    if (c.raiseAt <= t) {
                        target = if (c.side == Side.LEFT) -1f else 1f
                    } else {
                        break
                    }
                }
                tongueSide += (target - tongueSide) * 0.62f
                puff += (0f - puff) * 0.40f
                circleAmount += (0f - circleAmount) * 0.30f
            }
            else -> {
                // 转圈：固定 1.3 秒一圈；正转 20 圈后反向转 20 圈
                val first = stageCues.firstOrNull()
                var angle = PI.toFloat()
                if (first != null && t >= first.raiseAt) {
                    val elapsed = (t - first.raiseAt).toFloat()
                    if (demo) {
                        // 首页演示：正转 3 圈 → 反转 3 圈循环展示
                        val period = 620f
                        val half = 3f * period
                        val cyc = elapsed % (half * 2f)
                        val turns = if (cyc < half) cyc / period else (half * 2f - cyc) / period
                        angle = PI.toFloat() + turns * (2f * PI.toFloat())
                    } else {
                        val turns = (elapsed / circlePeriodMs).coerceAtMost(circleTurns * 2f)
                        val rev = if (turns <= circleTurns) turns else circleTurns * 2f - turns
                        angle = PI.toFloat() + rev * (2f * PI.toFloat())
                    }
                }
                circleAngle = angle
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
