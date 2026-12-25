package com.example.deskminute.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.example.deskminute.data.ActionKind
import com.example.deskminute.data.Phase
import com.example.deskminute.data.Side
import com.example.deskminute.data.TimedBeat
import kotlin.math.min

/**
 * 跟练主视觉：
 * 上半为双落道节奏打击面板（亮棒随节拍下落、触线瞬间落点亮棒闪光 + 扩散光环），
 * 下半为 CoachScene 坐姿教练脚部动画。
 *
 * 视觉状态全部由与节拍器相同的时钟推算，并带少量提前量（visualLeadMs）抵消显示刷新与音频输出延迟，
 * 使「亮棒触线闪光 / 脚下抬起 / 提示音」听感同拍；命中瞬间还有一道光束从落点往下落入脚部区域，
 * 把上下两块视觉连成同一个节奏动作。
 */
class TrainingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), Choreographer.FrameCallback {

    /** 一个动作：抬起拍 / 回落拍的时间与脚别 */
    private data class Cue(val side: Side, val raiseAt: Long, val lowerAt: Long)

    private var cues: List<Cue> = emptyList()
    private var kind: ActionKind = ActionKind.DORSIFLEX
    private var accent: Int = Palette.LIME

    var clock: () -> Long = { 0L }

    private var liftLeft = 0f
    private var liftRight = 0f
    private var targetLeft = 0f
    private var targetRight = 0f
    private var activeLeft = false
    private var activeRight = false
    private var notesOn = false
    private var running = false

    /** 视觉提前量：抵消音频输出与屏幕刷新延迟，避免亮条闪光听感上落后于提示音 */
    private val visualLeadMs = 40L
    /** 命中脉冲持续时间 */
    private val pulseMs = 190L
    private val travelMs = 450L
    private val density = resources.displayMetrics.density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val boldFace: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

    private val choreo: Choreographer = Choreographer.getInstance()

    override fun doFrame(frameTimeNanos: Long) {
        if (running) syncPhysics(clock() + visualLeadMs)
        invalidate()
        if (running) choreo.postFrameCallback(this)
    }

    fun bind(plan: List<TimedBeat>, kind: ActionKind, accent: Int) {
        val lowers = plan.filter { it.phase == Phase.LOWER }.associateBy { it.actionIndex }
        cues = plan.filter { it.phase == Phase.RAISE }.map { b ->
            Cue(b.side, b.atMs, lowers[b.actionIndex]?.atMs ?: (b.atMs + 500L))
        }
        this.kind = kind
        this.accent = accent
        liftLeft = 0f
        liftRight = 0f
        targetLeft = 0f
        targetRight = 0f
        activeLeft = false
        activeRight = false
        notesOn = false
        invalidate()
    }

    fun start() {
        notesOn = true
        if (running) return
        running = true
        choreo.postFrameCallback(this)
    }

    fun stop() {
        running = false
        choreo.removeFrameCallback(this)
    }

    /** 节拍回调只负责催一帧刷新；视觉状态全部由时钟推算，不依赖回调到达时刻 */
    @Suppress("UNUSED_PARAMETER")
    fun onBeat(beat: TimedBeat) {
        invalidate()
    }

    /** 按时间轴推算当前应抬起的脚与活动侧，并做快速跟随 */
    private fun syncPhysics(t: Long) {
        var wantLeft = 0f
        var wantRight = 0f
        var actL = false
        var actR = false
        for (c in cues) {
            if (t >= c.raiseAt && t < c.lowerAt) {
                when (c.side) {
                    Side.LEFT -> { wantLeft = 1f; actL = true }
                    Side.RIGHT -> { wantRight = 1f; actR = true }
                    Side.BOTH -> { wantLeft = 1f; wantRight = 1f; actL = true; actR = true }
                }
            }
        }
        targetLeft = wantLeft
        targetRight = wantRight
        activeLeft = actL
        activeRight = actR
        // 抬起几乎同帧到位（快速响应），回落稍缓
        liftLeft += (targetLeft - liftLeft) * if (targetLeft > liftLeft) 0.62f else 0.44f
        liftRight += (targetRight - liftRight) * if (targetRight > liftRight) 0.62f else 0.44f
    }

