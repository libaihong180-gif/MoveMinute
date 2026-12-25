package com.example.deskminute.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.View

/** 全局配色：深墨底色 + 荧光青柠品牌色 + 左青右橙的双脚色 */
object Palette {
    val BG_TOP = 0xFF101822.toInt()
    val BG_BOTTOM = 0xFF070B10.toInt()
    val SURFACE = 0xFF151E29.toInt()
    val SURFACE_HI = 0xFF1D2A38.toInt()
    val STROKE = 0xFF263545.toInt()

    val LIME = 0xFFC9FF3D.toInt()
    val CYAN = 0xFF2EE6E6.toInt()
    val CORAL = 0xFFFF8A3D.toInt()
    val AMBER = 0xFFFFC247.toInt()

    val TEXT = 0xFFF4F7FA.toInt()
    val TEXT_SUB = 0xFF93A4B6.toInt()
    val TEXT_MUTED = 0xFF5F7183.toInt()
    val INK = 0xFF0B1118.toInt()

    val LEFT = CYAN
    val RIGHT = CORAL

    val STAGE_SYNC = 0xFFC9FF3D.toInt()
    val STAGE_ALT = 0xFF38D9F5.toInt()
    val STAGE_SPRINT = 0xFFFF9A3D.toInt()
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
fun Context.sp(v: Float): Float = v * resources.displayMetrics.scaledDensity

fun Context.roundBg(
    color: Int,
    radiusDp: Int,
    strokeDp: Int = 0,
    strokeColor: Int = Color.TRANSPARENT
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = dp(radiusDp).toFloat()
    setColor(color)
    if (strokeDp > 0) setStroke(dp(strokeDp), strokeColor)
}

fun Context.gradientBg(
    colors: IntArray,
    radiusDp: Int,
    orientation: GradientDrawable.Orientation = GradientDrawable.Orientation.LEFT_RIGHT,
    strokeDp: Int = 0,
    strokeColor: Int = Color.TRANSPARENT
): GradientDrawable = GradientDrawable(orientation, colors).apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = dp(radiusDp).toFloat()
    if (strokeDp > 0) setStroke(dp(strokeDp), strokeColor)
}

/** 带水波纹的可点击圆角背景（用原背景作为 content，保持圆角裁剪） */
fun Context.ripple(
    content: GradientDrawable,
    radiusDp: Int,
    rippleColor: Int = 0x33FFFFFF
): RippleDrawable {
    val mask = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(Color.WHITE)
    }
    return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
}

fun boldTypeface(): Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

/** 在两色之间线性混合，t=0 取 a，t=1 取 b */
fun mixColors(a: Int, b: Int, t: Float): Int {
    val r = (Color.red(a) * (1 - t) + Color.red(b) * t).toInt()
    val g = (Color.green(a) * (1 - t) + Color.green(b) * t).toInt()
    val bl = (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt()
    return Color.rgb(r, g, bl)
}

fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
