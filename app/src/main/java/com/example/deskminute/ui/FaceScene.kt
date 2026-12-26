package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.min

/**
 * 瘦脸操人脸演示动画（清爽扁平插画风，中性风格男女皆宜，360x300 设计稿自适应缩放）：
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
    private val facePath = Path()
    private val hairPath = Path()
    private val eyePath = Path()
    private val browPath = Path()
    private val mouthPath = Path()

    // 配色：干净柔和的暖肤色 + 深蓝灰发色 + 豆沙唇色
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
    private const val MOUTH_IN = 0xFF5A2732.toInt()
    private const val TONGUE = 0xFFF27A90.toInt()
    private const val TONGUE_LIGHT = 0xFFFFB4C0.toInt()
    private const val TONGUE_DEEP = 0xFFD15A74.toInt()
    private const val SHIRT = 0xFF243447.toInt()
    private const val SHIRT_HI = 0xFF33495F.toInt()

    private const val CX = 180f
    private const val CY = 150f
    /** 脸半宽（中性脸型，下颊自然收窄） */
    private const val FACE_HW = 72f
    private const val EYE_L = 150f
    private const val EYE_R = 210f
    private const val EYE_Y = 160f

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
        drawCharacter(canvas, pose)
        canvas.restore()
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

    private fun drawCharacter(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val stage = pose.stage
        val puff = pose.puff.coerceIn(-1f, 1f)
        val kSuck = (-puff).coerceIn(0f, 1f)
        val side = pose.tongueSide.coerceIn(-1f, 1f)
        val bulge = abs(side)
        val ang = pose.circleAngle
        val amt = pose.circleAmount.coerceIn(0f, 1f)
        val halfW = FACE_HW + if (stage == 0) 6f * puff else 0f

        paint.style = Paint.Style.FILL

        // ---- 背景光晕与拍点光环 ----
        paint.color = withAlpha(accent, (12 + 20 * pulse).toInt())
        canvas.drawCircle(CX, CY, 132f, paint)
        if (pulse > 0.01f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = withAlpha(accent, (pulse * 100f).toInt())
            canvas.drawCircle(CX, CY, 114f + (1f - pulse) * 26f, paint)
            paint.style = Paint.Style.FILL
        }

        // ---- 后层头发（雷霆杀马特炸毛：后发底 + 放射状尖刺）----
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

        // ---- 肩膀 / 卫衣 ----
        paint.color = SHIRT
        rect.set(52f, 282f, 308f, 380f)
        canvas.drawRoundRect(rect, 48f, 48f, paint)
        paint.color = SHIRT_HI
        rect.set(78f, 292f, 282f, 356f)
        canvas.drawRoundRect(rect, 32f, 32f, paint)
        paint.color = SHIRT
        rect.set(104f, 310f, 256f, 380f)
        canvas.drawRoundRect(rect, 34f, 34f, paint)

        // ---- 脖子 ----
        paint.color = SKIN_SHADE
        rect.set(162f, 226f, 198f, 302f)
        canvas.drawRoundRect(rect, 14f, 14f, paint)
        paint.color = withAlpha(SKIN_DEEP, 90)
        rect.set(162f, 236f, 198f, 262f)
        canvas.drawRoundRect(rect, 12f, 12f, paint)
        // 领口
        paint.color = SHIRT_HI
        rect.set(140f, 264f, 220f, 314f)
        canvas.drawOval(rect, paint)
        paint.color = SKIN_SHADE
        rect.set(153f, 268f, 207f, 302f)
        canvas.drawOval(rect, paint)
        // 领口装饰线
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 170)
        rect.set(150f, 272f, 210f, 306f)
        canvas.drawArc(rect, 24f, 132f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 脸颊鼓包（画在脸轮廓之前，向外突出形成鼓包）----
        paint.color = SKIN
        when (stage) {
            0 -> if (puff > 0.02f) {
                val r = 21f + 10f * puff
                canvas.drawCircle(CX - 64f - 8f * puff, 196f, r, paint)
                canvas.drawCircle(CX + 64f + 8f * puff, 196f, r, paint)
            }
            1 -> if (bulge > 0.02f) {
                val dir = if (side < 0f) -1f else 1f
                canvas.drawCircle(CX + dir * (halfW + 2f + 8f * bulge), 198f, 18f + 16f * bulge, paint)
            }
            else -> Unit
        }

        // ---- 脸 ----
        paint.color = SKIN
        canvas.drawPath(buildFace(halfW), paint)
        // 下颌柔和阴影
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.color = withAlpha(SKIN_DEEP, 70)
        rect.set(CX - halfW + 10f, 106f, CX + halfW - 10f, 242f)
        canvas.drawArc(rect, 28f, 124f, false, paint)
        paint.style = Paint.Style.FILL
        // 额头柔和提亮
        paint.color = withAlpha(SKIN_LIGHT, 150)
        rect.set(CX - 34f, 96f, CX + 34f, 132f)
        canvas.drawOval(rect, paint)

        // ---- 外层鼓包描边（舌头顶腮 / 转圈，画在脸上更醒目）----
        when (stage) {
            1 -> if (bulge > 0.02f) {
                val dir = if (side < 0f) -1f else 1f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.6f
                paint.color = withAlpha(accent, (120 + 100 * pulse).toInt().coerceIn(0, 255))
                canvas.drawCircle(CX + dir * (halfW + 2f + 8f * bulge), 198f, 16f + 16f * bulge, paint)
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(0xFFFFFFFF.toInt(), 90)
                canvas.drawCircle(
                    CX + dir * (halfW + 2f + 8f * bulge) - 5f,
                    190f,
                    4.5f,
                    paint
                )
            }
            2 -> if (amt > 0.02f) {
                val bx = CX + 56f * cos(ang)
                val by = 202f + 32f * sin(ang)
                val br = 10f + 12f * amt
                paint.color = withAlpha(accent, (60 + 80 * pulse).toInt())
                canvas.drawCircle(bx, by, br + 8f + 4f * pulse, paint)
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

        // ---- 刘海：杀马特尖刺刘海 + 长鬓角 + 挑染 + 闪电发饰 ----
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
        // 两侧长尖鬓角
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
        // 主题色挑染发尖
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
        // 闪电发饰（雷霆感）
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
        paint.color = withAlpha(HAIR_HI, 150)
        hairPath.reset()
        hairPath.moveTo(128f, 96f)
        hairPath.quadTo(140f, 70f, 162f, 56f)
        canvas.drawPath(hairPath, paint)
        hairPath.reset()
        hairPath.moveTo(166f, 44f)
        hairPath.quadTo(178f, 36f, 190f, 42f)
        canvas.drawPath(hairPath, paint)
        paint.style = Paint.Style.FILL

        // ---- 腮红 / 吸腮阴影 ----
        when (stage) {
            0 -> {
                if (kSuck > 0.02f) {
                    // 吸脸：颧骨外凸高光、两颊深深内凹、太阳穴塌陷、法令纹加深，整张脸吸得干巴抽象
                    paint.color = withAlpha(mixColors(SKIN, 0xFFFFFFFF.toInt(), 0.4f), (190 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 44f, 170f, 11f + 2f * kSuck, 4.5f), paint)
                    canvas.drawOval(ovalAt(CX + 44f, 170f, 11f + 2f * kSuck, 4.5f), paint)
                    // 两颊内凹大阴影
                    paint.color = withAlpha(SKIN_DEEP, (155 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 48f, 194f, 13f + 3f * kSuck, 22f + 4f * kSuck), paint)
                    canvas.drawOval(ovalAt(CX + 48f, 194f, 13f + 3f * kSuck, 22f + 4f * kSuck), paint)
                    // 更深的凹槽内芯
                    paint.color = withAlpha(0xFFB47A62.toInt(), (150 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 50f, 196f, 7.5f, 14f), paint)
                    canvas.drawOval(ovalAt(CX + 50f, 196f, 7.5f, 14f), paint)
                    // 太阳穴塌陷
                    paint.color = withAlpha(SKIN_DEEP, (115 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX - 59f, 150f, 5.5f, 14f), paint)
                    canvas.drawOval(ovalAt(CX + 59f, 150f, 5.5f, 14f), paint)
                    // 法令纹
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2.5f
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.color = withAlpha(SKIN_DEEP, (205 * kSuck).toInt())
                    browPath.reset()
                    browPath.moveTo(CX - 21f, 197f)
                    browPath.quadTo(CX - 29f, 205f, CX - 25f, 215f)
                    canvas.drawPath(browPath, paint)
                    browPath.reset()
                    browPath.moveTo(CX + 21f, 197f)
                    browPath.quadTo(CX + 29f, 205f, CX + 25f, 215f)
                    canvas.drawPath(browPath, paint)
                    paint.style = Paint.Style.FILL
                    // 下巴阴影加深
                    paint.color = withAlpha(SKIN_DEEP, (105 * kSuck).toInt())
                    canvas.drawOval(ovalAt(CX, 236f, 11f, 4f), paint)
                }
                if (puff > -0.2f) {
                    paint.color = withAlpha(BLUSH, (55 + 55 * puff.coerceAtLeast(0f)).toInt())
                    canvas.drawOval(ovalAt(CX - 52f, 194f, 15f + 4f * puff.coerceAtLeast(0f), 9f), paint)
                    canvas.drawOval(ovalAt(CX + 52f, 194f, 15f + 4f * puff.coerceAtLeast(0f), 9f), paint)
                }
            }
            1 -> {
                val dir = if (side < 0f) -1f else 1f
                paint.color = withAlpha(BLUSH, (50 + 90 * bulge).toInt().coerceIn(0, 255))
                canvas.drawOval(ovalAt(CX + dir * 48f, 194f, 14f + 5f * bulge, 8.5f), paint)
                paint.color = withAlpha(BLUSH, 52)
                canvas.drawOval(ovalAt(CX - dir * 48f, 194f, 12f, 8f), paint)
            }
            else -> {
                paint.color = withAlpha(BLUSH, 52)
                canvas.drawOval(ovalAt(CX - 48f, 194f, 13f, 8f), paint)
                canvas.drawOval(ovalAt(CX + 48f, 194f, 13f, 8f), paint)
            }
        }

        // ---- 眼睛 ----
        val eyeRy = when (stage) {
            0 -> 11.5f - 3.2f * puff.coerceAtLeast(0f) + 2.2f * kSuck
            else -> 11.5f
        }
        drawEye(canvas, EYE_L, EYE_Y, eyeRy, -1f)
        drawEye(canvas, EYE_R, EYE_Y, eyeRy, 1f)
        if (stage == 0 && kSuck > 0.02f) {
            // 吸脸时眼袋 / 黑眼圈，加强消瘦抽象感
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(SKIN_DEEP, (200 * kSuck).toInt())
            rect.set(136f, 170f, 164f, 183f)
            canvas.drawArc(rect, 20f, 140f, false, paint)
            rect.set(196f, 170f, 224f, 183f)
            canvas.drawArc(rect, 20f, 140f, false, paint)
            paint.style = Paint.Style.FILL
        }

        // ---- 眉毛（细挑眉，随表情抬落）----
        val browDy = when (stage) {
            0 -> -2.5f * puff.coerceAtLeast(0f) - 5f * kSuck
            else -> 0f
        }
        drawBrow(canvas, EYE_L, browDy)
        drawBrow(canvas, EYE_R, browDy)

        // ---- 鼻子 ----
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(SKIN_DEEP, 200)
        browPath.reset()
        browPath.moveTo(CX - 3f, 188f)
        browPath.quadTo(CX, 193f, CX + 5f, 189f)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 90)
        canvas.drawCircle(CX + 2f, 183f, 2.2f, paint)

        // ---- 嘴巴与舌头 ----
        when (stage) {
            0 -> drawPuffMouth(canvas, puff)
            1 -> drawSideTongue(canvas, side, bulge)
            else -> drawCircleTongue(canvas, ang, amt)
        }
    }

    private fun ovalAt(cx: Float, cy: Float, rx: Float, ry: Float): RectF {
        rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        return rect
    }

    /** 一根炸毛尖刺：从 (x1,y1) 到发尖 (tx,ty) 再回到 (x2,y2)，bend 控制弯度 */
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

    private fun drawBrow(canvas: Canvas, cx: Float, browDy: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = BROW
        browPath.reset()
        browPath.moveTo(cx - 17f, 141f + browDy)
        browPath.quadTo(cx - 2f, 132f + browDy, cx + 16f, 138f + browDy)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL
    }

    /** 杏仁形大眼：眼白 + 棕调虹膜 + 高光 + 上睫毛 */
    private fun drawEye(canvas: Canvas, cx: Float, cy: Float, ry: Float, outerDir: Float) {
        val hw = 17f
        val hh = ry
        eyePath.reset()
        eyePath.moveTo(cx - hw, cy + 0.5f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw, cy + 0.5f)
        eyePath.cubicTo(cx + hw * 0.5f, cy + hh * 1.08f, cx - hw * 0.5f, cy + hh * 1.08f, cx - hw, cy + 0.5f)
        eyePath.close()

        canvas.save()
        canvas.clipPath(eyePath)
        // 眼白
        paint.style = Paint.Style.FILL
        paint.color = SCLERA
        canvas.drawRect(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy + hh * 1.4f, paint)
        // 上眼睑淡淡投影
        paint.color = withAlpha(SKIN_SHADE, 85)
        rect.set(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy - hh * 0.5f)
        canvas.drawRect(rect, paint)

        // 虹膜
        val ix = cx
        val iy = cy - 0.5f
        paint.color = IRIS
        canvas.drawCircle(ix, iy, 10.4f, paint)
        paint.color = IRIS_LIGHT
        rect.set(ix - 9.2f, iy - 3.8f, ix + 9.2f, iy + 10f)
        canvas.drawOval(rect, paint)
        paint.color = IRIS
        canvas.drawCircle(ix, iy - 1.2f, 7.7f, paint)
        // 瞳孔
        paint.color = PUPIL
        canvas.drawCircle(ix, iy - 0.2f, 4.7f, paint)
        // 高光
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(ix - 3.9f, iy - 4.1f, 3.3f, paint)
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 190)
        canvas.drawCircle(ix + 3.6f, iy + 3.4f, 1.6f, paint)
        canvas.restore()

        // 上睫毛线
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = LASH
        eyePath.reset()
        eyePath.moveTo(cx - hw - 0.5f, cy + 0.5f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw + 0.5f, cy + 0.5f)
        canvas.drawPath(eyePath, paint)
        // 眼尾小挑
        paint.strokeWidth = 2.4f
        eyePath.reset()
        eyePath.moveTo(cx + outerDir * (hw + 0.5f), cy + 0.5f)
        eyePath.lineTo(cx + outerDir * (hw + 5.8f), cy - 2.4f)
        canvas.drawPath(eyePath, paint)
        // 下眼睑淡线
        paint.strokeWidth = 1.4f
        paint.color = withAlpha(LASH, 110)
        eyePath.reset()
        eyePath.moveTo(cx - hw * 0.72f, cy + hh * 0.72f)
        eyePath.quadTo(cx, cy + hh * 1.06f, cx + hw * 0.72f, cy + hh * 0.72f)
        canvas.drawPath(eyePath, paint)
        paint.style = Paint.Style.FILL
    }

    /** 鼓腮吸脸：puff>0 鼓腮闭嘴；puff<0 用力吸脸嘟嘴，双颊内凹、嘴唇皱缩成小 O */
    private fun drawPuffMouth(canvas: Canvas, puff: Float) {
        val kPuff = puff.coerceIn(0f, 1f)
        val kSuck = (-puff).coerceIn(0f, 1f)
        paint.style = Paint.Style.FILL
        // 鼓腮：鼓着闭嘴，唇形饱满
        if (kSuck < 0.98f) {
            val a = ((1f - kSuck) * 255f).toInt()
            val w = 17f + 3f * kPuff
            // 下唇
            paint.color = withAlpha(LIP, a)
            rect.set(CX - w + 3f, 207f, CX + w - 3f, 223f + 1.5f * kPuff)
            canvas.drawOval(rect, paint)
            // 上唇（M 形唇峰）
            mouthPath.reset()
            mouthPath.moveTo(CX - w, 211f)
            mouthPath.quadTo(CX - 8f, 204f - 1.5f * kPuff, CX, 206.5f)
            mouthPath.quadTo(CX + 8f, 204f - 1.5f * kPuff, CX + w, 211f)
            mouthPath.quadTo(CX + 7f, 214f, CX, 213f)
            mouthPath.quadTo(CX - 7f, 214f, CX - w, 211f)
            mouthPath.close()
            paint.color = withAlpha(LIP, a)
            canvas.drawPath(mouthPath, paint)
            // 唇线
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.8f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(LIP_DEEP, (a * 0.85f).toInt())
            mouthPath.reset()
            mouthPath.moveTo(CX - w + 5f, 211.5f)
            mouthPath.quadTo(CX, 214f, CX + w - 5f, 211.5f)
            canvas.drawPath(mouthPath, paint)
            paint.style = Paint.Style.FILL
            // 下唇高光
            paint.color = withAlpha(0xFFFFFFFF.toInt(), (70 * (1f - kSuck)).toInt())
            rect.set(CX - 6f, 216f, CX + 4f, 219f)
            canvas.drawOval(rect, paint)
        }
        // 吸脸：用力嘬嘴成小 O，嘴唇变厚外翻，四周挤出放射状吸嘴褶皱
        if (kSuck > 0.02f) {
            val a = (kSuck * 255f).toInt()
            paint.color = withAlpha(LIP_DEEP, a)
            rect.set(CX - 17.5f, 195f, CX + 17.5f, 228f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(LIP, a)
            rect.set(CX - 12.8f, 199f, CX + 12.8f, 224f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(0xFFFFFFFF.toInt(), (75 * kSuck).toInt())
            rect.set(CX - 7.5f, 201f, CX + 4f, 205f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(LIP_DEEP, a)
            rect.set(CX - 5.2f, 206.6f, CX + 5.2f, 216.6f)
            canvas.drawOval(rect, paint)
            paint.color = withAlpha(MOUTH_IN, a)
            rect.set(CX - 3.4f, 208.2f, CX + 3.4f, 215.2f)
            canvas.drawOval(rect, paint)
            // 放射状吸嘴褶皱
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.1f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(SKIN_DEEP, (190 * kSuck).toInt())
            val angles = floatArrayOf(0f, 30f, 150f, 180f, 210f, 330f, 240f, 300f)
            for (deg in angles) {
                val r = deg * PI / 180.0
                val c = cos(r).toFloat()
                val sn = sin(r).toFloat()
                canvas.drawLine(
                    CX + c * 22f, 211f + sn * 19f,
                    CX + c * 28f, 211f + sn * 24f,
                    paint
                )
            }
            paint.style = Paint.Style.FILL
        }
    }

    /** 舌头左右交替顶腮：张嘴，舌头往一侧顶，口腔内被撑起、外侧脸颊鼓包 */
    private fun drawSideTongue(canvas: Canvas, side: Float, bulge: Float) {
        val mx = CX + 8f * side
        val my = 210f
        val mrx = 24f + 4f * bulge
        val mry = 14f + 1.5f * bulge

        paint.style = Paint.Style.FILL
        paint.color = MOUTH_IN
        rect.set(mx - mrx, my - mry, mx + mrx, my + mry)
        canvas.drawOval(rect, paint)

        clipboardOval(canvas, mx, my, mrx, mry)
        val tx = CX + 23f * side
        paint.color = TONGUE_DEEP
        rect.set(tx - 17f, my - 11.5f, tx + 17f, my + 11.5f)
        canvas.drawOval(rect, paint)
        paint.color = TONGUE
        rect.set(tx - 15f, my - 10f, tx + 15f, my + 10f)
        canvas.drawOval(rect, paint)
        paint.color = TONGUE_LIGHT
        canvas.drawCircle(tx + 4f * side, my - 3f, 4f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(TONGUE_DEEP, 200)
        canvas.drawLine(CX + 2f * side, my + 1f, tx + 8f * side, my + 1f, paint)
        paint.style = Paint.Style.FILL
        canvas.restore()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.8f
        paint.color = LIP
        rect.set(mx - mrx, my - mry, mx + mrx, my + mry)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.FILL
    }

    /** 舌头转圈：口腔大张，粗壮舌头在口腔内绕圈轮转，外侧鼓包跟着画圆 */
    private fun drawCircleTongue(canvas: Canvas, ang: Float, amt: Float) {
        val mcx = CX
        val mcy = 210f
        val mrx = 37f
        val mry = 23f
        paint.style = Paint.Style.FILL
        paint.color = MOUTH_IN
        rect.set(mcx - mrx, mcy - mry, mcx + mrx, mcy + mry)
        canvas.drawOval(rect, paint)

        if (amt > 0.02f) {
            clipboardOval(canvas, mcx, mcy, mrx - 2f, mry - 2f)
            for (j in 7 downTo 1) {
                val a = ang - j * 0.17f
                val tx = mcx + 21f * cos(a)
                val ty = mcy + 11.5f * sin(a)
                paint.color = withAlpha(TONGUE, ((120 - j * 12) * amt).toInt().coerceIn(0, 255))
                canvas.drawCircle(tx, ty, 12.2f - j * 0.6f, paint)
            }
            val tx = mcx + 21f * cos(ang)
            val ty = mcy + 11.5f * sin(ang)
            paint.color = TONGUE_DEEP
            canvas.drawCircle(tx, ty, 15f, paint)
            paint.color = TONGUE
            canvas.drawCircle(tx, ty, 13.2f, paint)
            paint.color = TONGUE_LIGHT
            canvas.drawCircle(tx - 4f, ty - 4f, 4.4f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(TONGUE_DEEP, 190)
            canvas.drawLine(tx - 4f, ty + 1.5f, tx + 4f, ty + 1.5f, paint)
            paint.style = Paint.Style.FILL
            canvas.restore()
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4.4f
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
