package com.example.deskminute.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.deskminute.data.ActionKind
import com.example.deskminute.data.Side
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 工位跟练场景（平面插画风）：坐在工学椅上对着桌子电脑的办公族，
 * 桌下双脚按勾脚尖 / 抬脚跟动作运动，活动脚高亮 + 光晕 + 弧线箭头 + 命中光环。
 * 所有坐标在 360 x 250 的设计稿空间里，再等比缩放到 View。
 */
object CoachScene {
    const val DESIGN_W = 360f
    const val DESIGN_H = 250f
    private const val GROUND_Y = 222f
    private const val DEG = Math.PI.toFloat() / 180f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shoePath = Path()
    private val tmpPath = Path()
    private val rect = RectF()

    private const val C_FLOOR = 0xFF1B2836.toInt()
    private const val C_DESK = 0xFF44586E.toInt()
    private const val C_DESK_HI = 0xFF6E849C.toInt()
    private const val C_CABINET = 0xFF33465A.toInt()
    private const val C_CABINET_HI = 0xFF4C647C.toInt()
    private const val C_CHAIR = 0xFF40546B.toInt()
    private const val C_CHAIR_HI = 0xFF5B738C.toInt()
    private const val C_COLUMN = 0xFF4A5F76.toInt()
    private const val C_WHEEL = 0xFF0E151D.toInt()
    private const val C_HOODIE = 0xFFEEF3F8.toInt()
    private const val C_HOODIE_SHADE = 0xFFCBD6E2.toInt()
    private const val C_SKIN = 0xFFFFD3B4.toInt()
    private const val C_HAIR = 0xFF1D2836.toInt()
    private const val C_PANTS_FAR = 0xFF2B3A4C.toInt()
    private const val C_PANTS_NEAR = 0xFF466079.toInt()
    private const val C_SHOE_IDLE = 0xFF8399AE.toInt()
    private const val C_LAPTOP = 0xFFD5E1EC.toInt()
    private const val C_LAPTOP_DARK = 0xFF2A3949.toInt()

    /**
     * @param flashLeft 0..1，左脚命中后逐渐衰减的闪光强度
     * @param flashRight 0..1，右脚命中后逐渐衰减的闪光强度
     * @param zoom 1 = 完整场景；首页卡片用 1.22 放大聚焦人物与桌下动作
     */
    fun draw(
        canvas: Canvas,
        viewW: Float,
        viewH: Float,
        kind: ActionKind,
        liftLeft: Float,
        liftRight: Float,
        activeLeft: Boolean,
        activeRight: Boolean,
        accent: Int,
        flashLeft: Float,
        flashRight: Float,
        zoom: Float = 1f
    ) {
        if (viewW <= 0f || viewH <= 0f) return
        val base = min(viewW / DESIGN_W, viewH / DESIGN_H)
        val s = base * zoom
        val focusX = if (zoom > 1f) 186f else DESIGN_W / 2f
        val focusY = if (zoom > 1f) 152f else DESIGN_H / 2f
        val tx = viewW / 2f - focusX * s
        val ty = viewH / 2f - focusY * s

        canvas.save()
        canvas.translate(tx, ty)
        canvas.scale(s, s)

        // 背景柔光（以人物为中心的一团关卡色氛围光）
        paint.style = Paint.Style.FILL
        paint.color = accent
        paint.alpha = 12; canvas.drawCircle(176f, 156f, 128f, paint)
        paint.alpha = 10; canvas.drawCircle(176f, 156f, 92f, paint)
        paint.alpha = 8; canvas.drawCircle(176f, 156f, 58f, paint)

        drawFloor(canvas)
        drawDesk(canvas)
        drawChair(canvas)

        // 远侧脚（左脚 · 青色）
        val leftPose = FootPose.compute(kind, 206f, liftLeft)
        drawLeg(canvas, 152f, 166f, 211f, 160f, leftPose.ankleX, leftPose.ankleY, C_PANTS_FAR, 22f, 16f)
        drawFoot(canvas, leftPose, Side.LEFT, liftLeft, activeLeft, flashLeft)

        drawPerson(canvas)

        // 近侧脚（右脚 · 橙色）
        val rightPose = FootPose.compute(kind, 229f, liftRight)
        drawLeg(canvas, 154f, 167f, 234f, 162f, rightPose.ankleX, rightPose.ankleY, C_PANTS_NEAR, 23f, 17f)
        drawFoot(canvas, rightPose, Side.RIGHT, liftRight, activeRight, flashRight)

        drawMotionArrow(canvas, leftPose, kind, liftLeft, activeLeft, Palette.LEFT)
        drawMotionArrow(canvas, rightPose, kind, liftRight, activeRight, Palette.RIGHT)

        canvas.restore()
    }

