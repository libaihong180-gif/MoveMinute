package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min

/**
 * 瘦肚子演示动画（与其它模块同一套扁平插画风格，360x300 设计稿自适应缩放）：
 * 不带脑袋，只留一个卷起 T 恤下摆的大肚腩 + 短裤，放松时像皮球一样鼓成圆滚滚的大白肚皮，
 * 吸肚子时迅速收窄变平；肚脐周围带几根小卷毛增加喜感，吸紧时出现向内箭头与收缩线。
 */
object BellyScene {

    data class Pose(
        /** 吸肚子程度 0 放松 .. 1 吸紧 */
        val suck: Float = 0f,
        /** 拍点脉冲 1 → 0 */
        val pulse: Float = 0f,
        val accent: Int = 0xFFFF5C8A.toInt()
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val bellyPath = Path()
    private val ghostPath = Path()
    private val shirtPath = Path()
    private val strokePath = Path()

    private const val BELLY = 0xFFFFEFE2.toInt()
    private const val BELLY_LIGHT = 0xFFFFFFFF.toInt()
    private const val BELLY_SHADE = 0xFFF3CFBC.toInt()
    private const val BELLY_DEEP = 0xFFD9A58D.toInt()
    private const val BELLY_DARK = 0xFFB57F68.toInt()
    private const val HAIR_BODY = 0xFF6B4A3A.toInt()
    private const val SHIRT = 0xFF243447.toInt()
    private const val SHIRT_HI = 0xFF33495F.toInt()
    private const val SHORTS = 0xFF1B2838.toInt()

    private const val CX = 180f
    private const val CY = 150f

    fun draw(canvas: Canvas, w: Float, h: Float, pose: Pose) {
        if (w <= 0f || h <= 0f) return
        val s = min(w / 360f, h / 300f)
        val ox = (w - 360f * s) / 2f
        val oy = (h - 300f * s) / 2f
        canvas.save()
        canvas.translate(ox + CX * s, oy + CY * s)
        val breathe = 1f + 0.022f * pose.pulse
        canvas.scale(s * breathe, s * breathe)
        canvas.translate(-CX, -CY)
        drawBody(canvas, pose)
        canvas.restore()
    }

    private fun drawGlow(canvas: Canvas, accent: Int, pulse: Float) {
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(accent, (12 + 20 * pulse).toInt())
        canvas.drawCircle(CX, CY, 134f, paint)
        if (pulse > 0.01f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = withAlpha(accent, (pulse * 110f).toInt())
            canvas.drawCircle(CX, CY, 116f + (1f - pulse) * 26f, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun buildBelly(path: Path, rx: Float, ry: Float, cy: Float) {
        val top = cy - ry
        val bottom = cy + ry
        path.reset()
        path.moveTo(CX, top)
        path.cubicTo(CX + rx * 0.62f, top, CX + rx, cy - ry * 0.46f, CX + rx, cy + ry * 0.12f)
        path.cubicTo(CX + rx, cy + ry * 0.66f, CX + rx * 0.60f, bottom, CX, bottom)
        path.cubicTo(CX - rx * 0.60f, bottom, CX - rx, cy + ry * 0.66f, CX - rx, cy + ry * 0.12f)
        path.cubicTo(CX - rx, cy - ry * 0.46f, CX - rx * 0.62f, top, CX, top)
        path.close()
    }

    private fun drawBody(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val suck = pose.suck.coerceIn(0f, 1f)
        val relax = 1f - suck

        drawGlow(canvas, accent, pulse)

        // 肚腩尺寸：放松 rx=120/ry=84（像皮球鼓起来）→ 吸紧 rx=72/ry=68（收平）
        val rx = 72f + 48f * relax
        val ry = 68f + 16f * relax
        val cy = 178f + 4f * relax
        val navelY = cy + ry * 0.24f

        // ---- 上身底（衬衫与肚腩之间的胸口皮肤）----
        paint.style = Paint.Style.FILL
        paint.color = BELLY
        rect.set(CX - 80f, 60f, CX + 80f, 252f)
        canvas.drawRoundRect(rect, 30f, 30f, paint)

        // ---- 短裤（吸肚子时腰头与抽绳会露出来）----
        paint.color = SHORTS
        rect.set(CX - 92f, 242f, CX + 92f, 314f)
        canvas.drawRoundRect(rect, 22f, 22f, paint)
        paint.color = SHIRT_HI
        rect.set(CX - 90f, 244f, CX + 90f, 270f)
        canvas.drawRoundRect(rect, 13f, 13f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 235)
        strokePath.reset()
        strokePath.moveTo(CX - 26f, 256f)
        strokePath.quadTo(CX - 33f, 266f, CX - 26f, 276f)
        strokePath.moveTo(CX + 26f, 256f)
        strokePath.quadTo(CX + 33f, 266f, CX + 26f, 276f)
        canvas.drawPath(strokePath, paint)
        paint.style = Paint.Style.FILL

        // ---- 吸肚子时露出放松状态的圆肚轮廓（accent 半透明）作对比 ----
        if (suck > 0.05f) {
            buildBelly(ghostPath, 120f, 84f, 182f)
            paint.color = withAlpha(accent, (42 * suck).toInt())
            canvas.drawPath(ghostPath, paint)
        }

        // ---- 大肚腩（大白肚皮）----
        buildBelly(bellyPath, rx, ry, cy)
        paint.color = BELLY
        canvas.drawPath(bellyPath, paint)

        // 肚皮内部：底部与两侧阴影 + 高光（放松时高光更大更亮，像气球鼓起来）
        canvas.save()
        canvas.clipPath(bellyPath)
        paint.color = withAlpha(BELLY_SHADE, 120 + (30 * relax).toInt())
        rect.set(CX - rx, cy + ry * 0.30f, CX + rx, cy + ry * 1.05f)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_SHADE, 90)
        rect.set(CX + rx * 0.52f, cy - ry * 0.7f, CX + rx * 1.1f, cy + ry * 0.9f)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_LIGHT, (70 + 90 * relax).toInt())
        rect.set(CX - rx * 0.62f, cy - ry * 0.72f, CX - rx * 0.08f, cy - ry * 0.16f)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_LIGHT, (40 + 50 * relax).toInt())
        canvas.drawCircle(CX - rx * 0.34f, cy - ry * 0.46f, 7f + 4f * relax, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = withAlpha(BELLY_DEEP, 120)
        canvas.drawPath(bellyPath, paint)
        paint.style = Paint.Style.FILL
        canvas.restore()

        // ---- 吸肚子时的收缩线 + 向内箭头 ----
        if (suck > 0.12f) {
            val a = (suck * 215f).toInt().coerceIn(0, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.8f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(BELLY_DARK, (150 * suck).toInt())
            for (dir in intArrayOf(-1, 1)) {
                val x = CX + dir * (34f - 8f * suck)
                strokePath.reset()
                strokePath.moveTo(x, cy - 14f)
                strokePath.quadTo(x + dir * (7f - 12f * suck), cy + 10f, x, cy + 34f)
                canvas.drawPath(strokePath, paint)
            }
            paint.strokeWidth = 3.4f
            paint.color = withAlpha(accent, a)
            for (dir in intArrayOf(-1, 1)) {
                for (yy in floatArrayOf(cy - 24f, cy + 2f, cy + 28f)) {
                    val tipX = CX + dir * (rx + 3f)
                    val tailX = tipX + dir * (18f - 6f * suck)
                    strokePath.reset()
                    strokePath.moveTo(tailX, yy)
                    strokePath.lineTo(tipX, yy)
                    strokePath.moveTo(tipX - dir * 7f, yy - 5.5f)
                    strokePath.lineTo(tipX, yy)
                    strokePath.lineTo(tipX - dir * 7f, yy + 5.5f)
                    canvas.drawPath(strokePath, paint)
                }
            }
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(accent, (24 * suck).toInt())
            rect.set(CX - rx + 6f, cy - 30f, CX + rx - 6f, cy + 42f)
            canvas.drawRoundRect(rect, 34f, 34f, paint)
        }

        // ---- 肚脐：放松时圆润，吸紧时内陷成竖线 ----
        val nW = 5.2f - 2.6f * suck
        val nH = 7.0f - 0.5f * suck
        paint.color = withAlpha(BELLY_DEEP, 210)
        rect.set(CX - nW, navelY - nH, CX + nW, navelY + nH)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_DARK, 230)
        rect.set(CX - nW * 0.42f, navelY - nH * 0.55f, CX + nW * 0.42f, navelY + nH * 0.55f)
        canvas.drawOval(rect, paint)
        if (suck > 0.05f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(BELLY_DARK, (200 * suck).toInt())
            strokePath.reset()
            strokePath.moveTo(CX, navelY - nH - 3f - 5f * suck)
            strokePath.lineTo(CX, navelY + nH + 3f + 5f * suck)
            canvas.drawPath(strokePath, paint)
            paint.style = Paint.Style.FILL
        }

        // ---- 肚毛：肚脐周围一圈小卷毛，吸紧时会往中间聚拢、略微竖起 ----
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(HAIR_BODY, 200)
        val hr = rx / 120f
        val hairs = arrayOf(
            floatArrayOf(-17f, -7f, -1f),
            floatArrayOf(16f, -6f, 1f),
            floatArrayOf(-24f, 7f, -1f),
            floatArrayOf(23f, 8f, 1f),
            floatArrayOf(-10f, 14f, -0.7f),
            floatArrayOf(11f, 15f, 0.7f),
            floatArrayOf(0f, 17f, 0f)
        )
        for (h in hairs) {
            val bx = CX + h[0] * hr
            val by = navelY + 6f + h[1] * hr
            val dx = h[2] * 5f
            val len = 7f - 1.5f * suck
            strokePath.reset()
            strokePath.moveTo(bx, by)
            strokePath.quadTo(bx + dx * 0.5f, by - len * 0.7f, bx + dx, by - len)
            strokePath.quadTo(bx + dx * 1.5f + 2f, by - len * 0.4f, bx + dx * 0.7f, by - len * 0.2f)
            canvas.drawPath(strokePath, paint)
        }
        paint.style = Paint.Style.FILL

        // ---- 卷起的 T 恤下摆（无头造型，只突出大肚腩）----
        shirtPath.reset()
        shirtPath.moveTo(CX - 106f, 14f)
        shirtPath.lineTo(CX + 106f, 14f)
        shirtPath.cubicTo(CX + 112f, 42f, CX + 108f, 68f, CX + 102f, 86f)
        shirtPath.quadTo(CX, 102f, CX - 102f, 86f)
        shirtPath.cubicTo(CX - 108f, 68f, CX - 112f, 42f, CX - 106f, 14f)
        shirtPath.close()
        paint.color = SHIRT
        canvas.drawPath(shirtPath, paint)
        // 胸口条纹
        paint.color = SHIRT_HI
        rect.set(CX - 88f, 26f, CX + 88f, 42f)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        // 下摆 accent 滚边
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 230)
        strokePath.reset()
        strokePath.moveTo(CX - 98f, 86f)
        strokePath.quadTo(CX, 101f, CX + 98f, 86f)
        canvas.drawPath(strokePath, paint)
        // 衣褶
        paint.strokeWidth = 2.6f
        paint.color = withAlpha(SHIRT_HI, 200)
        strokePath.reset()
        strokePath.moveTo(CX - 58f, 48f)
        strokePath.quadTo(CX - 52f, 68f, CX - 58f, 88f)
        strokePath.moveTo(CX + 58f, 48f)
        strokePath.quadTo(CX + 52f, 68f, CX + 58f, 88f)
        canvas.drawPath(strokePath, paint)
        paint.style = Paint.Style.FILL
    }
}