    /** 某条道最近一次命中的脉冲强度 1 → 0；lane 传 BOTH 时只看双脚拍 */
    private fun hitPulse(t: Long, lane: Side): Float {
        var best = 0f
        for (c in cues) {
            if (c.side != lane && c.side != Side.BOTH) continue
            val d = t - c.raiseAt
            if (d in 0 until pulseMs) {
                val p = 1f - d.toFloat() / pulseMs
                if (p > best) best = p
            }
        }
        return best
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val panelH = min(h * 0.42f, 152f * density).coerceAtLeast(min(h * 0.5f, 64f * density))
        val t = clock() + visualLeadMs
        val leftHit = if (notesOn) hitPulse(t, Side.LEFT) else 0f
        val rightHit = if (notesOn) hitPulse(t, Side.RIGHT) else 0f
        val bothHit = if (notesOn) hitPulse(t, Side.BOTH) else 0f
        drawRhythmPanel(canvas, w, panelH, t, leftHit, rightHit, bothHit)

        val sceneH = h - panelH
        if (sceneH > 1f) {
            // 命中瞬间从落点往下落一道短光束，视线顺着亮条落到脚上
            drawDropBeam(canvas, w, panelH, h, leftHit, rightHit)
            canvas.save()
            canvas.clipRect(0f, panelH, w, h)
            canvas.translate(0f, panelH)
            CoachScene.draw(
                canvas = canvas,
                viewW = w,
                viewH = sceneH,
                kind = kind,
                liftLeft = liftLeft,
                liftRight = liftRight,
                activeLeft = activeLeft,
                activeRight = activeRight,
                accent = accent,
                flashLeft = leftHit,
                flashRight = rightHit,
                zoom = 1f
            )
            canvas.restore()
        }
    }

