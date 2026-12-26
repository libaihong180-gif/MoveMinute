package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 转眼球演示动画（正面眼部特写，360x300 设计稿自适应缩放）：
 * - 上下扫视：两只眼睛的瞳孔一起上看 / 下看
 * - 左右扫视：瞳孔左看 / 右看直接切换，不收回
 * - 环绕转眼：瞳孔沿眼眶最大幅度绕圈，带运动残影；顺时针 20 圈后逆时针 20 圈
 */
object EyeScene {

    data class Pose(
        /** 0 上下 / 1 左右 / 2 环绕 */
        val stage: Int = 0,
        /** 左右视线 -1 左 .. +1 右 */
        val lookX: Float = 0f,
        /** 上下视线 -1 上 .. +1 下 */
        val lookY: Float = 0f,
        /** 绕圈角度（弧度）：PI 左 → 3PI/2 上 → 2PI 右 → PI/2 下 */
        val rollAngle: Float = PI.toFloat(),
        /** 绕圈强度 0..1 */
        val rollAmount: Float = 0f,
        /** 拍点脉冲 1 → 0 */
        val pulse: Float = 0f,
        val accent: Int = 0xFF2EE6E6.toInt()
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val eyePath = Path()
    private val topLid = Path()
    private val browPath = Path()

    private const val SKIN = 0xFFF7CBA8.toInt()
    private const val SKIN_SHADE = 0xFFDDA480.toInt()
    private const val SKIN_DEEP = 0xFFC4896A.toInt()
    private const val HAIR = 0xFF27364A.toInt()
    private const val HAIR_HI = 0xFF3B5068.toInt()
    private const val SCLERA = 0xFFFCF8F2.toInt()
    private const val IRIS = 0xFF3E8FA8.toInt()
    private const val IRIS_LIGHT = 0xFF72C3D8.toInt()
    private const val PUPIL = 0xFF16202B.toInt()
    private const val LID = 0xFF24303F.toInt()
    private const val LIP = 0xFFD06A7E.toInt()
    private const val BLUSH = 0xFFFF8FA3.toInt()
    private const val SHIRT = 0xFF203244.toInt()
    private const val SHIRT_HI = 0xFF2C4359.toInt()

    private const val CX = 180f
    private const val CY = 150f

    private const val EYE_Y = 162f
    private const val EYE_L = 128f
    private const val EYE_R = 232f
    private const val EYE_HW = 44f
    private const val EYE_HH = 26f

    fun draw(canvas: Canvas, w: Float, h: Float, pose: Pose) {
        if (w <= 0f || h <= 0f) return
        val s = min(w / 360f, h / 300f)
        val ox = (w - 360f * s) / 2f
        val oy = (h - 300f * s) / 2f
        canvas.save()
        canvas.translate(ox + CX * s, oy + CY * s)
        // 拍点脉冲：整张脸轻微放大
        val breathe = 1f + 0.022f * pose.pulse
        canvas.scale(s * breathe, s * breathe)
        canvas.translate(-CX, -CY)
        drawScene(canvas, pose)
        canvas.restore()
    }

    private fun drawScene(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val stage = pose.stage
        val lx = pose.lookX.coerceIn(-1f, 1f)
        val ly = pose.lookY.coerceIn(-1f, 1f)
        val ang = pose.rollAngle
        val amt = pose.rollAmount.coerceIn(0f, 1f)

        // ---- 背景光晕与拍点光环 ----
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(accent, (12 + 20 * pulse).toInt())
        canvas.drawCircle(CX, CY, 134f, paint)
        if (pulse > 0.01f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = withAlpha(accent, (pulse * 110f).toInt())
            canvas.drawCircle(CX, CY, 116f + (1f - pulse) * 26f, paint)
        }

        // ---- 肩膀 / 衣服 ----
        paint.style = Paint.Style.FILL
        paint.color = SHIRT
        rect.set(56f, 262f, 304f, 366f)
        canvas.drawRoundRect(rect, 44f, 44f, paint)
        paint.color = SHIRT_HI
        rect.set(78f, 272f, 282f, 336f)
        canvas.drawRoundRect(rect, 30f, 30f, paint)
        paint.color = SHIRT
        rect.set(100f, 292f, 260f, 366f)
        canvas.drawRoundRect(rect, 34f, 34f, paint)

        // ---- 脖子 ----
        paint.color = SKIN_SHADE
        rect.set(156f, 232f, 204f, 300f)
        canvas.drawRoundRect(rect, 18f, 18f, paint)

        // ---- 后层头发 ----
        paint.color = HAIR
        rect.set(70f, 40f, 290f, 204f)
        canvas.drawRoundRect(rect, 104f, 104f, paint)

        // ---- 耳朵 ----
        paint.color = SKIN
        canvas.drawOval(oval(66f, 174f, 13f, 19f), paint)
        canvas.drawOval(oval(294f, 174f, 13f, 19f), paint)
        paint.color = SKIN_DEEP
        canvas.drawOval(oval(68f, 175f, 5.5f, 10f), paint)
        canvas.drawOval(oval(292f, 175f, 5.5f, 10f), paint)

        // ---- 脸 ----
        paint.color = SKIN
        canvas.drawOval(oval(180f, 170f, 108f, 104f), paint)
        // 下颌阴影
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        paint.color = withAlpha(SKIN_DEEP, 55)
        rect.set(100f, 150f, 260f, 264f)
        canvas.drawArc(rect, 28f, 124f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 额头刘海 ----
        paint.color = HAIR
        canvas.drawOval(oval(180f, 78f, 98f, 42f), paint)
        rect.set(66f, 88f, 104f, 196f)
        canvas.drawRoundRect(rect, 18f, 18f, paint)
        rect.set(256f, 88f, 294f, 196f)
        canvas.drawRoundRect(rect, 18f, 18f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = HAIR_HI
        rect.set(108f, 48f, 216f, 104f)
        canvas.drawArc(rect, 195f, 110f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 腮红 ----
        paint.color = withAlpha(BLUSH, 70)
        canvas.drawOval(oval(102f, 212f, 16f, 8.5f), paint)
        canvas.drawOval(oval(258f, 212f, 16f, 8.5f), paint)

        // ---- 鼻子 ----
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.8f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(SKIN_DEEP, 170)
        topLid.reset()
        topLid.moveTo(174f, 198f)
        topLid.quadTo(180f, 205f, 187f, 199f)
        canvas.drawPath(topLid, paint)
        // ---- 嘴 ----
        paint.strokeWidth = 3.2f
        paint.color = LIP
        rect.set(164f, 214f, 196f, 232f)
        canvas.drawArc(rect, 25f, 130f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 眼球偏移量 ----
        val day = 1f
        var ox = lx * 16f * day
        var oy = ly * 11f * day
        if (stage == 2 && amt > 0.02f) {
            ox = 15f * cos(ang) * amt
            oy = 10.5f * sin(ang) * amt
        }

        // ---- 眉毛（视线向上抬眉，向下压眉） ----
        val browDy = -5f * ly
        drawBrow(canvas, EYE_L, EYE_Y - EYE_HH - 15f + browDy)
        drawBrow(canvas, EYE_R, EYE_Y - EYE_HH - 15f + browDy)

        // ---- 两只眼睛 ----
        val blink = if (stage == 0) 1f - 0.06f * ly.coerceAtLeast(0f) else 1f
        drawEye(canvas, EYE_L, EYE_Y, EYE_HW, EYE_HH * blink, ox, oy, stage, ang, amt, accent)
        drawEye(canvas, EYE_R, EYE_Y, EYE_HW, EYE_HH * blink, ox, oy, stage, ang, amt, accent)
    }

    private fun drawBrow(canvas: Canvas, cx: Float, y: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = HAIR
        browPath.reset()
        browPath.moveTo(cx - 36f, y + 5f)
        browPath.quadTo(cx, y - 8f, cx + 36f, y + 5f)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        hw: Float,
        hh: Float,
        ox: Float,
        oy: Float,
        stage: Int,
        ang: Float,
        amt: Float,
        accent: Int
    ) {
        // 眼眶杏仁形
        eyePath.reset()
        eyePath.moveTo(cx - hw, cy)
        eyePath.quadTo(cx, cy - hh * 1.9f, cx + hw, cy)
        eyePath.quadTo(cx, cy + hh * 1.32f, cx - hw, cy)
        eyePath.close()

        canvas.save()
        canvas.clipPath(eyePath)
        // 眼白
        paint.style = Paint.Style.FILL
        paint.color = SCLERA
        canvas.drawRect(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy + hh * 1.4f, paint)
        // 上眼睑投影
        paint.color = withAlpha(SKIN_SHADE, 70)
        rect.set(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy - hh * 0.45f)
        canvas.drawRect(rect, paint)

        // 环绕转眼：虹膜运动残影
        if (stage == 2 && amt > 0.02f) {
            for (j in 6 downTo 1) {
                val a = ang - j * 0.19f
                val gx = cx + 15f * cos(a) * amt
                val gy = cy + 10.5f * sin(a) * amt
                paint.color = withAlpha(accent, ((64 - j * 8) * amt).toInt().coerceIn(0, 255))
                canvas.drawCircle(gx, gy, 18.5f - j * 0.8f, paint)
            }
        }

        // 虹膜
        val ix = cx + ox
        val iy = cy + oy
        paint.color = mixColors(IRIS, accent, 0.28f)
        canvas.drawCircle(ix, iy, 18.5f, paint)
        paint.color = withAlpha(IRIS_LIGHT, 170)
        canvas.drawCircle(ix, iy, 14.5f, paint)
        paint.color = mixColors(IRIS, accent, 0.28f)
        canvas.drawCircle(ix, iy, 12.2f, paint)
        // 瞳孔
        paint.color = PUPIL
        canvas.drawCircle(ix, iy, 8.8f, paint)
        // 高光
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(ix - 6f, iy - 6f, 4.8f, paint)
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 180)
        canvas.drawCircle(ix + 5.5f, iy + 5f, 2.3f, paint)
        canvas.restore()

        // 上下眼线
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = LID
        topLid.reset()
        topLid.moveTo(cx - hw - 1f, cy + 1f)
        topLid.quadTo(cx, cy - hh * 1.9f, cx + hw + 1f, cy + 1f)
        canvas.drawPath(topLid, paint)
        paint.strokeWidth = 2.2f
        paint.color = withAlpha(LID, 150)
        topLid.reset()
        topLid.moveTo(cx - hw + 2f, cy + 1.5f)
        topLid.quadTo(cx, cy + hh * 1.32f, cx + hw - 2f, cy + 1.5f)
        canvas.drawPath(topLid, paint)
        paint.style = Paint.Style.FILL
    }

    private fun oval(cx: Float, cy: Float, rx: Float, ry: Float): RectF {
        rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        return rect
    }
}
