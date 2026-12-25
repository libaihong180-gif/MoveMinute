package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 瘦脸操人脸演示动画（正面扁平插画风，360x300 设计稿自适应缩放）：
 * - 鼓腮吸脸：鼓腮时两腮鼓起、脸颊变宽；吸脸时脸颊内凹、嘴唇嘟成小 O
 * - 舌头交替伸展：张嘴，舌头在口腔内向左 / 向右顶，对应侧脸颊外面鼓起一个包
 * - 舌头转圈：舌头在口腔里沿椭圆轨迹转圈，外面鼓包跟着画圆，并留下运动轨迹
 */
object FaceScene {

    data class Pose(
        /** 0 鼓腮吸脸 / 1 舌头交替 / 2 舌头转圈 */
        val stage: Int = 0,
        /** -1 吸脸嘟嘴 .. +1 鼓腮 */
        val puff: Float = 0f,
        /** -1 左顶 .. +1 右顶 */
        val tongueSide: Float = 0f,
        /** 舌头转圈角度（弧度）：PI 左 → 3PI/2 上 → 2PI 右 → PI/2 下 */
        val circleAngle: Float = PI.toFloat(),
        /** 转圈舌头 / 鼓包强度 0..1 */
        val circleAmount: Float = 0f,
        /** 拍点脉冲 1 → 0 */
        val pulse: Float = 0f,
        val accent: Int = 0xFFC9FF3D.toInt()
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val clip = Path()
    private val path = Path()

    private const val SKIN = 0xFFF7CBA8.toInt()
    private const val SKIN_SHADE = 0xFFDDA480.toInt()
    private const val SKIN_DEEP = 0xFFC4896A.toInt()
    private const val HAIR = 0xFF27364A.toInt()
    private const val HAIR_HI = 0xFF3B5068.toInt()
    private const val LIP = 0xFFD9627A.toInt()
    private const val LIP_DEEP = 0xFFA34157.toInt()
    private const val MOUTH_IN = 0xFF4A202B.toInt()
    private const val TONGUE = 0xFFF26E87.toInt()
    private const val TONGUE_LIGHT = 0xFFFFA2B4.toInt()
    private const val TONGUE_DEEP = 0xFFD14E6C.toInt()
    private const val EYE = 0xFF1D2735.toInt()
    private const val BLUSH = 0xFFFF8FA3.toInt()
    private const val SHIRT = 0xFF203244.toInt()
    private const val SHIRT_HI = 0xFF2C4359.toInt()

    private const val CX = 180f
    private const val CY = 152f
    private const val RX = 82f
    private const val RY = 98f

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
        drawFace(canvas, pose)
        canvas.restore()
    }

