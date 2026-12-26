package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.min

/**
 * 颈部运动演示动画（与转眼球/瘦脸同一套扁平插画人物，360x300 设计稿自适应缩放）：
 * - 乌龟伸脖：45° 半侧身体位展示，头颈向前探出、脖子明显拉长，再收回来
 * - 新疆横脖子舞：正面，肩膀不动，头水平左右平移
 * - 米字拉伸：正面，头依次向八个方向轻拉，旁边有米字方向点提示
 */
object NeckScene {

    data class Pose(
        /** 0 乌龟伸脖 / 1 横脖子舞 / 2 米字拉伸 */
        val stage: Int = 0,
        /** 伸脖子程度 0 收回 .. 1 前伸 */
        val forward: Float = 0f,
        /** 横脖子方向 -1 左 .. +1 右 */
        val side: Float = 0f,
        /** 米字方向 X -1..1 */
        val dirX: Float = 0f,
        /** 米字方向 Y -1..1（-1 上 .. +1 下） */
        val dirY: Float = 0f,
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
        if (pose.stage == 0) {
            drawSideScene(canvas, pose)
        } else {
            drawFrontScene(canvas, pose)
        }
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

    // ================= 第1步：45° 半侧身乌龟伸脖 =================
    private fun drawSideScene(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val fwd = pose.forward.coerceIn(0f, 1f)
        drawGlow(canvas, accent, pulse)

        // ---- 半侧身肩膀 / 卫衣（朝右）----
        paint.style = Paint.Style.FILL
        paint.color = SHIRT
        rect.set(86f, 252f, 248f, 384f)
        canvas.drawRoundRect(rect, 46f, 46f, paint)
        // 背后帽兜隆起
        paint.color = SHIRT_HI
        rect.set(96f, 240f, 168f, 292f)
        canvas.drawRoundRect(rect, 24f, 24f, paint)
        // 胸前亮面
        paint.color = SHIRT_HI
        rect.set(158f, 266f, 242f, 348f)
        canvas.drawRoundRect(rect, 32f, 32f, paint)
        paint.color = SHIRT
        rect.set(170f, 292f, 244f, 384f)
        canvas.drawRoundRect(rect, 30f, 30f, paint)
        // 领口
        paint.color = SHIRT_HI
        rect.set(122f, 248f, 190f, 288f)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 170)
        rect.set(128f, 252f, 186f, 290f)
        canvas.drawArc(rect, 200f, 140f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 头部位置（向前探出 = 向右平移，脖子明显拉长）----
        val ox = 160f + 46f * fwd
        val oy = 148f
        // 脖子顶部连接点（位于头部下方后侧）
        val lx = ox - 6f
        val ly = oy + 40f
        val rx = ox + 24f
        val ry = oy + 38f
        // 脖子根部（肩膀领口）
        val slx = 132f
        val sly = 264f
        val srx = 176f
        val sry = 266f

        // ---- 脖子：连接肩膀与头部，跟随前伸拉长 ----
        paint.color = SKIN_SHADE
        neckPath.reset()
        neckPath.moveTo(slx, sly)
        neckPath.quadTo((slx + lx) / 2f - 5f, (sly + ly) / 2f + 2f, lx, ly)
        neckPath.lineTo(rx, ry)
        neckPath.quadTo((srx + rx) / 2f + 4f, (sry + ry) / 2f, srx, sry)
        neckPath.close()
        canvas.drawPath(neckPath, paint)
        // 喉部高光
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 8f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(SKIN_LIGHT, 90)
        neckPath.reset()
        neckPath.moveTo(164f, 262f)
        neckPath.quadTo((164f + rx - 6f) / 2f + 2f, (262f + ry + 10f) / 2f, rx - 8f, ry + 10f)
        canvas.drawPath(neckPath, paint)
        // 收回来时的颈部褶皱（压缩感）
        if (fwd < 0.45f) {
            val k = (1f - fwd / 0.45f).coerceIn(0f, 1f)
            paint.strokeWidth = 2.4f
            paint.color = withAlpha(SKIN_DEEP, (160 * k).toInt())
            for (i in 0..1) {
                rect.set(140f + i * 3f, 220f + i * 14f, 190f + i * 3f, 244f + i * 14f)
                canvas.drawArc(rect, 205f, 120f, false, paint)
            }
        }
        // 伸出去时的拉伸感：脖子上的弧形拉线 + 前方动感箭头
        if (fwd > 0.18f) {
            val a = (fwd * 190f).toInt().coerceIn(0, 255)
            paint.strokeWidth = 2.8f
            paint.color = withAlpha(accent, a)
            val mx0 = (slx + lx) / 2f + 16f
            val my0 = (sly + ly) / 2f - 6f
            for (i in 0..2) {
                val t = 0.28f + i * 0.2f
                val px = slx + (rx - slx) * t + 6f
                val py = sly + (ry - sly) * t - 8f * (1f - t)
                neckPath.reset()
                neckPath.moveTo(px - 7f, py - 9f)
                neckPath.quadTo(px + 3f, py, px - 7f, py + 9f)
                canvas.drawPath(neckPath, paint)
            }
            // 头前方的前伸箭头
            for (i in 0..1) {
                val ax = rx + 30f + i * 12f
                val ay = oy - 4f + i * 0f
                neckPath.reset()
                neckPath.moveTo(ax, ay - 8f)
                neckPath.lineTo(ax + 8f, ay)
                neckPath.lineTo(ax, ay + 8f)
                canvas.drawPath(neckPath, paint)
            }
            paint.color = withAlpha(SKIN_LIGHT, 0)
            paint.color = withAlpha(accent, (a * 0.6f).toInt())
            canvas.drawLine(mx0, my0, mx0 + 4f, my0 + 2f, paint)
        }
        paint.style = Paint.Style.FILL

        // ---- 头部（45° 侧脸，朝右）----
        canvas.save()
        canvas.translate(ox - 160f, oy - 148f)
        drawProfileHead(canvas, 160f, 148f, accent)
        canvas.restore()
    }

    /** 侧脸头部：O 为头部基准点（约相当于脸中心偏后） */
    private fun drawProfileHead(canvas: Canvas, ox: Float, oy: Float, accent: Int) {
        paint.style = Paint.Style.FILL

        // 后脑炸毛
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(ox + 26f, oy - 54f)
        hairPath.cubicTo(ox + 12f, oy - 76f, ox - 22f, oy - 76f, ox - 38f, oy - 48f)
        hairPath.cubicTo(ox - 46f, oy - 28f, ox - 44f, oy - 6f, ox - 34f, oy + 14f)
        hairPath.lineTo(ox - 10f, oy + 6f)
        hairPath.cubicTo(ox - 18f, oy - 14f, ox - 14f, oy - 38f, ox + 2f, oy - 46f)
        hairPath.cubicTo(ox + 10f, oy - 50f, ox + 18f, oy - 52f, ox + 26f, oy - 54f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        drawSpike(canvas, ox - 34f, oy - 36f, ox - 74f, oy - 52f, ox - 38f, oy - 14f, -4f)
        drawSpike(canvas, ox - 26f, oy - 58f, ox - 58f, oy - 80f, ox - 6f, oy - 74f, -4f)
        drawSpike(canvas, ox - 6f, oy - 72f, ox - 18f, oy - 98f, ox + 16f, oy - 68f, -2f)
        drawSpike(canvas, ox + 16f, oy - 66f, ox + 34f, oy - 90f, ox + 30f, oy - 56f, 3f)
        drawSpike(canvas, ox - 40f, oy - 8f, ox - 72f, oy + 6f, ox - 38f, oy + 20f, -3f)

        // 侧脸轮廓（朝右）
        paint.color = SKIN
        facePath.reset()
        facePath.moveTo(ox + 22f, oy - 54f)
        facePath.cubicTo(ox + 32f, oy - 48f, ox + 37f, oy - 38f, ox + 34f, oy - 26f)
        facePath.cubicTo(ox + 33f, oy - 22f, ox + 31f, oy - 18f, ox + 33f, oy - 12f)
        facePath.cubicTo(ox + 37f, oy - 10f, ox + 44f, oy - 6f, ox + 46f, oy - 1f)
        facePath.cubicTo(ox + 46f, oy + 2f, ox + 40f, oy + 3f, ox + 34f, oy + 3f)
        facePath.cubicTo(ox + 36f, oy + 6f, ox + 38f, oy + 9f, ox + 36f, oy + 12f)
        facePath.cubicTo(ox + 38f, oy + 16f, ox + 38f, oy + 22f, ox + 35f, oy + 28f)
        facePath.cubicTo(ox + 32f, oy + 36f, ox + 24f, oy + 40f, ox + 14f, oy + 38f)
        facePath.cubicTo(ox + 2f, oy + 36f, ox - 10f, oy + 26f, ox - 15f, oy + 12f)
        facePath.cubicTo(ox - 20f, oy - 2f, ox - 20f, oy - 22f, ox - 14f, oy - 38f)
        facePath.cubicTo(ox - 8f, oy - 50f, ox + 8f, oy - 56f, ox + 22f, oy - 54f)
        facePath.close()
        canvas.drawPath(facePath, paint)

        // 腮红
        paint.color = withAlpha(BLUSH, 70)
        rect.set(ox - 2f, oy + 2f, ox + 18f, oy + 16f)
        canvas.drawOval(rect, paint)

        // 耳朵
        paint.color = SKIN_SHADE
        rect.set(ox - 21f, oy - 20f, ox - 7f, oy + 2f)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.8f
        paint.color = withAlpha(SKIN_DEEP, 180)
        rect.set(ox - 18f, oy - 14f, ox - 10f, oy - 2f)
        canvas.drawArc(rect, 300f, 200f, false, paint)
        paint.style = Paint.Style.FILL

        // 眼睛（侧面，朝右看）
        drawSideEye(canvas, ox + 14f, oy - 22f)

        // 眉毛
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = BROW
        browPath.reset()
        browPath.moveTo(ox + 1f, oy - 38f)
        browPath.quadTo(ox + 13f, oy - 44f, ox + 25f, oy - 38f)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL

        // 鼻子高光
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 95)
        canvas.drawCircle(ox + 41f, oy - 5f, 2.2f, paint)

        // 嘴（小微笑）
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = LIP_DEEP
        mouthPath.reset()
        mouthPath.moveTo(ox + 27f, oy + 10f)
        mouthPath.quadTo(ox + 33f, oy + 13f, ox + 37f, oy + 9f)
        canvas.drawPath(mouthPath, paint)
        paint.style = Paint.Style.FILL

        // 前额刘海尖 + 挑染
        drawSpike(canvas, ox + 18f, oy - 58f, ox + 38f, oy - 34f, ox + 8f, oy - 46f, 3f)
        drawSpike(canvas, ox + 6f, oy - 64f, ox + 24f, oy - 42f, ox - 2f, oy - 52f, 2f)
        paint.color = withAlpha(accent, 230)
        hairPath.reset()
        hairPath.moveTo(ox + 16f, oy - 56f)
        hairPath.quadTo(ox + 26f, oy - 46f, ox + 31f, oy - 36f)
        hairPath.quadTo(ox + 20f, oy - 46f, ox + 8f, oy - 58f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 闪电发饰
        hairPath.reset()
        hairPath.moveTo(ox + 34f, oy - 86f)
        hairPath.lineTo(ox + 22f, oy - 64f)
        hairPath.lineTo(ox + 31f, oy - 64f)
        hairPath.lineTo(ox + 20f, oy - 42f)
        hairPath.lineTo(ox + 42f, oy - 68f)
        hairPath.lineTo(ox + 33f, oy - 68f)
        hairPath.lineTo(ox + 42f, oy - 86f)
        hairPath.close()
        paint.color = accent
        canvas.drawPath(hairPath, paint)
        // 发丝高光
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(HAIR_HI, 190)
        hairPath.reset()
        hairPath.moveTo(ox - 30f, oy - 44f)
        hairPath.quadTo(ox - 10f, oy - 64f, ox + 12f, oy - 62f)
        canvas.drawPath(hairPath, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawSideEye(canvas: Canvas, cx: Float, cy: Float) {
        val hw = 9f
        val hh = 10.5f
        eyePath.reset()
        eyePath.moveTo(cx - hw, cy + 1f)
        eyePath.cubicTo(cx - hw * 0.4f, cy - hh * 1.5f, cx + hw * 0.6f, cy - hh * 1.5f, cx + hw, cy)
        eyePath.cubicTo(cx + hw * 0.5f, cy + hh * 1.08f, cx - hw * 0.5f, cy + hh * 1.08f, cx - hw, cy + 1f)
        eyePath.close()
        canvas.save()
        canvas.clipPath(eyePath)
        paint.style = Paint.Style.FILL
        paint.color = SCLERA
        canvas.drawRect(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy + hh * 1.4f, paint)
        paint.color = withAlpha(SKIN_SHADE, 85)
        rect.set(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy - hh * 0.5f)
        canvas.drawRect(rect, paint)
        val ix = cx + 2.6f
        val iy = cy - 0.5f
        paint.color = IRIS
        canvas.drawCircle(ix, iy, 7.4f, paint)
        paint.color = IRIS_LIGHT
        rect.set(ix - 6.4f, iy - 2.4f, ix + 6.4f, iy + 7.4f)
        canvas.drawOval(rect, paint)
        paint.color = IRIS
        canvas.drawCircle(ix, iy - 0.8f, 5.4f, paint)
        paint.color = PUPIL
        canvas.drawCircle(ix, iy - 0.2f, 3.3f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(ix - 2.6f, iy - 3f, 2.4f, paint)
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 190)
        canvas.drawCircle(ix + 2.6f, iy + 2.6f, 1.1f, paint)
        canvas.restore()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = LASH
        eyePath.reset()
        eyePath.moveTo(cx - hw - 0.5f, cy + 1f)
        eyePath.cubicTo(cx - hw * 0.4f, cy - hh * 1.5f, cx + hw * 0.6f, cy - hh * 1.5f, cx + hw + 0.5f, cy)
        canvas.drawPath(eyePath, paint)
        paint.strokeWidth = 2.2f
        eyePath.reset()
        eyePath.moveTo(cx + hw + 0.5f, cy)
        eyePath.lineTo(cx + hw + 5f, cy - 2.2f)
        canvas.drawPath(eyePath, paint)
        paint.style = Paint.Style.FILL
    }

    // ================= 第2/3步：正面（横脖子舞 / 米字拉伸） =================
    private fun drawFrontScene(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val stage = pose.stage
        val side = pose.side.coerceIn(-1f, 1f)
        val dx0 = pose.dirX.coerceIn(-1f, 1f)
        val dy0 = pose.dirY.coerceIn(-1f, 1f)

        drawGlow(canvas, accent, pulse)

        // ---- 肩膀 / 卫衣 ----
        paint.style = Paint.Style.FILL
        paint.color = SHIRT
        rect.set(50f, 288f, 310f, 384f)
        canvas.drawRoundRect(rect, 48f, 48f, paint)
        paint.color = SHIRT_HI
        rect.set(76f, 298f, 284f, 362f)
        canvas.drawRoundRect(rect, 32f, 32f, paint)
        paint.color = SHIRT
        rect.set(102f, 316f, 258f, 384f)
        canvas.drawRoundRect(rect, 34f, 34f, paint)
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

        // ---- 头部变换：横脖子（水平平移）/ 米字（八方向拉伸）----
        var dx = 0f
        var dy = 0f
        var theta = 0f
        if (stage == 1) {
            dx = 18f * side
            theta = 0.045f * side
        } else {
            dx = 15f * dx0
            dy = 9f * dy0
            theta = 0.075f * dx0
        }

        // 脖子顶部连接点跟随头部变换
        val lp = transformPoint(160f, 246f, dx, dy, theta, 1f)
        val rp = transformPoint(200f, 246f, dx, dy, theta, 1f)

        // ---- 脖子（随头平移 / 拉伸弯曲）----
        paint.color = SKIN_SHADE
        neckPath.reset()
        neckPath.moveTo(160f, 292f)
        neckPath.quadTo((160f + lp[0]) / 2f - 2f, (292f + lp[1]) / 2f, lp[0], lp[1])
        neckPath.lineTo(rp[0], rp[1])
        neckPath.quadTo((200f + rp[0]) / 2f + 2f, (292f + rp[1]) / 2f, 200f, 292f)
        neckPath.close()
        canvas.drawPath(neckPath, paint)

        // 横脖子舞：头两侧水平动感残影
        if (stage == 1) {
            val b = kotlin.math.abs(side)
            if (b > 0.25f) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = withAlpha(accent, (b * 150f).toInt().coerceIn(0, 255))
                val dir = if (side < 0f) -1f else 1f
                for (i in 1..2) {
                    val tx = 180f - dir * (92f + i * 10f)
                    for (j in 0..1) {
                        val ty = 128f + j * 30f
                        canvas.drawLine(tx, ty, tx - dir * 12f, ty, paint)
                    }
                }
                paint.style = Paint.Style.FILL
            }
        } else {
            // 米字拉伸：8 个方向提示点 + 当前方向高亮
            val rx = 68f
            val ry = 42f
            for (i in 0 until 8) {
                val ux = com.example.deskminute.data.NeckRepository.STAR_DX[i]
                val uy = com.example.deskminute.data.NeckRepository.STAR_DY[i]
                val px = 180f + rx * ux
                val py = 168f + ry * uy
                paint.color = withAlpha(Palette.TEXT_MUTED, 120)
                canvas.drawCircle(px, py, 2.6f, paint)
            }
            val cur = currentStarIndex(dx0, dy0)
            if (cur >= 0) {
                val ux = com.example.deskminute.data.NeckRepository.STAR_DX[cur]
                val uy = com.example.deskminute.data.NeckRepository.STAR_DY[cur]
                val px = 180f + rx * ux
                val py = 168f + ry * uy
                paint.color = withAlpha(accent, (70 + 80 * pulse).toInt())
                canvas.drawCircle(px, py, 9f + 3f * pulse, paint)
                paint.color = accent
                canvas.drawCircle(px, py, 4.2f, paint)
            }
        }

        // ---- 头部 ----
        canvas.save()
        canvas.translate(dx, dy)
        canvas.rotate(theta * 180f / PI.toFloat(), 180f, 270f)
        drawHead(canvas, accent)
        canvas.restore()
    }

    private fun currentStarIndex(dx: Float, dy: Float): Int {
        var best = -1
        var bestDot = 0.2f
        for (i in 0 until 8) {
            val dot = dx * com.example.deskminute.data.NeckRepository.STAR_DX[i] +
                dy * com.example.deskminute.data.NeckRepository.STAR_DY[i]
            if (dot > bestDot) {
                bestDot = dot
                best = i
            }
        }
        return best
    }

    private fun transformPoint(x: Float, y: Float, dx: Float, dy: Float, theta: Float, sc: Float): FloatArray {
        val sx = 180f + (x - 180f) * sc
        val sy = 150f + (y - 150f) * sc
        val c = kotlin.math.cos(theta)
        val s = kotlin.math.sin(theta)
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

    /** 正面头部（与转眼球/瘦脸统一的炸毛人物） */
    private fun drawHead(canvas: Canvas, accent: Int) {
        paint.style = Paint.Style.FILL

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

        paint.color = withAlpha(BLUSH, 58)
        rect.set(CX - 67f, 185f, CX - 37f, 203f)
        canvas.drawOval(rect, paint)
        rect.set(CX + 37f, 185f, CX + 67f, 203f)
        canvas.drawOval(rect, paint)

        drawEye(canvas, 150f, 160f, -1f)
        drawEye(canvas, 210f, 160f, 1f)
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
