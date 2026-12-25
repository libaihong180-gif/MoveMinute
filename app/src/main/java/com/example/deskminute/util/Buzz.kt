package com.example.deskminute.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** 节拍震动：起拍短震，与音效同一拍触发 */
class Buzz(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun tap(strong: Boolean) {
        vibrator ?: return
        val ms = if (strong) 35L else 15L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amp = if (strong) VibrationEffect.DEFAULT_AMPLITUDE else 80
            vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(ms)
        }
    }

    fun cancel() {
        vibrator?.cancel()
    }
}