    // ---------- 场景道具 ----------
    private fun drawFloor(canvas: Canvas) {
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.alpha = 110
        canvas.drawOval(88f, GROUND_Y - 6f, 300f, GROUND_Y + 10f, paint)
        paint.alpha = 255
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = C_FLOOR
        paint.strokeWidth = 2f
        canvas.drawLine(36f, GROUND_Y, 340f, GROUND_Y, paint)
    }

    private fun drawDesk(canvas: Canvas) {
        // 桌面
        paint.style = Paint.Style.FILL
        paint.color = C_DESK
        rect.set(236f, 128f, 372f, 137f)
        canvas.drawRoundRect(rect, 4.5f, 4.5f, paint)
        paint.color = C_DESK_HI
        paint.alpha = 130
        rect.set(242f, 129.5f, 366f, 131.2f)
        canvas.drawRoundRect(rect, 1f, 1f, paint)
        paint.alpha = 255

        // 桌下抽屉柜 + 滑轮
        paint.color = C_CABINET
        rect.set(337f, 137f, 368f, 214f)
        canvas.drawRoundRect(rect, 5f, 5f, paint)
        paint.color = C_CABINET_HI
        paint.strokeWidth = 1.6f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(340f, 164f, 365f, 164f, paint)
        canvas.drawLine(340f, 189f, 365f, 189f, paint)
        paint.strokeWidth = 2.6f
        canvas.drawLine(347f, 151f, 358f, 151f, paint)
        canvas.drawLine(347f, 176.5f, 358f, 176.5f, paint)
        paint.color = C_WHEEL
        canvas.drawCircle(345f, 217f, 4f, paint)
        canvas.drawCircle(360f, 217f, 4f, paint)

        // 笔记本电脑（侧视）
        paint.color = C_LAPTOP
        rect.set(258f, 123f, 318f, 128f)
        canvas.drawRoundRect(rect, 2.5f, 2.5f, paint)
        paint.strokeWidth = 7.5f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = C_LAPTOP
        canvas.drawLine(313f, 124f, 301f, 90f, paint)
        paint.color = C_LAPTOP_DARK
        paint.strokeWidth = 3.2f
        canvas.drawLine(311f, 119f, 301.5f, 93f, paint)
        // 屏幕亮线
        paint.color = Palette.LIME
        paint.alpha = 150
        paint.strokeWidth = 1.4f
        canvas.drawLine(308.5f, 114f, 303f, 98f, paint)
        paint.alpha = 255

        // 桌面马克杯
        paint.color = Palette.CORAL
        rect.set(332f, 111f, 344f, 128f)
        canvas.drawRoundRect(rect, 3f, 3f, paint)
        paint.color = Palette.CORAL
        paint.alpha = 160
        paint.strokeWidth = 2.2f
        paint.style = Paint.Style.STROKE
        canvas.drawArc(342f, 115f, 351f, 124f, -80f, 160f, false, paint)
        paint.style = Paint.Style.FILL
        paint.alpha = 255
    }

