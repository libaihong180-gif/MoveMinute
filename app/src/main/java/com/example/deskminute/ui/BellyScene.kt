package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 瘦肚子演示动画（扁平插画风格，360x300 设计稿自适应缩放）：
 * 正面无头大肚皮（卷起 T 恤 + 大白肚腩 + 短裤，无胳膊）：
 * 放松时肚腩像皮球一样圆滚滚鼓满，肚脐明显、下方一小丛短肚毛；
 * 吸肚子时肚皮大幅收窄，用中心向内塌陷的暗色凹陷 + 收缩弧线 + 两侧向内箭头抽象表现吸瘪，
 * 同时露出原来的放松轮廓作对比。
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
    private const val BELLY_HOLE = 0xFF7A5240.toInt()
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
        canvas.drawCircle(CX, CY, 136f, paint)
        if (pulse > 0.01f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = withAlpha(accent, (pulse * 110f).toInt())
            canvas.drawCircle(CX, CY, 118f + (1f - pulse) * 26f, paint)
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

        // 肚腩尺寸：放松 rx=122/ry=88（皮球一样鼓满）→ 吸紧 rx=60/ry=72（大幅收窄）
        val rx = 60f + 62f * relax
        val ry = 72f + 16f * relax
        val cy = 182f - 2f * relax
        val navelY = cy + ry * 0.16f

        // ---- 上身底（衬衫与肚腩之间的胸口皮肤）----
        paint.style = Paint.Style.FILL
        paint.color = BELLY
        rect.set(CX - 74f, 56f, CX + 74f, 252f)
        canvas.drawRoundRect(rect, 28f, 28f, paint)

        // ---- 短裤（固定不动，吸肚子时腰头与抽绳露出来）----
        paint.color = SHORTS
        rect.set(CX - 94f, 242f, CX + 94f, 316f)
        canvas.drawRoundRect(rect, 22f, 22f, paint)
        paint.color = SHIRT_HI
        rect.set(CX - 92f, 244f, CX + 92f, 270f)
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
            buildBelly(ghostPath, 122f, 88f, 180f)
            paint.color = withAlpha(accent, (46 * suck).toInt())
            canvas.drawPath(ghostPath, paint)
        }

        // ---- 大肚腩（大白肚皮）----
        buildBelly(bellyPath, rx, ry, cy)
        paint.color = BELLY
        canvas.drawPath(bellyPath, paint)

        // 肚皮内部细节全部裁剪在轮廓内
        canvas.save()
        canvas.clipPath(bellyPath)
        // 底部与右侧阴影
        paint.color = withAlpha(BELLY_SHADE, 120 + (30 * relax).toInt())
        rect.set(CX - rx, cy + ry * 0.30f, CX + rx, cy + ry * 1.05f)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_SHADE, 90)
        rect.set(CX + rx * 0.52f, cy - ry * 0.7f, CX + rx * 1.1f, cy + ry * 0.9f)
        canvas.drawOval(rect, paint)
        // 左上高光（放松时更大更亮）
        paint.color = withAlpha(BELLY_LIGHT, (70 + 90 * relax).toInt())
        rect.set(CX - rx * 0.62f, cy - ry * 0.72f, CX - rx * 0.08f, cy - ry * 0.16f)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_LIGHT, (40 + 50 * relax).toInt())
        canvas.drawCircle(CX - rx * 0.34f, cy - ry * 0.46f, 7f + 4f * relax, paint)

        // ---- 吸肚子：中心向内塌陷的抽象凹陷（由浅到深的同心暗区 + 两侧收缩弧线）----
        if (suck > 0.08f) {
            paint.color = withAlpha(BELLY_SHADE, (175 * suck).toInt())
            rect.set(CX - rx * 0.66f, cy - ry * 0.62f + 4f, CX + rx * 0.66f, cy + ry * 0.70f + 4f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(BELLY_DEEP, (105 * suck).toInt())
            rect.set(CX - rx * 0.42f, cy - ry * 0.42f + 4f, CX + rx * 0.42f, cy + ry * 0.48f + 4f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(BELLY_DARK, (60 * suck).toInt())
            rect.set(CX - rx * 0.22f, cy - ry * 0.24f + 4f, CX + rx * 0.22f, cy + ry * 0.28f + 4f)
            canvas.drawOval(rect, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(BELLY_DARK, (165 * suck).toInt())
            for (dir in intArrayOf(-1, 1)) {
                val lx = CX + dir * (rx * 0.72f - 5f * suck)
                strokePath.reset()
                strokePath.moveTo(lx, cy - ry * 0.30f)
                strokePath.quadTo(lx - dir * 10f * suck, cy + 4f, lx, cy + ry * 0.34f)
                canvas.drawPath(strokePath, paint)
            }
            paint.style = Paint.Style.FILL
        }

        // 肚腩轮廓描边
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = withAlpha(BELLY_DEEP, 120)
        canvas.drawPath(bellyPath, paint)
        paint.style = Paint.Style.FILL
        canvas.restore()

        // ---- 吸肚子时两侧向内箭头 ----
        if (suck > 0.12f) {
            val a = (suck * 220f).toInt().coerceIn(0, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3.6f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(accent, a)
            for (dir in intArrayOf(-1, 1)) {
                for (yy in floatArrayOf(cy - 24f, cy + 2f, cy + 28f)) {
                    val tipX = CX + dir * (rx + 4f)
                    val tailX = tipX + dir * (22f - 6f * suck)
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
        }

        // ---- 肚脐：明显的大肚脐（外圈 + 深色内孔 + 核心深缝），吸紧时拉长成竖缝 ----
        val nW = 8.2f - 1.4f * suck
        val nH = 10.8f + 2.2f * suck
        // 周围柔和阴影让肚脐更立体
        paint.color = withAlpha(BELLY_SHADE, 210)
        rect.set(CX - nW - 3.6f, navelY - nH - 3.6f, CX + nW + 3.6f, navelY + nH + 3.6f)
        canvas.drawOval(rect, paint)
        // 外圈
        paint.color = withAlpha(BELLY_DEEP, 245)
        rect.set(CX - nW, navelY - nH, CX + nW, navelY + nH)
        canvas.drawOval(rect, paint)
        // 内孔
        paint.color = BELLY_DARK
        rect.set(CX - nW * 0.58f, navelY - nH * 0.64f, CX + nW * 0.58f, navelY + nH * 0.64f)
        canvas.drawOval(rect, paint)
        // 核心深缝
        paint.color = BELLY_HOLE
        rect.set(CX - nW * 0.26f, navelY - nH * 0.32f, CX + nW * 0.26f, navelY + nH * 0.32f)
        canvas.drawOval(rect, paint)
        // 吸紧时肚脐上下的竖向内陷线
        if (suck > 0.05f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.8f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(BELLY_DARK, (210 * suck).toInt())
            strokePath.reset()
            strokePath.moveTo(CX, navelY - nH - 3f)
            strokePath.lineTo(CX, navelY - nH - 4f - 11f * suck)
            strokePath.moveTo(CX, navelY + nH + 3f)
            strokePath.lineTo(CX, navelY + nH + 4f + 11f * suck)
            strokePath.moveTo(CX - 9f, navelY - nH - 2f)
            strokePath.lineTo(CX - 12f, navelY - nH - 4f - 6f * suck)
            strokePath.moveTo(CX + 9f, navelY - nH - 2f)
            strokePath.lineTo(CX + 12f, navelY - nH - 4f - 6f * suck)
            canvas.drawPath(strokePath, paint)
            paint.style = Paint.Style.FILL
        }

        // ---- 肚毛：肚脐下方一小丛短直毛（不卷），吸紧时随肚皮一起向中间聚拢 ----
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(HAIR_BODY, 215)
        val hr = rx / 122f
        // (dx, dy, 倾斜方向, 长度)
        val hairs = arrayOf(
            floatArrayOf(-11f, 12f, -0.55f, 6f),
            floatArrayOf(-5f, 14f, -0.28f, 7f),
            floatArrayOf(2f, 14f, 0.22f, 7f),
            floatArrayOf(9f, 12f, 0.50f, 6f),
            floatArrayOf(-7f, 21f, -0.38f, 6f),
            floatArrayOf(0f, 22f, 0.0f, 7f),
            floatArrayOf(7f, 21f, 0.36f, 6f),
            floatArrayOf(-3f, 28f, -0.18f, 5f),
            floatArrayOf(4f, 28f, 0.18f, 5f)
        )
        for (h in hairs) {
            val bx = CX + h[0] * hr
            val by = navelY + h[1] * hr
            val ang = h[2]
            val len = h[3] * (0.75f + 0.25f * hr) * (1f - 0.15f * suck)
            strokePath.reset()
            strokePath.moveTo(bx, by)
            strokePath.lineTo(bx + sin(ang) * len, by + cos(ang) * len)
            canvas.drawPath(strokePath, paint)
        }
        paint.style = Paint.Style.FILL

        // ---- 卷起的 T 恤下摆（无头造型，只突出大肚腩）----
        shirtPath.reset()
        shirtPath.moveTo(CX - 106f, 12f)
        shirtPath.lineTo(CX + 106f, 12f)
        shirtPath.cubicTo(CX + 112f, 40f, CX + 108f, 68f, CX + 102f, 84f)
        shirtPath.quadTo(CX, 100f, CX - 102f, 84f)
        shirtPath.cubicTo(CX - 108f, 68f, CX - 112f, 40f, CX - 106f, 12f)
        shirtPath.close()
        paint.color = SHIRT
        canvas.drawPath(shirtPath, paint)
        // 胸口条纹
        paint.color = SHIRT_HI
        rect.set(CX - 88f, 24f, CX + 88f, 40f)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        // 下摆 accent 滚边
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 230)
        strokePath.reset()
        strokePath.moveTo(CX - 98f, 84f)
        strokePath.quadTo(CX, 99f, CX + 98f, 84f)
        canvas.drawPath(strokePath, paint)
        // 衣褶
        paint.strokeWidth = 2.6f
        paint.color = withAlpha(SHIRT_HI, 200)
        strokePath.reset()
        strokePath.moveTo(CX - 58f, 48f)
        strokePath.quadTo(CX - 52f, 66f, CX - 58f, 84f)
        strokePath.moveTo(CX + 58f, 48f)
        strokePath.quadTo(CX + 52f, 66f, CX + 58f, 84f)
        canvas.drawPath(strokePath, paint)
        paint.style = Paint.Style.FILL
    }
}