    // ---------- 双落道节奏打击面板 ----------
    private fun drawRhythmPanel(
        canvas: Canvas,
        w: Float,
        panelH: Float,
        t: Long,
        leftHit: Float,
        rightHit: Float,
        bothHit: Float
    ) {
        val leftCx = w * 0.30f
        val rightCx = w * 0.70f
        val laneW = w * 0.35f
        val laneLeft = leftCx - laneW / 2f
        val laneRight = rightCx - laneW / 2f
        val laneTop = panelH * 0.03f
        val noteH = (panelH * 0.15f).coerceIn(7f * density, 14f * density)
        val noteW = w * 0.24f
        val topY = panelH * 0.16f
        val hitY = panelH * 0.78f
        val laneBottom = min(hitY + noteH * 1.6f, panelH - 2f * density)

        // 双道槽（左青右橙）
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(Palette.INK, 140)
        rect.set(laneLeft, laneTop, laneLeft + laneW, laneBottom)
        canvas.drawRoundRect(rect, laneW * 0.30f, laneW * 0.30f, paint)
        rect.set(laneRight, laneTop, laneRight + laneW, laneBottom)
        canvas.drawRoundRect(rect, laneW * 0.30f, laneW * 0.30f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f * density
        paint.color = withAlpha(Palette.LEFT, (60 + 140 * leftHit).toInt())
        rect.set(laneLeft, laneTop, laneLeft + laneW, laneBottom)
        canvas.drawRoundRect(rect, laneW * 0.30f, laneW * 0.30f, paint)
        paint.color = withAlpha(Palette.RIGHT, (60 + 140 * rightHit).toInt())
        rect.set(laneRight, laneTop, laneRight + laneW, laneBottom)
        canvas.drawRoundRect(rect, laneW * 0.30f, laneW * 0.30f, paint)

        // 判定横线（命中时整条亮起）
        paint.strokeWidth = 2f * density
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(0xFFFFFFFF.toInt(), (40 + 70 * leftHit).toInt())
        canvas.drawLine(laneLeft - 4f * density, hitY, laneLeft + laneW + 4f * density, hitY, paint)
        paint.color = withAlpha(0xFFFFFFFF.toInt(), (40 + 70 * rightHit).toInt())
        canvas.drawLine(laneRight - 4f * density, hitY, laneRight + laneW + 4f * density, hitY, paint)

        // 道首 L / R 标记
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = boldFace
        paint.textSize = 10f * density
        paint.color = withAlpha(Palette.LEFT, 170)
        canvas.drawText("L", leftCx, laneTop + 13f * density, paint)
        paint.color = withAlpha(Palette.RIGHT, 170)
        canvas.drawText("R", rightCx, laneTop + 13f * density, paint)

        // 随节拍下落的亮棒音符（触线即消失，交给落点亮棒闪光）
        if (notesOn) {
            for (c in cues) {
                val born = c.raiseAt - travelMs
                if (t < born || t >= c.raiseAt) continue
                val p = (t - born).toFloat() / travelMs
                val y = topY + (hitY - topY) * p
                val color = when (c.side) {
                    Side.LEFT -> Palette.LEFT
                    Side.RIGHT -> Palette.RIGHT
                    Side.BOTH -> accent
                }
                when (c.side) {
                    Side.LEFT -> drawLaneNote(canvas, leftCx, y, topY, hitY, noteW, noteH, color, p)
                    Side.RIGHT -> drawLaneNote(canvas, rightCx, y, topY, hitY, noteW, noteH, color, p)
                    Side.BOTH -> {
                        drawLaneNote(canvas, leftCx, y, topY, hitY, noteW, noteH, color, p)
                        drawLaneNote(canvas, rightCx, y, topY, hitY, noteW, noteH, color, p)
                    }
                }
            }
        }

        // 常驻落点亮棒：空闲描边，命中瞬间实心闪光
        val bothLit = bothHit > 0f
        val leftColor = if (bothLit) accent else Palette.LEFT
        val rightColor = if (bothLit) accent else Palette.RIGHT
        drawHitPad(canvas, leftCx, hitY, noteW, noteH * 1.5f, leftColor, leftHit)
        drawHitPad(canvas, rightCx, hitY, noteW, noteH * 1.5f, rightColor, rightHit)

        // 命中扩散光环
        if (notesOn) {
            for (c in cues) {
                val d = t - c.raiseAt
                if (d < 0 || d >= pulseMs) continue
                val k = d.toFloat() / pulseMs
                val color = when (c.side) {
                    Side.LEFT -> Palette.LEFT
                    Side.RIGHT -> Palette.RIGHT
                    Side.BOTH -> accent
                }
                val ringR = noteH * (1.2f + 2.2f * k)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = (2.4f - 1.2f * k) * density
                paint.color = withAlpha(color, ((1f - k) * 235f).toInt().coerceIn(0, 255))
                if (c.side == Side.LEFT || c.side == Side.BOTH) canvas.drawCircle(leftCx, hitY, ringR, paint)
                if (c.side == Side.RIGHT || c.side == Side.BOTH) canvas.drawCircle(rightCx, hitY, ringR, paint)
            }
        }

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
    }

    /** 落点处亮棒与脚部之间的下落光束，命中时出现并向下淡出 */
    private fun drawDropBeam(
        canvas: Canvas,
        w: Float,
        panelH: Float,
        h: Float,
        leftHit: Float,
        rightHit: Float
    ) {
        if (leftHit <= 0.02f && rightHit <= 0.02f) return
        val beamW = w * 0.05f
        val startY = panelH * 0.86f
        val len = min(h * 0.24f, 42f * density)
        val segs = 6
        val segH = len / segs
        paint.style = Paint.Style.FILL
        for (i in 0 until segs) {
            val k = 1f - i.toFloat() / segs
            paint.color = withAlpha(Palette.LEFT, (60f * leftHit * k).toInt())
            rect.set(w * 0.30f - beamW / 2f, startY + i * segH, w * 0.30f + beamW / 2f, startY + (i + 1) * segH)
            canvas.drawRect(rect, paint)
            paint.color = withAlpha(Palette.RIGHT, (60f * rightHit * k).toInt())
            rect.set(w * 0.70f - beamW / 2f, startY + i * segH, w * 0.70f + beamW / 2f, startY + (i + 1) * segH)
            canvas.drawRect(rect, paint)
        }
    }

    /** 落点处的亮棒（判定垫）：pulse 0 时空闲描边，命中瞬间实心发光并随 pulse 衰减 */
    private fun drawHitPad(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        color: Int,
        pulse: Float
    ) {
        val halfW = w / 2f
        val halfH = h / 2f
        paint.style = Paint.Style.FILL
        if (pulse > 0f) {
            // 外发光
            paint.color = withAlpha(color, (80 * pulse).toInt().coerceAtLeast(24))
            rect.set(cx - halfW * 1.26f, cy - halfH * 1.75f, cx + halfW * 1.26f, cy + halfH * 1.75f)
            canvas.drawRoundRect(rect, halfH * 1.75f, halfH * 1.75f, paint)
            // 实心亮棒
            paint.color = withAlpha(color, 252)
            val grow = 1f + 0.08f * pulse
            rect.set(cx - halfW * grow, cy - halfH * grow, cx + halfW * grow, cy + halfH * grow)
            canvas.drawRoundRect(rect, halfH * grow, halfH * grow, paint)
            // 白色高光
            paint.color = withAlpha(0xFFFFFFFF.toInt(), (110 + 110 * pulse).toInt().coerceIn(0, 255))
            rect.set(cx - halfW * 0.66f, cy - halfH * 0.50f, cx + halfW * 0.66f, cy + halfH * 0.05f)
            canvas.drawRoundRect(rect, halfH * 0.5f, halfH * 0.5f, paint)
        } else {
            paint.color = withAlpha(color, 24)
            rect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
            canvas.drawRoundRect(rect, halfH, halfH, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.6f * density
            paint.color = withAlpha(color, 140)
            rect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
            canvas.drawRoundRect(rect, halfH, halfH, paint)
        }
        paint.style = Paint.Style.FILL
    }

    /** 下落中的亮棒音符：拖尾 + 胶囊本体 + 高光 */
    private fun drawLaneNote(
        canvas: Canvas,
        cx: Float,
        y: Float,
        topY: Float,
        hitY: Float,
        w: Float,
        h: Float,
        color: Int,
        p: Float
    ) {
        val halfW = w / 2f
        val halfH = h / 2f

        // 拖尾光带
        if (p < 1f) {
            val tailLen = (hitY - topY) * 0.18f
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = h * 1.1f
            paint.color = withAlpha(color, 30)
            canvas.drawLine(cx, y - tailLen, cx, y, paint)
        }

        // 接近判定线时的外发光
        if (p >= 0.78f) {
            val k = ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(color, (55 * k).toInt())
            rect.set(cx - halfW * 1.2f, y - halfH * 1.7f, cx + halfW * 1.2f, y + halfH * 1.7f)
            canvas.drawRoundRect(rect, halfH * 1.7f, halfH * 1.7f, paint)
        }

        // 亮棒本体
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(color, 248)
        rect.set(cx - halfW, y - halfH, cx + halfW, y + halfH)
        canvas.drawRoundRect(rect, halfH, halfH, paint)

        // 顶部高光条
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 120)
        rect.set(cx - halfW * 0.68f, y - halfH * 0.52f, cx + halfW * 0.68f, y + halfH * 0.02f)
        canvas.drawRoundRect(rect, halfH * 0.5f, halfH * 0.5f, paint)
    }
}