    private fun drawChair(canvas: Canvas) {
        // 五星脚与滑轮
        paint.style = Paint.Style.FILL
        paint.color = C_WHEEL
        canvas.drawCircle(98f, 217.5f, 4.6f, paint)
        canvas.drawCircle(142f, 217.5f, 4.6f, paint)
        canvas.drawCircle(186f, 217.5f, 4.6f, paint)
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 5f
        paint.color = C_COLUMN
        canvas.drawLine(142f, 199f, 100f, 217f, paint)
        canvas.drawLine(142f, 199f, 142f, 217f, paint)
        canvas.drawLine(142f, 199f, 184f, 217f, paint)
        // 气柱
        paint.strokeWidth = 9f
        paint.color = C_COLUMN
        canvas.drawLine(142f, 198f, 142f, 172f, paint)
        paint.strokeWidth = 2f
        paint.color = C_CHAIR_HI
        paint.alpha = 150
        canvas.drawLine(139f, 196f, 139f, 174f, paint)
        paint.alpha = 255

        // 椅背
        tmpPath.reset()
        tmpPath.moveTo(133f, 171f)
        tmpPath.quadTo(119f, 136f, 131f, 102f)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 13f
        paint.color = C_CHAIR
        canvas.drawPath(tmpPath, paint)
        tmpPath.reset()
        tmpPath.moveTo(130f, 166f)
        tmpPath.quadTo(117f, 136f, 127f, 108f)
        paint.strokeWidth = 3.6f
        paint.color = C_CHAIR_HI
        paint.alpha = 170
        canvas.drawPath(tmpPath, paint)
        paint.alpha = 255

        // 坐垫
        paint.style = Paint.Style.FILL
        paint.color = C_CHAIR
        rect.set(114f, 166f, 193f, 181f)
        canvas.drawRoundRect(rect, 7.5f, 7.5f, paint)
        paint.color = C_CHAIR_HI
        paint.alpha = 150
        rect.set(119f, 167.5f, 186f, 172f)
        canvas.drawRoundRect(rect, 2.5f, 2.5f, paint)
        paint.alpha = 255
    }

    private fun drawPerson(canvas: Canvas) {
        // 帽子/连帽衫的帽兜
        paint.style = Paint.Style.FILL
        paint.color = C_HOODIE_SHADE
        canvas.drawCircle(160f, 98f, 16f, paint)

        // 躯干（连帽衫：粗圆头线胶囊）
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 45f
        paint.color = C_HOODIE
        canvas.drawLine(153f, 160f, 172f, 110f, paint)
        // 衣服暗部
        paint.strokeWidth = 6f
        paint.color = C_HOODIE_SHADE
        paint.alpha = 150
        canvas.drawLine(141f, 160f, 160f, 113f, paint)
        paint.alpha = 255
        // 胸前荧光小标
        paint.color = Palette.LIME
        rect.set(163f, 136f, 181f, 140f)
        canvas.drawRoundRect(rect, 2f, 2f, paint)

        // 脖子
        paint.strokeWidth = 11f
        paint.color = C_SKIN
        canvas.drawLine(181f, 96f, 181f, 108f, paint)

        // 头发 + 脸（侧脸朝右）
        paint.color = C_HAIR
        canvas.drawCircle(182f, 77f, 20.5f, paint)
        paint.color = C_SKIN
        canvas.drawCircle(188f, 82f, 17.5f, paint)
        // 耳朵
        canvas.drawCircle(179f, 82f, 4.6f, paint)
        // 眼睛 + 微笑
        paint.color = C_HAIR
        canvas.drawCircle(196f, 81f, 2.1f, paint)
        paint.strokeWidth = 1.5f
        paint.strokeCap = Paint.Cap.ROUND
        paint.style = Paint.Style.STROKE
        paint.alpha = 190
        canvas.drawArc(191f, 87f, 201f, 94f, 25f, 80f, false, paint)
        paint.style = Paint.Style.FILL
        paint.alpha = 255

        // 耳机（工位通勤感）
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 4.6f
        paint.color = C_HAIR
        tmpPath.reset()
        tmpPath.moveTo(174f, 70f)
        tmpPath.quadTo(180f, 52f, 199f, 60f)
        canvas.drawPath(tmpPath, paint)
        paint.style = Paint.Style.FILL
        rect.set(171f, 72f, 183f, 90f)
        canvas.drawRoundRect(rect, 5f, 5f, paint)
        paint.color = Palette.LIME
        canvas.drawCircle(177f, 81f, 2.2f, paint)

        // 手臂：肩 → 肘 → 手（搭在键盘上）
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 13f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = C_HOODIE
        tmpPath.reset()
        tmpPath.moveTo(176f, 116f)
        tmpPath.lineTo(200f, 146f)
        tmpPath.lineTo(254f, 130f)
        canvas.drawPath(tmpPath, paint)
        // 袖口
        paint.strokeWidth = 9f
        paint.color = C_HOODIE_SHADE
        canvas.drawLine(246f, 132f, 252f, 130.5f, paint)
        // 手
        paint.style = Paint.Style.FILL
        paint.color = C_SKIN
        canvas.drawCircle(258f, 130f, 6f, paint)
    }

