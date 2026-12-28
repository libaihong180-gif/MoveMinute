package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min

/**
 * 瘦肚子演示动画（与颈部/眼部/瘦脸同一套扁平插画风格，360x300 设计稿自适应缩放）：
 * 正面站姿人物随节拍用力吸肚子：腰腹两侧明显收窄、肚脐内陷、腰侧出现向内箭头与虚线轮廓对比，
 * 同时嘟嘴呼气；放松时腰腹恢复圆润。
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
    private val facePath = Path()
    private val hairPath = Path()
    private val eyePath = Path()
    private val browPath = Path()
    private val mouthPath = Path()
    private val torsoPath = Path()
    private val armPath = Path()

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

    private fun drawBody(canvas: Canvas, pose: Pose) {
        val accent = pose.accent
        val pulse = pose.pulse.coerceIn(0f, 1f)
        val suck = pose.suck.coerceIn(0f, 1f)
        val relax = 1f - suck

        drawGlow(canvas, accent, pulse)

        val chestHalf = 74f
        val hipHalf = 80f
        val shHalf = 78f
        val waistHalf = 58f + 30f * relax       // 放松 88 → 吸紧 58

        // ---- 吸肚子时露出放松状态的腰腹轮廓（accent 半透明），直观对比腰围差 ----
        if (suck > 0.05f) {
            buildTorso(88f, chestHalf, hipHalf, shHalf)
            paint.color = withAlpha(accent, (55 * suck).toInt())
            canvas.drawPath(torsoPath, paint)
        }

        // ---- 手臂（垂在身体两侧，吸肚子时腰与手臂之间空隙明显变大）----
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 17f
        paint.color = SKIN_SHADE
        drawArm(canvas, -1f)
        drawArm(canvas, 1f)
        // 短袖袖口
        paint.color = SHIRT
        paint.strokeWidth = 22f
        for (dir in intArrayOf(-1, 1)) {
            armPath.reset()
            armPath.moveTo(CX + dir * 78f, 118f)
            armPath.lineTo(CX + dir * 88f, 148f)
            canvas.drawPath(armPath, paint)
        }
        // 手
        paint.style = Paint.Style.FILL
        paint.color = SKIN
        for (dir in intArrayOf(-1, 1)) {
            canvas.drawCircle(CX + dir * 88f, 236f, 10f, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = withAlpha(SKIN_DEEP, 110)
        for (dir in intArrayOf(-1, 1)) {
            canvas.drawLine(CX + dir * 88f - 4f, 239f, CX + dir * 88f + 4f, 239f, paint)
        }
        paint.style = Paint.Style.FILL

        // ---- 躯干（皮肤底色）：腰腹宽度由吸肚子程度决定 ----
        buildTorso(waistHalf, chestHalf, hipHalf, shHalf)
        paint.color = SKIN
        canvas.drawPath(torsoPath, paint)

        // 腹部高光（放松时肚皮圆润高光更大）
        paint.color = withAlpha(SKIN_LIGHT, (50 + 70 * relax).toInt())
        rect.set(CX - 26f - 8f * relax, 166f, CX + 26f + 8f * relax, 206f + 6f * relax)
        canvas.drawOval(rect, paint)

        // 腰侧阴影，强调收窄轮廓
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(SKIN_SHADE, 150)
        for (dir in intArrayOf(-1, 1)) {
            torsoPath.reset()
            torsoPath.moveTo(CX + dir * (chestHalf - 8f), 158f)
            torsoPath.quadTo(CX + dir * (waistHalf - 5f), 190f, CX + dir * (hipHalf - 10f), 214f)
            canvas.drawPath(torsoPath, paint)
        }
        paint.style = Paint.Style.FILL

        // ---- 吸肚子时的腰侧收紧线 + 向内箭头 + 放松轮廓虚线 ----
        if (suck > 0.12f) {
            val a = (suck * 210f).toInt().coerceIn(0, 255)
            // 腹直肌两侧收缩弧线
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.6f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(SKIN_DEEP, (170 * suck).toInt())
            for (dir in intArrayOf(-1, 1)) {
                val x = CX + dir * (32f - 8f * suck)
                torsoPath.reset()
                torsoPath.moveTo(x, 170f)
                torsoPath.quadTo(x + dir * (6f - 10f * suck), 190f, x, 212f)
                canvas.drawPath(torsoPath, paint)
            }
            // 两侧向内箭头（随吸紧程度往腰里收）
            paint.strokeWidth = 3.2f
            paint.color = withAlpha(accent, a)
            for (dir in intArrayOf(-1, 1)) {
                for (yy in floatArrayOf(176f, 196f, 216f)) {
                    val tipX = CX + dir * (waistHalf + 6f)
                    val tailX = tipX + dir * (16f - 6f * suck)
                    torsoPath.reset()
                    torsoPath.moveTo(tailX, yy)
                    torsoPath.lineTo(tipX, yy)
                    torsoPath.moveTo(tipX - dir * 7f, yy - 5f)
                    torsoPath.lineTo(tipX, yy)
                    torsoPath.lineTo(tipX - dir * 7f, yy + 5f)
                    canvas.drawPath(torsoPath, paint)
                }
            }
            paint.style = Paint.Style.FILL
            // 腰部淡淡光晕
            paint.color = withAlpha(accent, (26 * suck).toInt())
            rect.set(CX - waistHalf - 4f, 164f, CX + waistHalf + 4f, 218f)
            canvas.drawRoundRect(rect, 30f, 30f, paint)
        }

        // ---- 肚脐：放松时圆润，吸紧时内陷成竖线 ----
        val navelR = 4.2f - 2.2f * suck
        paint.color = withAlpha(SKIN_DEEP, 230)
        canvas.drawCircle(CX, 196f, navelR, paint)
        if (suck > 0.05f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(SKIN_DEEP, (210 * suck).toInt())
            torsoPath.reset()
            torsoPath.moveTo(CX, 196f - 4f - 6f * suck)
            torsoPath.lineTo(CX, 196f + 4f + 6f * suck)
            canvas.drawPath(torsoPath, paint)
            paint.style = Paint.Style.FILL
        }

        // ---- 运动短上衣（露出腹部方便观察吸肚子）----
        paint.color = SHIRT
        rect.set(CX - 76f, 116f, CX + 76f, 158f)
        canvas.drawRoundRect(rect, 16f, 16f, paint)
        // 肩带
        rect.set(CX - 50f, 100f, CX - 34f, 124f)
        canvas.drawRoundRect(rect, 7f, 7f, paint)
        rect.set(CX + 34f, 100f, CX + 50f, 124f)
        canvas.drawRoundRect(rect, 7f, 7f, paint)
        // 衣摆 accent 条纹
        paint.color = withAlpha(accent, 220)
        rect.set(CX - 74f, 148f, CX + 74f, 154f)
        canvas.drawRoundRect(rect, 3f, 3f, paint)
        paint.color = withAlpha(SHIRT_HI, 200)
        rect.set(CX - 58f, 122f, CX + 58f, 136f)
        canvas.drawRoundRect(rect, 8f, 8f, paint)

        // ---- 短裤 ----
        paint.color = SHORTS
        rect.set(CX - 82f, 226f, CX + 82f, 312f)
        canvas.drawRoundRect(rect, 20f, 20f, paint)
        paint.color = SHIRT_HI
        rect.set(CX - 81f, 228f, CX + 81f, 248f)
        canvas.drawRoundRect(rect, 10f, 10f, paint)
        paint.color = withAlpha(accent, 230)
        rect.set(CX - 30f, 234f, CX + 30f, 240f)
        canvas.drawRoundRect(rect, 3f, 3f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = withAlpha(Palette.TEXT_MUTED, 120)
        torsoPath.reset()
        torsoPath.moveTo(CX, 252f)
        torsoPath.lineTo(CX, 300f)
        canvas.drawPath(torsoPath, paint)
        paint.style = Paint.Style.FILL

        // ---- 脖子 ----
        paint.color = SKIN_SHADE
        rect.set(CX - 12f, 86f, CX + 12f, 112f)
        canvas.drawRoundRect(rect, 8f, 8f, paint)

        // ---- 头部 ----
        drawHead(canvas, accent, suck)
    }

    private fun buildTorso(waistHalf: Float, chestHalf: Float, hipHalf: Float, shHalf: Float) {
        torsoPath.reset()
        torsoPath.moveTo(CX - shHalf, 108f)
        torsoPath.cubicTo(CX - shHalf - 4f, 124f, CX - chestHalf, 130f, CX - chestHalf, 150f)
        torsoPath.cubicTo(CX - chestHalf, 164f, CX - waistHalf, 166f, CX - waistHalf, 190f)
        torsoPath.cubicTo(CX - waistHalf, 212f, CX - hipHalf, 214f, CX - hipHalf, 234f)
        torsoPath.lineTo(CX + hipHalf, 234f)
        torsoPath.cubicTo(CX + hipHalf, 214f, CX + waistHalf, 212f, CX + waistHalf, 190f)
        torsoPath.cubicTo(CX + waistHalf, 166f, CX + chestHalf, 164f, CX + chestHalf, 150f)
        torsoPath.cubicTo(CX + chestHalf, 130f, CX + shHalf + 4f, 124f, CX + shHalf, 108f)
        torsoPath.close()
    }

    private fun drawArm(canvas: Canvas, dir: Float) {
        armPath.reset()
        armPath.moveTo(CX + dir * 78f, 120f)
        armPath.quadTo(CX + dir * 90f, 170f, CX + dir * 88f, 232f)
        canvas.drawPath(armPath, paint)
    }

    private fun drawHead(canvas: Canvas, accent: Int, suck: Float) {
        paint.style = Paint.Style.FILL

        // 后脑炸毛底
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(CX, 16f)
        hairPath.cubicTo(CX + 24f, 14f, CX + 40f, 30f, CX + 40f, 56f)
        hairPath.cubicTo(CX + 40f, 72f, CX + 36f, 84f, CX + 30f, 92f)
        hairPath.cubicTo(CX + 16f, 98f, CX - 16f, 98f, CX - 30f, 92f)
        hairPath.cubicTo(CX - 36f, 84f, CX - 40f, 72f, CX - 40f, 56f)
        hairPath.cubicTo(CX - 40f, 30f, CX - 24f, 14f, CX, 16f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 雷霆炸毛尖刺
        drawSpike(canvas, CX - 36f, 56f, CX - 64f, 42f, CX - 36f, 34f, -3f)
        drawSpike(canvas, CX - 34f, 34f, CX - 50f, 6f, CX - 16f, 22f, -3f)
        drawSpike(canvas, CX - 14f, 20f, CX - 16f, 2f, CX + 8f, 16f, -1f)
        drawSpike(canvas, CX + 8f, 16f, CX + 24f, 2f, CX + 28f, 20f, 2f)
        drawSpike(canvas, CX + 26f, 22f, CX + 56f, 6f, CX + 46f, 34f, 4f)
        drawSpike(canvas, CX + 38f, 38f, CX + 68f, 40f, CX + 40f, 62f, 3f)

        // 脸
        paint.color = SKIN
        facePath.reset()
        facePath.moveTo(CX, 24f)
        facePath.cubicTo(CX + 19f, 24f, CX + 30f, 40f, CX + 30f, 58f)
        facePath.cubicTo(CX + 30f, 74f, CX + 22f, 86f, CX + 10f, 91f)
        facePath.quadTo(CX, 94f, CX - 10f, 91f)
        facePath.cubicTo(CX - 22f, 86f, CX - 30f, 74f, CX - 30f, 58f)
        facePath.cubicTo(CX - 30f, 40f, CX - 19f, 24f, CX, 24f)
        facePath.close()
        canvas.drawPath(facePath, paint)
        // 额头提亮
        paint.color = withAlpha(SKIN_LIGHT, 150)
        rect.set(CX - 14f, 32f, CX + 14f, 46f)
        canvas.drawOval(rect, paint)
        // 腮红（憋气时更明显）
        paint.color = withAlpha(BLUSH, (55 + 35 * suck).toInt())
        rect.set(CX - 29f, 68f, CX - 12f, 79f)
        canvas.drawOval(rect, paint)
        rect.set(CX + 12f, 68f, CX + 29f, 79f)
        canvas.drawOval(rect, paint)

        // 眼睛（吸紧时微微眯起）
        drawEye(canvas, CX - 12f, 60f, -1f, suck)
        drawEye(canvas, CX + 12f, 60f, 1f, suck)

        // 眉毛：吸紧时坚定下压
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = BROW
        browPath.reset()
        browPath.moveTo(CX - 21f, 50f + 2f * suck)
        browPath.quadTo(CX - 13f, 45f + 2f * suck, CX - 4f, 48f + 3f * suck)
        canvas.drawPath(browPath, paint)
        browPath.reset()
        browPath.moveTo(CX + 21f, 50f + 2f * suck)
        browPath.quadTo(CX + 13f, 45f + 2f * suck, CX + 4f, 48f + 3f * suck)
        canvas.drawPath(browPath, paint)
        paint.style = Paint.Style.FILL

        // 嘴：放松微笑 → 吸肚子时嘟成小 O 呼气
        val smileA = 1f - suck
        if (smileA > 0.05f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = withAlpha(LIP_DEEP, (230 * smileA).toInt())
            mouthPath.reset()
            mouthPath.moveTo(CX - 7f, 76f)
            mouthPath.quadTo(CX, 81f, CX + 7f, 76f)
            canvas.drawPath(mouthPath, paint)
            paint.style = Paint.Style.FILL
        }
        if (suck > 0.05f) {
            paint.color = withAlpha(LIP, (255 * suck).toInt())
            rect.set(CX - 4.5f, 75f - 1.5f * suck, CX + 4.5f, 82f + 1.5f * suck)
            canvas.drawOval(rect, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.4f
            paint.color = withAlpha(LIP_DEEP, (200 * suck).toInt())
            rect.set(CX - 3.2f, 76.5f - suck, CX + 3.2f, 80.5f + suck)
            canvas.drawOval(rect, paint)
            paint.style = Paint.Style.FILL
        }

        // 尖刺刘海 + 挑染 + 闪电发饰
        paint.color = HAIR
        hairPath.reset()
        hairPath.moveTo(CX - 31f, 60f)
        hairPath.cubicTo(CX - 34f, 30f, CX - 18f, 12f, CX, 12f)
        hairPath.cubicTo(CX + 18f, 12f, CX + 34f, 30f, CX + 31f, 60f)
        hairPath.cubicTo(CX + 26f, 44f, CX + 20f, 38f, CX + 16f, 34f)
        hairPath.lineTo(CX + 12f, 48f)
        hairPath.lineTo(CX + 6f, 30f)
        hairPath.lineTo(CX, 46f)
        hairPath.lineTo(CX - 6f, 30f)
        hairPath.lineTo(CX - 12f, 48f)
        hairPath.lineTo(CX - 16f, 34f)
        hairPath.cubicTo(CX - 22f, 40f, CX - 27f, 46f, CX - 31f, 60f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 挑染
        paint.color = withAlpha(accent, 230)
        hairPath.reset()
        hairPath.moveTo(CX + 8f, 20f)
        hairPath.quadTo(CX + 2f, 34f, CX + 1f, 44f)
        hairPath.quadTo(CX + 8f, 36f, CX + 14f, 24f)
        hairPath.close()
        canvas.drawPath(hairPath, paint)
        // 闪电发饰
        hairPath.reset()
        hairPath.moveTo(CX + 32f, 6f)
        hairPath.lineTo(CX + 22f, 22f)
        hairPath.lineTo(CX + 29f, 22f)
        hairPath.lineTo(CX + 20f, 38f)
        hairPath.lineTo(CX + 38f, 20f)
        hairPath.lineTo(CX + 31f, 20f)
        hairPath.lineTo(CX + 40f, 6f)
        hairPath.close()
        paint.color = accent
        canvas.drawPath(hairPath, paint)
        // 发丝高光
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = withAlpha(HAIR_HI, 190)
        hairPath.reset()
        hairPath.moveTo(CX - 20f, 30f)
        hairPath.quadTo(CX - 4f, 18f, CX + 16f, 26f)
        canvas.drawPath(hairPath, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawEye(canvas: Canvas, cx: Float, cy: Float, outerDir: Float, suck: Float) {
        val hw = 8.5f
        val hh = 7.2f * (1f - 0.25f * suck)
        eyePath.reset()
        eyePath.moveTo(cx - hw, cy + 0.4f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw, cy + 0.4f)
        eyePath.cubicTo(cx + hw * 0.5f, cy + hh * 1.08f, cx - hw * 0.5f, cy + hh * 1.08f, cx - hw, cy + 0.4f)
        eyePath.close()
        canvas.save()
        canvas.clipPath(eyePath)
        paint.style = Paint.Style.FILL
        paint.color = SCLERA
        canvas.drawRect(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy + hh * 1.4f, paint)
        paint.color = withAlpha(SKIN_SHADE, 85)
        rect.set(cx - hw - 2f, cy - hh * 1.4f, cx + hw + 2f, cy - hh * 0.5f)
        canvas.drawRect(rect, paint)
        paint.color = IRIS
        canvas.drawCircle(cx, cy - 0.3f, 5.4f * (1f - 0.1f * suck), paint)
        paint.color = IRIS_LIGHT
        rect.set(cx - 4.8f, cy - 2.2f, cx + 4.8f, cy + 5.6f)
        canvas.drawOval(rect, paint)
        paint.color = IRIS
        canvas.drawCircle(cx, cy - 0.6f, 4.0f, paint)
        paint.color = PUPIL
        canvas.drawCircle(cx, cy - 0.2f, 2.5f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(cx - 2.0f, cy - 2.2f, 1.8f, paint)
        canvas.restore()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = LASH
        eyePath.reset()
        eyePath.moveTo(cx - hw - 0.3f, cy + 0.4f)
        eyePath.cubicTo(cx - hw * 0.55f, cy - hh * 1.5f, cx + hw * 0.55f, cy - hh * 1.5f, cx + hw + 0.3f, cy + 0.4f)
        canvas.drawPath(eyePath, paint)
        paint.strokeWidth = 1.9f
        eyePath.reset()
        eyePath.moveTo(cx + outerDir * (hw + 0.3f), cy + 0.4f)
        eyePath.lineTo(cx + outerDir * (hw + 4.2f), cy - 1.8f)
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