    private fun drawFace(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val stage = pose.stage
        val puff = pose.puff.coerceIn(-1f, 1f)
        val side = pose.tongueSide.coerceIn(-1f, 1f)
        val bulge = abs(side)
        val ang = pose.circleAngle
        val amt = pose.circleAmount.coerceIn(0f, 1f)
        val kSuck = (-puff).coerceIn(0f, 1f)

        // ---- 背景光晕与拍点光环 ----
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(accent, (12 + 20 * pulse).toInt())
        canvas.drawCircle(CX, CY, 132f, paint)
        if (pulse > 0.01f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = withAlpha(accent, (pulse * 100f).toInt())
            canvas.drawCircle(CX, CY, 112f + (1f - pulse) * 26f, paint)
        }

        // ---- 肩膀 / 衣服 ----
        paint.style = Paint.Style.FILL
        paint.color = SHIRT
        rect.set(52f, 258f, 308f, 372f)
        canvas.drawRoundRect(rect, 44f, 44f, paint)
        paint.color = SHIRT_HI
        rect.set(74f, 268f, 286f, 340f)
        canvas.drawRoundRect(rect, 30f, 30f, paint)
        paint.color = SHIRT
        rect.set(96f, 286f, 264f, 372f)
        canvas.drawRoundRect(rect, 34f, 34f, paint)

        // ---- 脖子 ----
        paint.color = SKIN_SHADE
        rect.set(157f, 222f, 203f, 292f)
        canvas.drawRoundRect(rect, 16f, 16f, paint)
        paint.color = SKIN_DEEP
        rect.set(166f, 248f, 194f, 262f)
        canvas.drawRoundRect(rect, 8f, 8f, paint)

        // ---- 后层头发 ----
        paint.color = HAIR
        rect.set(86f, 20f, 274f, 176f)
        canvas.drawRoundRect(rect, 94f, 94f, paint)

        // ---- 脸颊鼓包（画在脸轮廓之前，向外突出形成鼓包）----
        paint.color = SKIN
        when (stage) {
            0 -> if (puff > 0.02f) {
                val r = 22f + 12f * puff
                canvas.drawCircle(CX - 70f - 6f * puff, 192f, r, paint)
                canvas.drawCircle(CX + 70f + 6f * puff, 192f, r, paint)
            }
            1 -> if (bulge > 0.02f) {
                val dir = if (side < 0f) -1f else 1f
                canvas.drawCircle(CX + dir * (64f + 10f * bulge), 196f, 20f + 18f * bulge, paint)
            }
            else -> Unit
        }

        // ---- 脸 ----
        val faceRx = RX + if (stage == 0) 6f * puff else 0f
        paint.color = SKIN
        rect.set(CX - faceRx, CY - RY, CX + faceRx, CY + RY)
        canvas.drawOval(rect, paint)
        // 下颌阴影，增加立体感
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.color = withAlpha(SKIN_DEEP, 90)
        rect.set(CX - faceRx + 8f, CY - RY + 10f, CX + faceRx - 8f, CY + RY - 4f)
        canvas.drawArc(rect, 24f, 132f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 鼓包高光描边（让外层鼓包更明显）----
        when (stage) {
            1 -> if (bulge > 0.02f) {
                val dir = if (side < 0f) -1f else 1f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.6f
                paint.color = withAlpha(accent, (110 + 100 * pulse).toInt().coerceIn(0, 255))
                canvas.drawCircle(CX + dir * (64f + 10f * bulge), 196f, 18f + 18f * bulge, paint)
                paint.style = Paint.Style.FILL
            }
            2 -> if (amt > 0.02f) {
                val bx = CX + 64f * cos(ang)
                val by = 204f + 36f * sin(ang)
                val br = 11f + 13f * amt
                // 鼓包周围的光晕，随节拍脉冲
                paint.color = withAlpha(accent, (60 + 80 * pulse).toInt())
                canvas.drawCircle(bx, by, br + 8f + 4f * pulse, paint)
                // 鼓包本体：比肤色略亮 + 主题色描边，在脸上画圆
                paint.color = mixColors(SKIN, 0xFFFFFFFF.toInt(), 0.24f)
                canvas.drawCircle(bx, by, br, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.6f
                paint.color = withAlpha(accent, (150 + 80 * pulse).toInt().coerceIn(0, 255))
                canvas.drawCircle(bx, by, br, paint)
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(0xFFFFFFFF.toInt(), 110)
                canvas.drawCircle(bx - br * 0.3f, by - br * 0.3f, br * 0.34f, paint)
            }
        }

        // ---- 刘海 ----
        paint.color = HAIR
        rect.set(100f, 34f, 260f, 112f)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = HAIR_HI
        rect.set(120f, 48f, 244f, 94f)
        canvas.drawArc(rect, 200f, 140f, false, paint)
        paint.style = Paint.Style.FILL
        // 鬓角
        paint.color = HAIR
        canvas.drawCircle(102f, 118f, 12f, paint)
        canvas.drawCircle(258f, 118f, 12f, paint)

        // ---- 耳朵 ----
        paint.color = SKIN_SHADE
        canvas.drawCircle(96f, 168f, 13f, paint)
        canvas.drawCircle(264f, 168f, 13f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.color = SKIN_DEEP
        rect.set(90f, 160f, 102f, 176f)
        canvas.drawArc(rect, 280f, 150f, false, paint)
        rect.set(258f, 160f, 270f, 176f)
        canvas.drawArc(rect, 110f, 150f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 腮红 / 吸腮阴影 ----
        when (stage) {
            0 -> {
                if (kSuck > 0.02f) {
                    // 吸脸：颧骨外凸高光、两颊深深内凹、太阳穴塌陷、法令纹加深，整张脸吸得干巴抽象
                    paint.color = withAlpha(mixColors(SKIN, 0xFFFFFFFF.toInt(), 0.38f), (180 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 49f, 167f, 13f + 2f * kSuck, 5f), paint)
                    canvas.drawOval(ovalAt(CX + 49f, 167f, 13f + 2f * kSuck, 5f), paint)
                    // 两颊内凹大阴影
                    paint.color = withAlpha(SKIN_DEEP, (150 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 55f, 191f, 15f + 3f * kSuck, 24f + 4f * kSuck), paint)
                    canvas.drawOval(ovalAt(CX + 55f, 191f, 15f + 3f * kSuck, 24f + 4f * kSuck), paint)
                    // 更深的凹槽内芯
                    paint.color = withAlpha(0xFFA66A52.toInt(), (150 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 57f, 193f, 8f, 15f), paint)
                    canvas.drawOval(ovalAt(CX + 57f, 193f, 8f, 15f), paint)
                    // 太阳穴塌陷
                    paint.color = withAlpha(SKIN_DEEP, (110 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 65f, 148f, 6f, 15f), paint)
                    canvas.drawOval(ovalAt(CX + 65f, 148f, 6f, 15f), paint)
                    // 法令纹
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2.6f
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.color = withAlpha(SKIN_DEEP, (200 * kSuck).toInt())
                    path.reset()
                    path.moveTo(CX - 24f, 196f)
                    path.quadTo(CX - 33f, 205f, CX - 29f, 216f)
                    canvas.drawPath(path, paint)
                    path.reset()
                    path.moveTo(CX + 24f, 196f)
                    path.quadTo(CX + 33f, 205f, CX + 29f, 216f)
                    canvas.drawPath(path, paint)
                    paint.style = Paint.Style.FILL
                    // 下巴阴影加深
                    paint.color = withAlpha(SKIN_DEEP, (100 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX, 234f, 12f, 4.5f), paint)
                }
                if (puff > -0.2f) {
                    paint.color = withAlpha(BLUSH, (70 + 60 * puff.coerceAtLeast(0f)).toInt())
                    canvas.drawCircle(CX - 54f, 192f, 16f + 4f * puff.coerceAtLeast(0f), paint)
                    canvas.drawCircle(CX + 54f, 192f, 16f + 4f * puff.coerceAtLeast(0f), paint)
                }
            }
            1 -> {
                paint.color = withAlpha(BLUSH, (55 + 90 * bulge).toInt().coerceIn(0, 255))
                val dir = if (side < 0f) -1f else 1f
                canvas.drawCircle(CX + dir * 54f, 190f, 15f + 5f * bulge, paint)
                canvas.drawCircle(CX - dir * 54f, 190f, 13f, paint)
            }
            else -> {
                paint.color = withAlpha(BLUSH, 55)
                canvas.drawCircle(CX - 54f, 190f, 14f, paint)
                canvas.drawCircle(CX + 54f, 190f, 14f, paint)
            }
        }

        // ---- 眼睛 / 眉毛 ----
        val eyeRy = when (stage) {
            0 -> 11f - 3.5f * puff.coerceAtLeast(0f) + 2.5f * kSuck
            else -> 11f
        }
        val browDy = when (stage) {
            0 -> -3f * puff.coerceAtLeast(0f) - 4f * kSuck
            else -> 0f
        }
        drawEye(canvas, 146f, 150f, eyeRy)
        drawEye(canvas, 214f, 150f, eyeRy)
        if (stage == 0 && kSuck > 0.02f) {
            // 吸脸时眼袋 / 黑眼圈，加强消瘦抽象感
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(SKIN_DEEP, (200 * kSuck).toInt())
            rect.set(134f, 155f, 158f, 171f)
            canvas.drawArc(rect, 20f, 140f, false, paint)
            rect.set(202f, 155f, 226f, 171f)
            canvas.drawArc(rect, 20f, 140f, false, paint)
            paint.style = Paint.Style.FILL
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 4f
        paint.color = HAIR
        rect.set(132f, 122f + browDy, 160f, 136f + browDy)
        canvas.drawArc(rect, 200f, 140f, false, paint)
        rect.set(200f, 122f + browDy, 228f, 136f + browDy)
        canvas.drawArc(rect, 200f, 140f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 鼻子 ----
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.6f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = SKIN_DEEP
        rect.set(170f, 162f, 190f, 188f)
        canvas.drawArc(rect, 40f, 100f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 嘴巴与舌头 ----
        when (stage) {
            0 -> drawPuffMouth(canvas, puff)
            1 -> drawSideTongue(canvas, side, bulge)
            else -> drawCircleTongue(canvas, ang, amt, accent)
        }
    }

    private fun ovalAt(cx: Float, cy: Float, rx: Float, ry: Float): RectF {
        rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        return rect
    }

    private fun drawEye(canvas: Canvas, cx: Float, cy: Float, ry: Float) {
        paint.style = Paint.Style.FILL
        paint.color = EYE
        rect.set(cx - 9f, cy - ry, cx + 9f, cy + ry)
        canvas.drawOval(rect, paint)
        paint.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(cx + 3f, cy - ry * 0.35f, 2.6f, paint)
    }

    /** 鼓腮吸脸：puff>0 鼓腮闭嘴；puff<0 用力吸脸嘟嘴，双颊内凹、嘴唇皱缩成小 O */
    private fun drawPuffMouth(canvas: Canvas, puff: Float) {
        val kPuff = puff.coerceIn(0f, 1f)
        val kSuck = (-puff).coerceIn(0f, 1f)
        paint.style = Paint.Style.FILL
        // 鼓腮：闭唇鼓着，嘴角被腮部气压撑开
        if (kSuck < 0.98f) {
            val a = ((1f - kSuck) * 255f).toInt()
            paint.color = withAlpha(LIP, a)
            rect.set(CX - 20f - 3f * kPuff, 204f, CX + 20f + 3f * kPuff, 220f + 2f * kPuff)
            canvas.drawRoundRect(rect, 9f, 9f, paint)
            paint.color = withAlpha(LIP_DEEP, a)
            rect.set(CX - 13f, 211.5f, CX + 13f, 214.5f)
            canvas.drawRoundRect(rect, 1.5f, 1.5f, paint)
        }
        // 吸脸：用力嘬嘴成小 O，嘴唇变厚外翻，四周挤出放射状吸嘴褶皱
        if (kSuck > 0.02f) {
            val a = (kSuck * 255f).toInt()
            // 嘴唇外圈（更厚更突出）
            paint.color = withAlpha(LIP_DEEP, a)
            rect.set(CX - 18.5f, 195f, CX + 18.5f, 229f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(LIP, a)
            rect.set(CX - 13.5f, 199f, CX + 13.5f, 225f)
            canvas.drawOval(rect, paint)
            // 唇上高光
            paint.color = withAlpha(0xFFFFFFFF.toInt(), (70 * kSuck).toInt())
            rect.set(CX - 8f, 201f, CX + 4f, 205f)
            canvas.drawOval(rect, paint)
            // 嘬起来的小口：厚唇环 + 深色小孔
            paint.color = withAlpha(LIP_DEEP, a)
            rect.set(CX - 5.6f, 206.4f, CX + 5.6f, 217f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(MOUTH_IN, a)
            rect.set(CX - 3.6f, 208f, CX + 3.6f, 215.4f)
            canvas.drawOval(rect, paint)
            // 放射状吸嘴褶皱
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(SKIN_DEEP, (190 * kSuck).toInt())
            val angles = floatArrayOf(0f, 30f, 150f, 180f, 210f, 330f, 240f, 300f)
            for (deg in angles) {
                val r = deg * PI / 180.0
                val c = cos(r).toFloat()
                val sn = sin(r).toFloat()
                canvas.drawLine(
                    CX + c * 23f, 212f + sn * 20f,
                    CX + c * 29f, 212f + sn * 25f,
                    paint
                )
            }
            paint.style = Paint.Style.FILL
        }
    }

    /** 舌头左右交替顶腮：张嘴，舌头往一侧顶，口腔内被撑起、外侧脸颊鼓包 */
    private fun drawSideTongue(canvas: Canvas, side: Float, bulge: Float) {
        val mx = CX + 9f * side
        val my = 212f
        val mrx = 25f + 4f * bulge
        val mry = 15f + 1.5f * bulge

        // 口腔内部
        paint.style = Paint.Style.FILL
        paint.color = MOUTH_IN
        rect.set(mx - mrx, my - mry, mx + mrx, my + mry)
        canvas.drawOval(rect, paint)

        // 舌头剪裁在口腔内，避免露出嘴外
        clipboardOval(canvas, mx, my, mrx, mry)
        val tx = CX + 24f * side
        paint.color = TONGUE_DEEP
        rect.set(tx - 18f, my - 12f, tx + 18f, my + 12f)
        canvas.drawOval(rect, paint)
        paint.color = TONGUE
        rect.set(tx - 16f, my - 10.5f, tx + 16f, my + 10.5f)
        canvas.drawOval(rect, paint)
        paint.color = TONGUE_LIGHT
        canvas.drawCircle(tx + 4f * side, my - 3f, 4.2f, paint)
        // 舌中沟
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(TONGUE_DEEP, 200)
        canvas.drawLine(CX + 2f * side, my + 1f, tx + 8f * side, my + 1f, paint)
        paint.style = Paint.Style.FILL
        canvas.restore()

        // 嘴唇描边
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = LIP
        rect.set(mx - mrx, my - mry, mx + mrx, my + mry)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.FILL
    }

    /** 舌头转圈：口腔大张，粗壮舌头在口腔内绕圈轮转，外侧鼓包跟着画圆 */
    private fun drawCircleTongue(canvas: Canvas, ang: Float, amt: Float, accent: Int) {
        // 张开的口腔（大椭圆，能看清舌头在口中绕圈）
        val mcx = CX
        val mcy = 211f
        val mrx = 40f
        val mry = 24f
        paint.style = Paint.Style.FILL
        paint.color = MOUTH_IN
        rect.set(mcx - mrx, mcy - mry, mcx + mrx, mcy + mry)
        canvas.drawOval(rect, paint)

        // 口腔内舌头转圈范围虚线
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
        paint.color = withAlpha(accent, (120 + 80 * amt).toInt().coerceIn(0, 255))
        rect.set(mcx - 22f, mcy - 12f, mcx + 22f, mcy + 12f)
        canvas.drawOval(rect, paint)
        paint.pathEffect = null
        paint.style = Paint.Style.FILL

        if (amt > 0.02f) {
            // 舌头剪裁在口腔内，绕口腔转圈
            clipboardOval(canvas, mcx, mcy, mrx - 2f, mry - 2f)
            for (j in 7 downTo 1) {
                val a = ang - j * 0.17f
                val tx = mcx + 22f * cos(a)
                val ty = mcy + 12f * sin(a)
                paint.color = withAlpha(TONGUE, ((120 - j * 12) * amt).toInt().coerceIn(0, 255))
                canvas.drawCircle(tx, ty, 12.5f - j * 0.6f, paint)
            }
            val tx = mcx + 22f * cos(ang)
            val ty = mcy + 12f * sin(ang)
            paint.color = TONGUE_DEEP
            canvas.drawCircle(tx, ty, 15.5f, paint)
            paint.color = TONGUE
            canvas.drawCircle(tx, ty, 13.6f, paint)
            paint.color = TONGUE_LIGHT
            canvas.drawCircle(tx - 4f, ty - 4f, 4.6f, paint)
            // 舌中沟线
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(TONGUE_DEEP, 190)
            canvas.drawLine(tx - 4f, ty + 1.5f, tx + 4f, ty + 1.5f, paint)
            paint.style = Paint.Style.FILL
            canvas.restore()
        }

        // 嘴唇描边
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4.6f
        paint.color = LIP
        rect.set(mcx - mrx, mcy - mry, mcx + mrx, mcy + mry)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.FILL
    }

    /** 以椭圆裁剪，restore 由调用方配对 */
    private fun clipboardOval(canvas: Canvas, cx: Float, cy: Float, rx: Float, ry: Float) {
        clip.reset()
        rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        clip.addOval(rect, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)
    }
}
