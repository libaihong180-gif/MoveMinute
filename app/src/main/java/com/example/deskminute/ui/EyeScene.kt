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
 * 转眼球演示动画（清爽扁平插画风大眼特写，中性风格男女皆宜，360x300 设计稿自适应缩放）：
 * - 上下扫视：两只眼睛的瞳孔一起上看 / 下看，眉毛随视线抬落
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
    private val facePath = Path()
    private val hairPath = Path()
    private val eyePath = Path()
    private val browPath = Path()
    private val mouthPath = Path()

    // 与瘦脸人物同一套配色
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
    private const val FACE_HW = 76f
    private const val EYE_L = 142f
    private const val EYE_R = 218f
    private const val EYE_Y = 162f
    private const val EYE_HW = 24f
    private const val EYE_HH = 16.5f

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

    private fun buildFace(halfW: Float): Path {
        facePath.reset()
        facePath.moveTo(CX, 62f)
        facePath.cubicTo(CX + halfW * 0.62f, 62f, CX + halfW, 96f, CX + halfW, 148f)
        facePath.cubicTo(CX + halfW, 186f, CX + halfW * 0.74f, 222f, CX + halfW * 0.32f, 240f)
        facePath.quadTo(CX, 248f, CX - halfW * 0.32f, 240f)
        facePath.cubicTo(CX - halfW * 0.74f, 222f, CX - halfW, 186f, CX - halfW, 148f)
        facePath.cubicTo(CX - halfW, 96f, CX - halfW * 0.62f, 62f, CX, 62f)
        facePath.close()
        return facePath
    }

    private fun drawScene(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val stage = pose.stage
        val lx = pose.lookX.coerceIn(-1f, 1f)
        val ly = pose.lookY.coerceIn(-1f, 1f)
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

        // ---- 后层头发（雷霆杀马特炸毛：后发底 + 放射状尖刺）----
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(CX, 30f)
        hairPath.cubicTo(238f, 28f, 272f, 72f, 270f, 132f)
        hairPath.cubicTo(269f, 166f, 262f, 194f, 252f, 214f)
        hairPath.cubicTo(218f, 228f, 142f, 228f, 108f, 214f)
        hairPath.cubicTo(98f, 194f, 91f, 166f, 90f, 132f)
        hairPath.cubicTo(88f, 72f, 122f, 32f, CX, 30f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        drawSpike(canvas, 100f, 132f, 54f, 94f, 104f, 82f, -6f)
        drawSpike(canvas, 102f, 82f, 82f, 16f, 148f, 42f, -6f)
        drawSpike(canvas, 136f, 44f, 130f, 2f, 176f, 32f, -2f)
        drawSpike(canvas, 170f, 32f, 198f, 0f, 212f, 34f, 3f)
        drawSpike(canvas, 204f, 36f, 252f, 6f, 238f, 56f, 6f)
        drawSpike(canvas, 234f, 56f, 298f, 32f, 258f, 94f, 8f)
        drawSpike(canvas, 256f, 96f, 308f, 104f, 260f, 142f, 6f)

        // ---- 肩膀 / 卫衣 ----
        paint.color = SHIRT
        rect.set(50f, 284f, 310f, 380f)
        canvas.drawRoundRect(rect, 48f, 48f, paint)
        paint.color = SHIRT_HI
        rect.set(76f, 294f, 284f, 358f)
        canvas.drawRoundRect(rect, 32f, 32f, paint)
        paint.color = SHIRT
        rect.set(102f, 312f, 258f, 380f)
        canvas.drawRoundRect(rect, 34f, 34f, paint)

        // ---- 脖子与领口 ----
        paint.color = SKIN_SHADE
        rect.set(162f, 226f, 198f, 300f)
        canvas.drawRoundRect(rect, 14f, 14f, paint)
        paint.color = withAlpha(SKIN_DEEP, 90)
        rect.set(162f, 236f, 198f, 262f)
        canvas.drawRoundRect(rect, 12f, 12f, paint)
        paint.color = SHIRT_HI
        rect.set(138f, 264f, 222f, 316f)
        canvas.drawOval(rect, paint)
        paint.color = SKIN_SHADE
        rect.set(152f, 268f, 208f, 302f)
        canvas.drawOval(rect, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(accent, 170)
        rect.set(150f, 272f, 210f, 306f)
        canvas.drawArc(rect, 24f, 132f, false, paint)
        paint.style = Paint.Style.FILL

        // ---- 脸 ----
        paint.color = SKIN
        canvas.drawPath(buildFace(FACE_HW), paint)
        // 下颌柔和阴影
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.color = withAlpha(SKIN_DEEP, 70)
        rect.set(CX - FACE_HW + 10f, 104f, CX + FACE_HW - 10f, 242f)
        canvas.drawArc(rect, 28f, 124f, false, paint)
        paint.style = Paint.Style.FILL
        // 额头提亮
        paint.color = withAlpha(SKIN_LIGHT, 150)
        rect.set(CX - 36f, 96f, CX + 36f, 134f)
        canvas.drawOval(rect, paint)

        // ---- 腮红 ----
        paint.color = withAlpha(BLUSH, 60)
        canvas.drawOval(ovalAt(CX - 58f, 198f, 16f, 9f), paint)
        canvas.drawOval(ovalAt(CX + 58f, 198f, 16f, 9f), paint)
        // 腮红上的小高光点，增加精致感
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 70)
        canvas.drawCircle(CX - 66f, 194f, 2.6f, paint)
        canvas.drawCircle(CX + 50f, 194f, 2.6f, paint)

        // ---- 鼻子 ----
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(SKIN_DEEP, 190)
        browPath.reset()
        browPath.moveTo(CX - 3f, 193f)
        browPath.quadTo(CX, 198f, CX + 5f, 194f)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 90)
        canvas.drawCircle(CX + 2f, 188f, 2.1f, paint)

        // ---- 嘴唇（柔和豆沙唇色，嘴角带一点笑意）----
        drawLips(canvas)

        // ---- 刘海：杀马特尖刺刘海 + 长鬓角 + 挑染 + 闪电发饰 ----
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(96f, 146f)
        hairPath.cubicTo(86f, 76f, 124f, 26f, CX, 26f)
        hairPath.cubicTo(238f, 26f, 274f, 76f, 264f, 146f)
        hairPath.cubicTo(258f, 118f, 248f, 100f, 234f, 88f)
        hairPath.lineTo(224f, 130f)
        hairPath.lineTo(210f, 86f)
        hairPath.lineTo(190f, 126f)
        hairPath.lineTo(CX, 80f)
        hairPath.lineTo(160f, 124f)
        hairPath.lineTo(150f, 86f)
        hairPath.lineTo(138f, 130f)
        hairPath.cubicTo(122f, 112f, 106f, 122f, 96f, 146f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 两侧长尖鬓角
        hairPath.reset()
        hairPath.moveTo(96f, 126f)
        hairPath.cubicTo(86f, 164f, 90f, 198f, 102f, 228f)
        hairPath.cubicTo(106f, 192f, 112f, 156f, 128f, 122f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        hairPath.reset()
        hairPath.moveTo(264f, 126f)
        hairPath.cubicTo(274f, 164f, 270f, 198f, 258f, 228f)
        hairPath.cubicTo(254f, 192f, 248f, 156f, 232f, 122f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 主题色挑染发尖
        paint.color = withAlpha(accent, 230)
        hairPath.reset()
        hairPath.moveTo(152f, 58f)
        hairPath.quadTo(138f, 90f, 136f, 112f)
        hairPath.quadTo(150f, 92f, 164f, 66f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        hairPath.reset()
        hairPath.moveTo(214f, 56f)
        hairPath.quadTo(226f, 88f, 230f, 110f)
        hairPath.quadTo(214f, 90f, 202f, 64f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 闪电发饰
        hairPath.reset()
        hairPath.moveTo(244f, 22f)
        hairPath.lineTo(228f, 52f)
        hairPath.lineTo(239f, 52f)
        hairPath.lineTo(226f, 82f)
        hairPath.lineTo(254f, 46f)
        hairPath.lineTo(242f, 46f)
        hairPath.lineTo(254f, 22f)
        hairPath.close()
        paint.color = accent
        canvas.drawPath(hairPath, paint)
        // 发丝高光
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.2f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(HAIR_HI, 205)
        hairPath.reset()
        hairPath.moveTo(134f, 70f)
        hairPath.quadTo(180f, 42f, 226f, 68f)
        canvas.drawPath(hairPath, paint)
        paint.color = withAlpha(HAIR_HI, 150)
        hairPath.reset()
        hairPath.moveTo(126f, 94f)
        hairPath.quadTo(138f, 68f, 162f, 54f)
        canvas.drawPath(hairPath, paint)
        paint.style = Paint.Style.FILL

        // ---- 眼球偏移 ----
        var ox = lx * 9.5f
        var oy = ly * 6.2f
        if (stage == 2 && amt > 0.02f) {
            ox = 9.5f * cos(ang) * amt
            oy = 6.2f * sin(ang) * amt
        }

        // ---- 眉毛（随视线抬落）----
        val browDy = -4.5f * ly
        drawBrow(canvas, EYE_L, browDy)
        drawBrow(canvas, EYE_R, browDy)

        // ---- 两只大眼 ----
        drawEye(canvas, EYE_L, EYE_Y, ox, oy, -1f, stage, ang, amt, accent)
        drawEye(canvas, EYE_R, EYE_Y, ox, oy, 1f, stage, ang, amt, accent)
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

    private fun drawLips(canvas: Canvas) {
        val y = 214f
        paint.style = Paint.Style.FILL
        // 下唇
        paint.color = LIP
        rect.set(CX - 12f, y - 1f, CX + 12f, y + 9f)
        canvas.drawOval(rect, paint)
        // 上唇
        mouthPath.reset()
        mouthPath.moveTo(CX - 15f, y)
        mouthPath.quadTo(CX - 7f, y - 6.5f, CX, y - 4f)
        mouthPath.quadTo(CX + 7f, y - 6.5f, CX + 15f, y)
        mouthPath.quadTo(CX + 6f, y + 3.5f, CX, y + 2.5f)
        mouthPath.quadTo(CX - 6f, y + 3.5f, CX - 15f, y)
        mouthPath.close()
        paint.color = LIP
        canvas.drawPath(mouthPath, paint)
        // 唇线
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.7f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(LIP_DEEP, 220)
        mouthPath.reset()
        mouthPath.moveTo(CX - 11f, y + 0.5f)
        mouthPath.quadTo(CX, y + 3.2f, CX + 11f, y + 0.5f)
        canvas.drawPath(mouthPath, paint)
        paint.style = Paint.Style.FILL
        // 下唇高光
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 85)
        rect.set(CX - 5f, y + 3f, CX + 3f, y + 5.6f)
        canvas.drawOval(rect, paint)
    }

    private fun drawBrow(canvas: Canvas, cx: Float, browDy: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.6f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = BROW
        browPath.reset()
        browPath.moveTo(cx - 22f, 133f + browDy)
        browPath.quadTo(cx - 2f, 123f + browDy, cx + 21f, 130f + browDy)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        ox: Float,
        oy: Float,
        outerDir: Float,
        stage: Int,
        ang: Float,
        amt: Float,
        accent: Int
    ) {
        val hw = EYE_HW
        val hh = EYE_HH
        eyePath.reset()
        eyePath.moveTo(cx - hw, cy + 1f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw, cy + 1f)
        eyePath.cubicTo(cx + hw * 0.5f, cy + hh * 1.08f, cx - hw * 0.5f, cy + hh * 1.08f, cx - hw, cy + 1f)
        eyePath.close()

        canvas.save()
        canvas.clipPath(eyePath)
        // 眼白
        paint.style = Paint.Style.FILL
        paint.color = SCLERA
        canvas.drawRect(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy + hh * 1.4f, paint)
        // 上眼睑投影
        paint.color = withAlpha(SKIN_SHADE, 90)
        rect.set(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy - hh * 0.5f)
        canvas.drawRect(rect, paint)

        // 环绕转眼：虹膜运动残影
        if (stage == 2 && amt > 0.02f) {
            for (j in 6 downTo 1) {
                val a = ang - j * 0.19f
                val gx = cx + 9.5f * cos(a) * amt
                val gy = cy + 6.2f * sin(a) * amt
                paint.color = withAlpha(accent, ((70 - j * 9) * amt).toInt().coerceIn(0, 255))
                canvas.drawCircle(gx, gy, 13.2f - j * 0.7f, paint)
            }
        }

        // 虹膜
        val ix = cx + ox
        val iy = cy + oy - 0.5f
        paint.color = IRIS
        canvas.drawCircle(ix, iy, 13.4f, paint)
        paint.color = IRIS_LIGHT
        rect.set(ix - 11.8f, iy - 4.6f, ix + 11.8f, iy + 13f)
        canvas.drawOval(rect, paint)
        paint.color = IRIS
        canvas.drawCircle(ix, iy - 1.4f, 10f, paint)
        // 瞳孔
        paint.color = PUPIL
        canvas.drawCircle(ix, iy - 0.2f, 6f, paint)
        // 高光
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(ix - 5f, iy - 5.2f, 4.2f, paint)
        paint.color = withAlpha(0xFFFFFFFF.toInt(), 200)
        canvas.drawCircle(ix + 4.8f, iy + 4.4f, 2.1f, paint)
        canvas.restore()

        // 双眼皮褶
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.7f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(SKIN_DEEP, 150)
        eyePath.reset()
        eyePath.moveTo(cx - hw * 0.62f, cy - hh * 0.72f)
        eyePath.quadTo(cx, cy - hh * 1.22f, cx + hw * 0.62f, cy - hh * 0.72f)
        canvas.drawPath(eyePath, paint)

        // 上睫毛线
        paint.strokeWidth = 4f
        paint.color = LASH
        eyePath.reset()
        eyePath.moveTo(cx - hw - 0.5f, cy + 1f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw + 0.5f, cy + 1f)
        canvas.drawPath(eyePath, paint)
        // 眼尾小挑
        paint.strokeWidth = 2.8f
        eyePath.reset()
        eyePath.moveTo(cx + outerDir * (hw + 0.5f), cy + 1f)
        eyePath.lineTo(cx + outerDir * (hw + 7.5f), cy - 2.8f)
        canvas.drawPath(eyePath, paint)
        // 下眼睑淡线
        paint.strokeWidth = 1.5f
        paint.color = withAlpha(LASH, 110)
        eyePath.reset()
        eyePath.moveTo(cx - hw * 0.72f, cy + hh * 0.74f)
        eyePath.quadTo(cx, cy + hh * 1.06f, cx + hw * 0.72f, cy + hh * 0.74f)
        canvas.drawPath(eyePath, paint)
        paint.style = Paint.Style.FILL
    }
}
