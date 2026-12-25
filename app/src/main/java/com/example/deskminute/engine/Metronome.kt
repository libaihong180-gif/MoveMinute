package com.example.deskminute.engine

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.deskminute.data.TimedBeat

/**
 * 节拍调度器：按预先排好的时间轴，在主线程逐拍触发回调。
 * 动画 / 音效 / 震动都在同一个回调里执行，保证动作与音效严格对齐。
 */
class Metronome(
    private var plan: List<TimedBeat>
) {
    interface Listener {
        fun onBeat(beat: TimedBeat, elapsedMs: Long)
        fun onFinish(totalMs: Long)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var listener: Listener? = null
    private val token = Any()

    private var startReal = 0L          // 训练开始对应的 uptimeMillis
    private var elapsedBeforePause = 0L
    private var running = false
    private var finished = false

    fun setListener(l: Listener) {
        listener = l
    }

    /** 切换关卡时更换节拍计划 */
    fun setPlan(plan: List<TimedBeat>) {
        stop()
        this.plan = plan
        elapsedBeforePause = 0L
    }

    fun start() {
        if (running) return
        running = true
        finished = false
        elapsedBeforePause = 0L
        startReal = SystemClock.uptimeMillis()
        schedule(0L)
    }

    fun pause() {
        if (!running) return
        running = false
        elapsedBeforePause = SystemClock.uptimeMillis() - startReal
        handler.removeCallbacksAndMessages(token)
    }

    fun resume() {
        if (running || finished) return
        running = true
        startReal = SystemClock.uptimeMillis() - elapsedBeforePause
        schedule(elapsedBeforePause)
    }

    fun stop() {
        running = false
        finished = false
        handler.removeCallbacksAndMessages(token)
    }

    private fun schedule(alreadyElapsed: Long) {
        for (beat in plan) {
            if (beat.atMs <= alreadyElapsed) continue
            val runAt = startReal + beat.atMs
            handler.postAtTime({
                listener?.onBeat(beat, beat.atMs)
            }, token, runAt)
        }
        val last = plan.lastOrNull()?.atMs ?: 0L
        handler.postAtTime({
            finished = true
            running = false
            listener?.onFinish(last)
        }, token, startReal + last + 350)
    }

    /** 当前已进行的毫秒数（用于视图进度） */
    fun elapsedMs(now: Long): Long =
        if (running) now - startReal else elapsedBeforePause
}