    private fun drawLeg(
        canvas: Canvas,
        hipX: Float, hipY: Float,
        kneeX: Float, kneeY: Float,
        ankleX: Float, ankleY: Float,
        color: Int,
        thighW: Float,
        shinW: Float
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = color
        paint.strokeWidth = thighW
        canvas.drawLine(hipX, hipY, kneeX, kneeY, paint)
        paint.strokeWidth = shinW
        canvas.drawLine(kneeX, kneeY, ankleX, ankleY, paint)
        paint.style = Paint.Style.FILL
    }

    // ---------- 脚部姿态与绘制 ----------
    private class FootPose(
        val kind: ActionKind,
        val pivotX: Float,
        val pivotY: Float,
        val angleDeg: Float,
        val ankleX: Float,
        val ankleY: Float,
        val footX: Float
    ) {
        companion object {
            fun compute(kind: ActionKind, footX: Float, lift: Float): FootPose {
                val heelX = footX - 12f
                if (kind == ActionKind.DORSIFLEX) {
                    // 脚跟贴地，脚尖上勾（绕脚跟逆时针抬起前掌）
                    val deg = -lift * 36f
                    val rad = deg * DEG
                    val lx = 12f
                    val ly = -16f
                    val ax = heelX + lx * cos(rad) - ly * sin(rad)
                    val ay = GROUND_Y + lx * sin(rad) + ly * cos(rad)
                    return FootPose(kind, heelX, GROUND_Y, deg, ax, ay, footX)
                } else {
                    // 前掌贴地，脚跟提起（绕脚尖顺时针抬起脚跟）
                    val toeX = heelX + 41f
                    val deg = lift * 32f
                    val rad = deg * DEG
                    val lx = 12f - 41f
                    val ly = -16f
                    val ax = toeX + lx * cos(rad) - ly * sin(rad)
                    val ay = GROUND_Y + lx * sin(rad) + ly * cos(rad)
                    return FootPose(kind, toeX, GROUND_Y, deg, ax, ay, footX)
                }
            }
        }
    }

