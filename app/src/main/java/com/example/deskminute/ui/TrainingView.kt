package com.example.deskminute.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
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
 * 上半为双落道节奏打击面板（亮棒随节拍下落、落点命中发光 + 扩散光环），
 * 下半为 CoachScene 坐姿教练脚部动画；两者与音效、震动共用同一拍点时钟。
 */
class TrainingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), Choreographer.FrameCallback {

    private var plan: List<TimedBeat> = emptyList()
    private var raiseBeats: List<TimedBeat> = emptyList()
    private var kind: ActionKind = ActionKind.DORSIFLEX
    private var accent: Int = Palette.LIME

    var clock: () -> Long = { 0L }

    private var liftLeft = 0f
    private var liftRight = 0f
    private var targetLeft = 0f
    private var targetRight = 0f
    private var activeLeft = false
    private var activeRight = false
    private var flashUntil = 0L
    private var flashT = 0f
    private var notesOn = false

    private val travelMs = 450L
    private val density = resources.displayMetrics.density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val boldFace: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

    private val choreo: Choreographer = Choreographer.getInstance()
    private var running = false

    override fun doFrame(frameTimeNanos: Long) {
        updatePhysics()
        val now = SystemClock.uptimeMillis()
        flashT = if (now < flashUntil) ((flashUntil - now).toFloat() / 220f).coerceIn(0f, 1f) else 0f
        invalidate()
        if (running) choreo.postFrameCallback(this)
    }

    fun bind(plan: List<TimedBeat>, kind: ActionKind, accent: Int) {
        this.plan = plan
        this.raiseBeats = plan.filter { it.phase == Phase.RAISE }
        this.kind = kind
        this.accent = accent
        liftLeft = 0f
        liftRight = 0f
        targetLeft = 0f
        targetRight = 0f
        activeLeft = false
        activeRight = false
        flashT = 0f
        flashUntil = 0L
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

    fun onBeat(beat: TimedBeat) {
        val target = if (beat.phase == Phase.RAISE) 1f else 0f
        when (beat.side) {
            Side.LEFT -> { targetLeft = target; activeLeft = true; activeRight = false }
            Side.RIGHT -> { targetRight = target; activeRight = true; activeLeft = false }
            Side.BOTH -> { targetLeft = target; targetRight = target; activeLeft = true; activeRight = true }
        }
        if (beat.phase == Phase.RAISE) flashUntil = SystemClock.uptimeMillis() + 220
        invalidate()
    }

    private fun updatePhysics() {
        liftLeft += (targetLeft - liftLeft) * 0.32f
        liftRight += (targetRight - liftRight) * 0.32f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // 上半：节奏打击面板；下半：坐姿教练场景
        val panelH = min(h * 0.42f, 152f * density).coerceAtLeast(min(h * 0.5f, 64f * density))
        drawRhythmPanel(canvas, w, panelH, clock())

        val sceneH = h - panelH
        if (sceneH > 1f) {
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
                flashT = flashT,
                zoom = 1f
            )
            canvas.restore()
        }
    }

    // ---------- 双落道节奏打击面板 ----------
    private fun drawRhythmPanel(canvas: Canvas, w: Float, panelH: Float, elapsed: Long) {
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
        paint.color = withAlpha(Palette.LEFT, if (activeLeft) 150 else 60)
        rect.set(laneLeft, laneTop, laneLeft + laneW, laneBottom)
        canvas.drawRoundRect(rect, laneW * 0.30f, laneW * 0.30f, paint)
        paint.color = withAlpha(Palette.RIGHT, if (activeRight) 150 else 60)
        rect.set(laneRight, laneTop, laneRight + laneW, laneBottom)
        canvas.drawRoundRect(rect, laneW * 0.30f, laneW * 0.30f, paint)

        // 判定横线（发光）
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * density
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 46)
        canvas.drawLine(laneLeft - 4f * density, hitY, laneLeft + laneW + 4f * density, hitY, paint)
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

        val bothLit = activeLeft && activeRight
        val leftColor = if (bothLit) accent else Palette.LEFT
        val rightColor = if (bothLit) accent else Palette.RIGHT

        // 常驻落点亮棒：空闲描边，命中实心发光
        drawHitPad(canvas, leftCx, hitY, noteW, noteH * 1.5f, leftColor, activeLeft)
        drawHitPad(canvas, rightCx, hitY, noteW, noteH * 1.5f, rightColor, activeRight)

        // 随节拍下落的亮棒音符
        if (notesOn) {
            for (beat in raiseBeats) {
                val born = beat.atMs - travelMs
                if (elapsed < born || elapsed > beat.atMs + 170) continue
                val p = ((elapsed - born).toFloat() / travelMs).coerceIn(0f, 1f)
                val y = topY + (hitY - topY) * p
                val color = when (beat.side) {
                    Side.LEFT -> Palette.LEFT
                    Side.RIGHT -> Palette.RIGHT
                    Side.BOTH -> accent
                }
                when (beat.side) {
                    Side.LEFT -> drawLaneNote(canvas, leftCx, y, topY, hitY, noteW, noteH, color, p)
                    Side.RIGHT -> drawLaneNote(canvas, rightCx, y, topY, hitY, noteW, noteH, color, p)
                    Side.BOTH -> {
                        drawLaneNote(canvas, leftCx, y, topY, hitY, noteW, noteH, color, p)
                        drawLaneNote(canvas, rightCx, y, topY, hitY, noteW, noteH, color, p)
                    }
                }
                if (p >= 1f && flashT > 0f) {
                    val ringR = noteH * (1.15f + 2.0f * (1f - flashT))
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2.2f * density
                    paint.color = withAlpha(color, (flashT * 220f).toInt())
                    canvas.drawCircle(leftCx, hitY, ringR, paint)
                    canvas.drawCircle(rightCx, hitY, ringR, paint)
                }
            }
        }

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
    }

    /** 落点处的亮棒（判定垫） */
    private fun drawHitPad(canvas: Canvas, cx: Float, cy: Float, w: Float, h: Float, color: Int, lit: Boolean) {
        val halfW = w / 2f
        val halfH = h / 2f
        paint.style = Paint.Style.FILL
        if (lit) {
            // 外发光
            paint.color = withAlpha(color, 60)
            rect.set(cx - halfW * 1.22f, cy - halfH * 1.65f, cx + halfW * 1.22f, cy + halfH * 1.65f)
            canvas.drawRoundRect(rect, halfH * 1.65f, halfH * 1.65f, paint)
            // 实心亮棒
            paint.color = withAlpha(color, 250)
            rect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
            canvas.drawRoundRect(rect, halfH, halfH, paint)
            // 白色高光
            paint.color = withAlpha(0xFFFFFFFF.toInt(), 110)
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
