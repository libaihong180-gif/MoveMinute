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
 * 颈部运动演示动画（与转眼球/瘦脸同一套扁平插画人物，360x300 设计稿自适应缩放）：
 * - 乌龟伸脖：头向前探出（下移放大），脖子被拉长，再收回来
 * - 左右歪头：头绕脖子根部向左 / 向右倾斜，直接切换
 * - 绕颈画圆：头带着脖子沿圆周画圈，顺时针 10 圈后逆时针 10 圈
 */
object NeckScene {

    data class Pose(
        /** 0 乌龟伸脖 / 1 左右歪头 / 2 绕颈画圆 */
        val stage: Int = 0,
        /** 伸脖子程度 0 收回 .. 1 前伸 */
        val forward: Float = 0f,
        /** 歪头方向 -1 左 .. +1 右 */
        val side: Float = 0f,
        /** 绕颈角度（弧度） */
        val rollAngle: Float = PI.toFloat(),
        /** 绕颈强度 0..1 */
        val rollAmount: Float = 0f,
        /** 拍点脉冲 1 → 0 */
        val pulse: Float = 0f,
        val accent: Int = 0xFFFFC247.toInt()
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val facePath = Path()
    private val hairPath = Path()
    private val eyePath = Path()
    private val browPath = Path()
    private val mouthPath = Path()
    private val neckPath = Path()

    private const val SKIN = 0xFFFFD9BF.toInt()
    private const val SKIN_LIGHT = 0xFFFFE9DA.toInt()
    private const val SKIN_SHADE = 0xFFF3C2A8.toInt()
    private const val SKIN_DEEP = 0xFFDDA189.toInt()
    private const val BLUSH = 0xFFFFA0AC.toInt()
    private const val HAIR = 0xFF303B50.toInt()
    private const val HAIR_HI = 0xFF52658A.toInt()
    private const val BROW = 0xFF3B3F52.toInt()
    private const val LASH = 0xFF272D3B.toInt()
    private const val SCLERA = 0xFFFCFAF7.toInt()
    private const val IRIS = 0xFF6A4A3B.toInt()
    private const val IRIS_LIGHT = 0xFFB5815F.toInt()
    private const val PUPIL = 0xFF231A18.toInt()
    private const val LIP = 0xFFE27E8E.toInt()
    private const val LIP_DEEP = 0xFFB25C6C.toInt()
    private const val SHIRT = 0xFF243447.toInt()
    private const val SHIRT_HI = 0xFF33495F.toInt()

    private const val CX = 180f
    private const val CY = 150f
    private const val FACE_HW = 72f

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
        drawScene(canvas, pose)
        canvas.restore()
    }