    private fun drawFoot(
        canvas: Canvas,
        pose: FootPose,
        side: Side,
        lift: Float,
        active: Boolean,
        flashT: Float
    ) {
        val color = if (side == Side.LEFT) Palette.LEFT else Palette.RIGHT
        val lit = active || lift > 0.08f
        val bodyColor = if (lit) color else C_SHOE_IDLE

        // 鞋底彩色小圆点作为静态识别色
        paint.style = Paint.Style.FILL

        if (lit) {
            // 活动脚光晕
            val glowX = if (pose.kind == ActionKind.DORSIFLEX) pose.pivotX + 18f else pose.pivotX - 18f
            paint.color = color
            paint.alpha = 34
            canvas.drawCircle(glowX, GROUND_Y - 10f, 34f, paint)
            paint.alpha = 26
            canvas.drawCircle(glowX, GROUND_Y - 10f, 22f, paint)
            paint.alpha = 255
        }

        // 鞋以脚跟为本地原点；勾脚绕脚跟旋转，抬脚跟绕脚尖旋转
        val heelWorldX = if (pose.kind == ActionKind.DORSIFLEX) pose.pivotX else pose.pivotX - 41f
        canvas.save()
        canvas.translate(heelWorldX, pose.pivotY)
        if (pose.kind == ActionKind.DORSIFLEX) {
            canvas.rotate(pose.angleDeg)
        } else {
            canvas.rotate(pose.angleDeg, 41f, 0f)
        }

        // 运动鞋轮廓（脚跟底为原点，鞋尖朝右）
        shoePath.reset()
        shoePath.moveTo(-1f, 0f)
        shoePath.lineTo(-1f, -12f)
        shoePath.quadTo(1f, -17.5f, 9f, -17.5f)
        shoePath.quadTo(18f, -17.5f, 25f, -11f)
        shoePath.quadTo(34f, -9.5f, 40f, -5.5f)
        shoePath.quadTo(43.5f, -1.5f, 39f, 0f)
        shoePath.close()
        paint.style = Paint.Style.FILL
        paint.color = bodyColor
        canvas.drawPath(shoePath, paint)

        // 袜口
        paint.color = 0xFFF2F6FA.toInt()
        rect.set(5f, -19.5f, 15.5f, -13f)
        canvas.drawRoundRect(rect, 3.2f, 3.2f, paint)

        // 鞋底亮条
        paint.color = if (lit) Color.WHITE else 0xFFB9C8D7.toInt()
        paint.alpha = if (lit) 230 else 120
        rect.set(2f, -3.4f, 38f, -0.8f)
        canvas.drawRoundRect(rect, 1.3f, 1.3f, paint)
        paint.alpha = 255

        // 鞋面高光
        paint.color = Color.WHITE
        paint.alpha = if (lit) 70 else 36
        rect.set(20f, -13.5f, 31f, -11f)
        canvas.drawRoundRect(rect, 1.2f, 1.2f, paint)
        paint.alpha = 255
        canvas.restore()

        // 命中扩散光环
        if (flashT > 0f) {
            val r = 16f + 28f * (1f - flashT)
            paint.style = Paint.Style.STROKE
            paint.color = color
            paint.alpha = (flashT * 210).toInt()
            paint.strokeWidth = 3.4f
            canvas.drawCircle(pose.footX + 8f, GROUND_Y - 10f, r, paint)
            paint.alpha = 255
            paint.style = Paint.Style.FILL
        }
    }

    /** 活动脚旁的弧形向上箭头，提示发力方向 */
    private fun drawMotionArrow(
        canvas: Canvas,
        pose: FootPose,
        kind: ActionKind,
        lift: Float,
        active: Boolean,
        color: Int
    ) {
        if (!active || lift < 0.12f) return
        val a = lift.coerceIn(0f, 1f)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = color
        paint.alpha = (235f * a).toInt()
        paint.strokeWidth = 3.4f

        tmpPath.reset()
        val tipX: Float
        val tipY: Float
        if (kind == ActionKind.DORSIFLEX) {
            val toeX = pose.pivotX + 41f
            tipX = toeX + 10f
            tipY = GROUND_Y - 38f
            tmpPath.moveTo(toeX + 3f, GROUND_Y - 8f)
            tmpPath.quadTo(toeX + 17f, GROUND_Y - 18f, tipX, tipY)
        } else {
            val heelX = pose.pivotX - 41f
            tipX = heelX - 10f
            tipY = GROUND_Y - 36f
            tmpPath.moveTo(heelX - 3f, GROUND_Y - 6f)
            tmpPath.quadTo(heelX - 17f, GROUND_Y - 16f, tipX, tipY)
        }
        canvas.drawPath(tmpPath, paint)
        canvas.drawLine(tipX, tipY, tipX - 8f, tipY + 7.5f, paint)
        canvas.drawLine(tipX, tipY, tipX + 8f, tipY + 7.5f, paint)

        paint.alpha = 255
        paint.style = Paint.Style.FILL
    }
}
