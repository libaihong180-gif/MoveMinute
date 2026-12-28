package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min

/**
 * 瘦肚子演示动画（扁平插画风格，360x300 设计稿自适应缩放）：
 * 无头侧身造型——卷起 T 恤 + 侧面大肚腩 + 短裤 + 叉腰的手臂，一眼就能看出是肚子。
 * 放松时肚腩像皮球一样向前鼓起（大白肚皮 + 肚毛 + 肚脐 + 高光），
 * 吸肚子时迅速收平，露出放松轮廓对比、向内箭头与收缩线。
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
    private val torsoPath = Path()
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
    private const val SKIN_ARM = 0xFFF6D6C0.toInt()

    private const val CX = 180f
    private const val CY = 150f
    private const val SHORTS_FRONT = 214f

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

    /** 躯干（含向前鼓出的肚腩）侧面轮廓：bulge 越大肚腩越鼓，sag 让肚腩下沿垂到腰头外面 */
    private fun buildTorso(path: Path, bulge: Float, sag: Float) {
        val k = (bulge - 20f) / 76f
        val frontBot = 208f + 28f * k
        path.reset()
        path.moveTo(120f, 84f)
        path.cubicTo(114f, 124f, 104f, 164f, 106f, 200f)
        path.cubicTo(107f, 216f, 108f, 230f, 112f, 240f)
        path.quadTo(162f, 244f + sag, frontBot - 10f, 242f)
        path.cubicTo(frontBot + 2f, 240f, frontBot + 6f, 224f, 226f, 210f)
        path.cubicTo(232f + bulge, 186f, 232f + bulge, 140f, 232f, 108f)
        path.lineTo(232f, 84f)
        path.close()
    }

    private fun drawBody(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val suck = pose.suck.coerceIn(0f, 1f)
        val relax = 1f - suck

        drawGlow(canvas, accent, pulse)

        // 肚腩前凸量：放松 96（圆滚滚）→ 吸紧 20（收平）
        val bulge = 20f + 76f * relax
        val k = relax.coerceIn(0f, 1f)
        val sag = 10f * relax
        val frontBot = 208f + 28f * k
        // 肚腩前缘近似 x（y≈145..195 区域），用于定位高光与箭头
        val frontX = 230.5f + 0.68f * bulge

        // ---- 吸肚子时露出放松状态的大肚轮廓（accent 半透明）作对比 ----
        if (suck > 0.05f) {
            buildTorso(ghostPath, 96f, 10f)
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(accent, (44 * suck).toInt())
            canvas.drawPath(ghostPath, paint)
        }

        // ---- 短裤（腰头与抽绳在吸肚子时完全露出来）----
        paint.style = Paint.Style.FILL
        paint.color = SHORTS
        rect.set(96f, 236f, SHORTS_FRONT, 314f)
        canvas.drawRoundRect(rect, 22f, 22f, paint)
        paint.color = SHIRT_HI
        rect.set(98f, 238f, SHORTS_FRONT - 2f, 260f)
        canvas.drawRoundRect(rect, 11f, 11f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 235)
        strokePath.reset()
        strokePath.moveTo(SHORTS_FRONT - 22f, 250f)
        strokePath.quadTo(SHORTS_FRONT - 28f, 262f, SHORTS_FRONT - 22f, 272f)
        strokePath.moveTo(SHORTS_FRONT - 12f, 250f)
        strokePath.quadTo(SHORTS_FRONT - 6f, 262f, SHORTS_FRONT - 12f, 272f)
        canvas.drawPath(strokePath, paint)
        paint.style = Paint.Style.FILL

        // ---- 躯干 + 大白肚皮 ----
        buildTorso(torsoPath, bulge, sag)
        paint.color = BELLY
        canvas.drawPath(torsoPath, paint)

        // 肚皮内部细节全部裁剪在轮廓内
        canvas.save()
        canvas.clipPath(torsoPath)
        // 后背阴影
        paint.color = withAlpha(BELLY_SHADE, 135)
        rect.set(86f, 92f, 168f, 258f)
        canvas.drawOval(rect, paint)
        // 底部阴影
        paint.color = withAlpha(BELLY_SHADE, (105 + 25 * relax).toInt())
        rect.set(96f, 206f, frontBot + 18f, 276f)
        canvas.drawOval(rect, paint)
        // 前下方弧面阴影
        paint.color = withAlpha(BELLY_SHADE, 75)
        rect.set(frontX - 48f, 166f, frontX + 14f, 252f)
        canvas.drawOval(rect, paint)
        // 鼓鼓的高光（放松时更大更亮）
        val hx = 228f + bulge * 0.42f
        val hw = 12f + 7f * relax
        paint.color = withAlpha(BELLY_LIGHT, (70 + 90 * relax).toInt())
        rect.set(hx - hw, 112f, hx + hw, 160f)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_LIGHT, (45 + 50 * relax).toInt())
        canvas.drawCircle(hx - hw * 0.25f, 130f, 6f + 3f * relax, paint)

        // 放松时的肚腩下沿褶线
        if (relax > 0.05f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.6f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(BELLY_DEEP, (150 * relax).toInt())
            strokePath.reset()
            strokePath.moveTo(frontBot - 4f, 238f)
            strokePath.quadTo(frontBot - 20f, 220f, frontBot - 50f, 230f)
            canvas.drawPath(strokePath, paint)
            paint.style = Paint.Style.FILL
        }

        // 吸肚子时的收缩弧线
        if (suck > 0.15f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.8f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(BELLY_DARK, (150 * suck).toInt())
            for (i in 0..1) {
                val lx = frontX - 14f - i * 12f
                strokePath.reset()
                strokePath.moveTo(lx, 150f)
                strokePath.quadTo(lx + 5f - 10f * suck, 180f, lx, 210f)
                canvas.drawPath(strokePath, paint)
            }
            paint.style = Paint.Style.FILL
        }

        // ---- 肚脐与肚毛（侧面偏前位置，吸紧时聚拢变竖线）----
        val nx = 216f + bulge * 0.55f
        val ny = 190f
        val nW = 5.2f - 2.6f * suck
        val nH = 7.0f + 1.0f * relax - 1.0f * suck
        paint.color = withAlpha(BELLY_DEEP, 215)
        rect.set(nx - nW, ny - nH, nx + nW, ny + nH)
        canvas.drawOval(rect, paint)
        paint.color = withAlpha(BELLY_DARK, 235)
        rect.set(nx - nW * 0.42f, ny - nH * 0.55f, nx + nW * 0.42f, ny + nH * 0.55f)
        canvas.drawOval(rect, paint)
        if (suck > 0.05f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(BELLY_DARK, (200 * suck).toInt())
            strokePath.reset()
            strokePath.moveTo(nx, ny - nH - 3f - 5f * suck)
            strokePath.lineTo(nx, ny + nH + 3f + 5f * suck)
            canvas.drawPath(strokePath, paint)
            paint.style = Paint.Style.FILL
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(HAIR_BODY, 205)
        val hs = 0.6f + 0.4f * relax
        val hairs = arrayOf(
            floatArrayOf(-18f, -6f, -1f),
            floatArrayOf(-9f, 4f, -0.7f),
            floatArrayOf(6f, -8f, 0.7f),
            floatArrayOf(-25f, 2f, -1f),
            floatArrayOf(0f, 8f, 0.6f),
            floatArrayOf(-13f, 11f, -0.7f),
            floatArrayOf(-29f, -9f, -0.8f)
        )
        for (h in hairs) {
            val bx = nx + h[0] * hs
            val by = ny + 5f + h[1] * hs
            val dx = h[2] * 5f
            val len = 7f - 1.5f * suck
            strokePath.reset()
            strokePath.moveTo(bx, by)
            strokePath.quadTo(bx + dx * 0.5f, by - len * 0.7f, bx + dx, by - len)
            strokePath.quadTo(bx + dx * 1.5f + 2f, by - len * 0.4f, bx + dx * 0.7f, by - len * 0.2f)
            canvas.drawPath(strokePath, paint)
        }
        paint.style = Paint.Style.FILL
        canvas.restore()

        // 肚腩轮廓描边
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.4f
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = withAlpha(BELLY_DEEP, 120)
        canvas.drawPath(torsoPath, paint)
        paint.style = Paint.Style.FILL

        // ---- 吸肚子时向内箭头（指向肚腩前缘）----
        if (suck > 0.12f) {
            val a = (suck * 220f).toInt().coerceIn(0, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3.4f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(accent, a)
            val ys = floatArrayOf(142f, 170f, 198f)
            for (yy in ys) {
                val fx = if (yy > 190f) 228f + 0.62f * bulge else frontX
                val tipX = fx + 7f
                val tailX = tipX + 24f - 6f * suck
                strokePath.reset()
                strokePath.moveTo(tailX, yy)
                strokePath.lineTo(tipX, yy)
                strokePath.moveTo(tipX + 7f, yy - 5.5f)
                strokePath.lineTo(tipX, yy)
                strokePath.lineTo(tipX + 7f, yy + 5.5f)
                canvas.drawPath(strokePath, paint)
            }
            paint.style = Paint.Style.FILL
        }

        // ---- 卷起的 T 恤（无头侧身，只突出大肚腩）----
        shirtPath.reset()
        shirtPath.moveTo(122f, 16f)
        shirtPath.lineTo(222f, 16f)
        shirtPath.cubicTo(242f, 44f, 246f, 84f, 236f, 112f)
        shirtPath.quadTo(176f, 126f, 114f, 106f)
        shirtPath.cubicTo(102f, 78f, 104f, 42f, 122f, 16f)
        shirtPath.close()
        paint.color = SHIRT
        canvas.drawPath(shirtPath, paint)
        // 胸口高光条
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(SHIRT_HI, 220)
        strokePath.reset()
        strokePath.moveTo(210f, 40f)
        strokePath.quadTo(230f, 70f, 224f, 102f)
        canvas.drawPath(strokePath, paint)
        // 后背衣褶
        paint.strokeWidth = 2.6f
        paint.color = withAlpha(SHIRT_HI, 200)
        strokePath.reset()
        strokePath.moveTo(132f, 44f)
        strokePath.quadTo(124f, 70f, 130f, 96f)
        canvas.drawPath(strokePath, paint)
        // 卷起下摆的 accent 滚边
        paint.strokeWidth = 4.2f
        paint.color = withAlpha(accent, 230)
        strokePath.reset()
        strokePath.moveTo(234f, 111f)
        strokePath.quadTo(176f, 124f, 116f, 105f)
        canvas.drawPath(strokePath, paint)
        paint.style = Paint.Style.FILL

        // ---- 叉腰的手臂（袖口 + 手臂 + 手）----
        // 短袖
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 30f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = SHIRT
        strokePath.reset()
        strokePath.moveTo(158f, 66f)
        strokePath.lineTo(136f, 96f)
        canvas.drawPath(strokePath, paint)
        // 袖口线
        paint.strokeWidth = 3.2f
        paint.color = withAlpha(SHIRT_HI, 230)
        strokePath.reset()
        strokePath.moveTo(129f, 91f)
        strokePath.lineTo(143f, 101f)
        canvas.drawPath(strokePath, paint)
        // 手臂（先描边再填肤色）
        strokePath.reset()
        strokePath.moveTo(138f, 100f)
        strokePath.lineTo(118f, 140f)
        strokePath.lineTo(138f, 186f)
        paint.strokeWidth = 25f
        paint.color = withAlpha(BELLY_DEEP, 150)
        canvas.drawPath(strokePath, paint)
        paint.strokeWidth = 21f
        paint.color = SKIN_ARM
        canvas.drawPath(strokePath, paint)
        // 手
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(BELLY_DEEP, 150)
        canvas.drawCircle(139f, 191f, 12.5f, paint)
        paint.color = SKIN_ARM
        canvas.drawCircle(139f, 191f, 10.5f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(BELLY_DEEP, 160)
        strokePath.reset()
        strokePath.moveTo(134f, 189f)
        strokePath.lineTo(141f, 194f)
        strokePath.moveTo(132f, 193f)
        strokePath.lineTo(138f, 197f)
        canvas.drawPath(strokePath, paint)
        paint.style = Paint.Style.FILL
    }
}