    private fun drawScene(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val stage = pose.stage
        val fwd = pose.forward.coerceIn(0f, 1f)
        val side = pose.side.coerceIn(-1f, 1f)
        val ang = pose.rollAngle
        val amt = pose.rollAmount.coerceIn(0f, 1f)

        paint.style = Paint.Style.FILL

        // ---- 背景光晕与拍点光环 ----
        paint.color = withAlpha(accent, (12 + 20 * pulse).toInt())
        canvas.drawCircle(CX, CY, 134f, paint)
        if (pulse > 0.01f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = withAlpha(accent, (pulse * 110f).toInt())
            canvas.drawCircle(CX, CY, 116f + (1f - pulse) * 26f, paint)
            paint.style = Paint.Style.FILL
        }

        // ---- 肩膀 / 卫衣 ----
        paint.color = SHIRT
        rect.set(50f, 288f, 310f, 384f)
        canvas.drawRoundRect(rect, 48f, 48f, paint)
        paint.color = SHIRT_HI
        rect.set(76f, 298f, 284f, 362f)
        canvas.drawRoundRect(rect, 32f, 32f, paint)
        paint.color = SHIRT
        rect.set(102f, 316f, 258f, 384f)
        canvas.drawRoundRect(rect, 34f, 34f, paint)
        // 领口
        paint.color = SHIRT_HI
        rect.set(136f, 270f, 224f, 322f)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 170)
        rect.set(148f, 276f, 212f, 312f)
        canvas.drawArc(rect, 24f, 132f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 头部变换参数（伸脖 / 歪头 / 绕圈）----
        var dx = 0f
        var dy = 0f
        var theta = 0f
        var sc = 1f
        when (stage) {
            0 -> {
                // 乌龟伸脖：头向前探（下移 + 放大），收回来恢复
                dy = 14f * fwd
                sc = 1f + 0.065f * fwd
            }
            1 -> {
                // 左右歪头：绕脖子根部向一侧倾斜
                theta = 0.27f * side
            }
            else -> {
                // 绕颈画圆：头带着脖子绕圈
                dx = 9f * cos(ang) * amt
                dy = 4.5f * sin(ang) * amt
                theta = 0.13f * cos(ang) * amt
            }
        }

        // 脖子顶部连接点跟随头部变换
        val lp = transformPoint(160f, 246f, dx, dy, theta, sc)
        val rp = transformPoint(200f, 246f, dx, dy, theta, sc)

        // ---- 脖子（动态拉长 / 弯曲，连接领口与头部）----
        paint.color = SKIN_SHADE
        neckPath.reset()
        neckPath.moveTo(160f, 292f)
        neckPath.quadTo((160f + lp[0]) / 2f - 2f, (292f + lp[1]) / 2f, lp[0], lp[1])
        neckPath.lineTo(rp[0], rp[1])
        neckPath.quadTo((200f + rp[0]) / 2f + 2f, (292f + rp[1]) / 2f, 200f, 292f)
        neckPath.close()
        canvas.drawPath(neckPath, paint)
        // 脖子上的高光
        paint.color = withAlpha(SKIN_LIGHT, 120)
        neckPath.reset()
        neckPath.moveTo(172f, 282f)
        neckPath.quadTo((172f + lp[0] + 8f) / 2f, (282f + lp[1]) / 2f, lp[0] + 8f, lp[1] + 6f)
        neckPath.lineTo(lp[0] + 13f, lp[1] + 6f)
        neckPath.quadTo((185f + lp[0] + 12f) / 2f, (282f + lp[1]) / 2f, 185f, 282f)
        neckPath.close()
        canvas.drawPath(neckPath, paint)

        // 伸脖时的拉伸动感线
        if (stage == 0 && fwd > 0.12f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(accent, (170 * fwd).toInt().coerceIn(0, 255))
            for (i in 0..1) {
                val yy = 252f + i * 12f + 6f * fwd
                browPath.reset()
                browPath.moveTo(142f - i * 4f, yy)
                browPath.lineTo(150f - i * 4f, yy + 4f)
                canvas.drawPath(browPath, paint)
                browPath.reset()
                browPath.moveTo(218f + i * 4f, yy)
                browPath.lineTo(210f + i * 4f, yy + 4f)
                canvas.drawPath(browPath, paint)
            }
            paint.style = Paint.Style.FILL
        }

        // ---- 头部（含炸毛、脸、五官）----
        canvas.save()
        canvas.translate(dx, dy)
        canvas.rotate(theta * 180f / PI.toFloat(), 180f, 270f)
        canvas.scale(sc, sc, 180f, 150f)
        drawHead(canvas, accent)
        canvas.restore()
    }

    private fun transformPoint(x: Float, y: Float, dx: Float, dy: Float, theta: Float, sc: Float): FloatArray {
        val sx = 180f + (x - 180f) * sc
        val sy = 150f + (y - 150f) * sc
        val c = cos(theta)
        val s = sin(theta)
        val rx = 180f + (sx - 180f) * c - (sy - 270f) * s
        val ry = 270f + (sx - 180f) * s + (sy - 270f) * c
        return floatArrayOf(rx + dx, ry + dy)
    }

    private fun buildFace(halfW: Float): Path {
        facePath.reset()
        facePath.moveTo(CX, 64f)
        facePath.cubicTo(CX + halfW * 0.62f, 64f, CX + halfW, 96f, CX + halfW, 150f)
        facePath.cubicTo(CX + halfW, 188f, CX + halfW * 0.74f, 222f, CX + halfW * 0.32f, 240f)
        facePath.quadTo(CX, 248f, CX - halfW * 0.32f, 240f)
        facePath.cubicTo(CX - halfW * 0.74f, 222f, CX - halfW, 188f, CX - halfW, 150f)
        facePath.cubicTo(CX - halfW, 96f, CX - halfW * 0.62f, 64f, CX, 64f)
        facePath.close()
        return facePath
    }

