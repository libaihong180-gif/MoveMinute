package com.example.deskminute.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/** 深色渐变 + 两团柔光晕染背景，首页与跟练页共用 */
class BackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var baseShader: Shader? = null
    private var glowA: Shader? = null
    private var glowB: Shader? = null
    private val glowColorA = Palette.LIME
    private val glowColorB = Palette.CYAN

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        baseShader = LinearGradient(
            0f, 0f, w * 0.35f, h.toFloat(),
            intArrayOf(Palette.BG_TOP, Palette.BG_BOTTOM), null, Shader.TileMode.CLAMP
        )
        glowA = RadialGradient(
            w * 0.92f, h * 0.06f, w * 0.75f,
            intArrayOf(withAlpha(glowColorA, 46), withAlpha(glowColorA, 0)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        glowB = RadialGradient(
            w * 0.04f, h * 0.62f, w * 0.85f,
            intArrayOf(withAlpha(glowColorB, 34), withAlpha(glowColorB, 0)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = baseShader
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = glowA
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = glowB
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or (alpha shl 24)
}