    /** 绘制头部（与转眼球/瘦脸同一套人物：炸毛 + 尖刺刘海 + 挑染 + 闪电发饰） */
    private fun drawHead(canvas: Canvas, accent: Int) {
        paint.style = Paint.Style.FILL

        // 后层炸毛
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(CX, 34f)
        hairPath.cubicTo(234f, 30f, 270f, 70f, 268f, 128f)
        hairPath.cubicTo(267f, 164f, 260f, 194f, 250f, 212f)
        hairPath.cubicTo(218f, 226f, 142f, 226f, 110f, 212f)
        hairPath.cubicTo(100f, 194f, 93f, 164f, 92f, 128f)
        hairPath.cubicTo(90f, 70f, 126f, 36f, CX, 34f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        drawSpike(canvas, 102f, 132f, 58f, 96f, 106f, 84f, -6f)
        drawSpike(canvas, 104f, 82f, 84f, 18f, 148f, 44f, -6f)
        drawSpike(canvas, 138f, 46f, 132f, 4f, 176f, 34f, -2f)
        drawSpike(canvas, 170f, 34f, 198f, 2f, 210f, 36f, 3f)
        drawSpike(canvas, 204f, 38f, 250f, 8f, 236f, 56f, 6f)
        drawSpike(canvas, 232f, 56f, 294f, 34f, 256f, 94f, 8f)
        drawSpike(canvas, 254f, 96f, 306f, 104f, 258f, 140f, 6f)

        // 脸
        paint.color = SKIN
        canvas.drawPath(buildFace(FACE_HW), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.color = withAlpha(SKIN_DEEP, 70)
        rect.set(CX - FACE_HW + 10f, 106f, CX + FACE_HW - 10f, 242f)
        canvas.drawArc(rect, 28f, 124f, false, paint)
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(SKIN_LIGHT, 150)
        rect.set(CX - 34f, 96f, CX + 34f, 132f)
        canvas.drawOval(rect, paint)

        // 腮红
        paint.color = withAlpha(BLUSH, 58)
        rect.set(CX - 67f, 185f, CX - 37f, 203f)
        canvas.drawOval(rect, paint)
        rect.set(CX + 37f, 185f, CX + 67f, 203f)
        canvas.drawOval(rect, paint)

        // 眼睛
        drawEye(canvas, 150f, 160f, -1f)
        drawEye(canvas, 210f, 160f, 1f)
        // 眉毛
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = BROW
        browPath.reset()
        browPath.moveTo(133f, 141f)
        browPath.quadTo(148f, 132f, 166f, 138f)
        canvas.drawPath(browPath, paint)
        browPath.reset()
        browPath.moveTo(194f, 138f)
        browPath.quadTo(212f, 132f, 227f, 141f)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL

        // 鼻子
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.3f
        paint.color = withAlpha(SKIN_DEEP, 200)
        browPath.reset()
        browPath.moveTo(177f, 188f)
        browPath.quadTo(180f, 193f, 185f, 189f)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 90)
        canvas.drawCircle(182f, 183f, 2.2f, paint)

        // 嘴唇（柔和微笑）
        drawLips(canvas)

        // 尖刺刘海 + 长鬓角 + 挑染 + 闪电
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(98f, 146f)
        hairPath.cubicTo(88f, 78f, 126f, 28f, 180f, 28f)
        hairPath.cubicTo(234f, 28f, 272f, 78f, 262f, 146f)
        hairPath.cubicTo(256f, 118f, 246f, 100f, 232f, 88f)
        hairPath.lineTo(222f, 132f)
        hairPath.lineTo(208f, 86f)
        hairPath.lineTo(188f, 128f)
        hairPath.lineTo(180f, 80f)
        hairPath.lineTo(158f, 126f)
        hairPath.lineTo(148f, 86f)
        hairPath.lineTo(136f, 132f)
        hairPath.cubicTo(120f, 112f, 106f, 122f, 98f, 146f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        hairPath.reset()
        hairPath.moveTo(98f, 128f)
        hairPath.cubicTo(88f, 164f, 92f, 198f, 104f, 228f)
        hairPath.cubicTo(108f, 192f, 114f, 156f, 130f, 124f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        hairPath.reset()
        hairPath.moveTo(262f, 128f)
        hairPath.cubicTo(272f, 164f, 268f, 198f, 256f, 228f)
        hairPath.cubicTo(252f, 192f, 246f, 156f, 230f, 124f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 主题色挑染
        paint.color = withAlpha(accent, 230)
        hairPath.reset()
        hairPath.moveTo(150f, 60f)
        hairPath.quadTo(136f, 92f, 134f, 114f)
        hairPath.quadTo(148f, 94f, 162f, 68f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        hairPath.reset()
        hairPath.moveTo(212f, 58f)
        hairPath.quadTo(224f, 90f, 228f, 112f)
        hairPath.quadTo(212f, 92f, 200f, 66f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 闪电发饰
        hairPath.reset()
        hairPath.moveTo(242f, 24f)
        hairPath.lineTo(226f, 54f)
        hairPath.lineTo(237f, 54f)
        hairPath.lineTo(224f, 84f)
        hairPath.lineTo(252f, 48f)
        hairPath.lineTo(240f, 48f)
        hairPath.lineTo(252f, 24f)
        hairPath.close()
        paint.color = accent
        canvas.drawPath(hairPath, paint)
        // 发丝高光
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(HAIR_HI, 200)
        hairPath.reset()
        hairPath.moveTo(136f, 72f)
        hairPath.quadTo(180f, 44f, 224f, 70f)
        canvas.drawPath(hairPath, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawLips(canvas: Canvas) {
        val y = 211f
        paint.style = Paint.Style.FILL
        paint.color = LIP
        rect.set(168f, y - 2f, 192f, y + 11f)
        canvas.drawOval(rect, paint)
        mouthPath.reset()
        mouthPath.moveTo(163f, y)
        mouthPath.quadTo(172f, y - 6.5f, 180f, y - 4f)
        mouthPath.quadTo(188f, y - 6.5f, 197f, y)
        mouthPath.quadTo(188f, y + 3.5f, 180f, y + 2.5f)
        mouthPath.quadTo(172f, y + 3.5f, 163f, y)
        mouthPath.close()
        canvas.drawPath(mouthPath, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.8f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(LIP_DEEP, 220)
        mouthPath.reset()
        mouthPath.moveTo(169f, y + 0.5f)
        mouthPath.quadTo(180f, y + 3.2f, 191f, y + 0.5f)
        canvas.drawPath(mouthPath, paint)
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 80)
        rect.set(175f, y + 3f, 183f, y + 5.6f)
        canvas.drawOval(rect, paint)
    }

    private fun drawEye(canvas: Canvas, cx: Float, cy: Float, outerDir: Float) {
        val hw = 17f
        val hh = 11.5f
        eyePath.reset()
        eyePath.moveTo(cx - hw, cy + 0.5f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw, cy + 0.5f)
        eyePath.cubicTo(cx + hw * 0.5f, cy + hh * 1.08f, cx - hw * 0.5f, cy + hh * 1.08f, cx - hw, cy + 0.5f)
        eyePath.close()
        canvas.save()
        canvas.clipPath(eyePath)
        paint.style = Paint.Style.FILL
        paint.color = SCLERA
        canvas.drawRect(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy + hh * 1.4f, paint)
        paint.color = withAlpha(SKIN_SHADE, 85)
        rect.set(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy - hh * 0.5f)
        canvas.drawRect(rect, paint)
        val ix = cx
        val iy = cy - 0.5f
        paint.color = IRIS
        canvas.drawCircle(ix, iy, 10.4f, paint)
        paint.color = IRIS_LIGHT
        rect.set(ix - 9.2f, iy - 3.8f, ix + 9.2f, iy + 10f)
        canvas.drawOval(rect, paint)
        paint.color = IRIS
        canvas.drawCircle(ix, iy - 1.2f, 7.7f, paint)
        paint.color = PUPIL
        canvas.drawCircle(ix, iy - 0.2f, 4.7f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(ix - 3.9f, iy - 4.1f, 3.3f, paint)
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 190)
        canvas.drawCircle(ix + 3.6f, iy + 3.4f, 1.6f, paint)
        canvas.restore()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = LASH
        eyePath.reset()
        eyePath.moveTo(cx - hw - 0.5f, cy + 0.5f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw + 0.5f, cy + 0.5f)
        canvas.drawPath(eyePath, paint)
        paint.strokeWidth = 2.4f
        eyePath.reset()
        eyePath.moveTo(cx + outerDir * (hw + 0.5f), cy + 0.5f)
        eyePath.lineTo(cx + outerDir * (hw + 5.8f), cy - 2.4f)
        canvas.drawPath(eyePath, paint)
        paint.strokeWidth = 1.4f
        paint.color = withAlpha(LASH, 110)
        eyePath.reset()
        eyePath.moveTo(cx - hw * 0.72f, cy + hh * 0.72f)
        eyePath.quadTo(cx, cy + hh * 1.06f, cx + hw * 0.72f, cy + hh * 0.72f)
        canvas.drawPath(eyePath, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawSpike(
        canvas: Canvas,
        x1: Float, y1: Float,
        tx: Float, ty: Float,
        x2: Float, y2: Float,
        bend: Float
    ) {
        paint.style = Paint.Style.FILL
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(x1, y1)
        hairPath.quadTo((x1 + tx) / 2f + bend, (y1 + ty) / 2f, tx, ty)
        hairPath.quadTo((x2 + tx) / 2f + bend, (y2 + ty) / 2f, x2, y2)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
    }
}
