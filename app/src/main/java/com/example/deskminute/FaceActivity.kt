package com.example.deskminute

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.deskminute.audio.SoundManager
import com.example.deskminute.data.FaceRepository
import com.example.deskminute.data.FaceStage
import com.example.deskminute.data.Phase
import com.example.deskminute.data.Side
import com.example.deskminute.data.TimedBeat
import com.example.deskminute.engine.Metronome
import com.example.deskminute.ui.BackdropView
import com.example.deskminute.ui.FaceView
import com.example.deskminute.ui.Palette
import com.example.deskminute.ui.boldTypeface
import com.example.deskminute.ui.dp
import com.example.deskminute.ui.gradientBg
import com.example.deskminute.ui.mixColors
import com.example.deskminute.ui.ripple
import com.example.deskminute.ui.roundBg
import com.example.deskminute.ui.withAlpha
import com.example.deskminute.util.Buzz
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 1 分钟瘦脸跟练页：三步（鼓腮吸脸 / 舌头交替伸展 / 舌头转圈伸展），
 * 每步配野蜂飞舞风的节奏 BGM，人脸动画与节拍严格同步。
 */
class FaceActivity : Activity() {

    private lateinit var metro: Metronome
    private lateinit var faceView: FaceView
    private lateinit var sound: SoundManager
    private lateinit var buzz: Buzz

    private lateinit var rootBox: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var heroBox: FrameLayout
    private lateinit var bpmChip: TextView
    private lateinit var progressWrap: FrameLayout
    private lateinit var progressFill: View
    private lateinit var progressPct: TextView
    private lateinit var tabBox: LinearLayout
    private lateinit var countNumber: TextView
    private lateinit var descChip: TextView
    private lateinit var heroStageBadge: TextView
    private lateinit var promptChip: TextView
    private lateinit var pauseBadge: TextView
    private lateinit var countdownOverlay: FrameLayout
    private lateinit var countdownText: TextView
    private lateinit var tipLabel: TextView
    private lateinit var mainButton: TextView
    private lateinit var finishButton: TextView
    private var overlay: View? = null

    private val tabViews = ArrayList<TextView>()

    private var currentStage = 0
    private var totalDone = 0
    private var melodyStep = 0
    private var countLeft = 3
    private var progressWidth = 0
    private var state = State.IDLE

    private enum class State { IDLE, COUNTDOWN, RUNNING, PAUSED, FINISHED }

    private val countHandler = Handler(Looper.getMainLooper())
    private val countTask = object : Runnable {
        override fun run() {
            if (countLeft > 0) {
                showCountdownTick(countLeft)
                sound.count()
                buzz.tap(true)
                countLeft--
                countHandler.postDelayed(this, 560)
            } else if (sound.faceMusicPending(currentStage)) {
                // 面部 BGM 仍在后台合成：稍等片刻再起拍
                if (countdownText.text.toString() != "♪") {
                    countdownText.text = "♪"
                    countdownText.animate().cancel()
                    countdownText.alpha = 1f
                }
                countHandler.postDelayed(this, 60)
            } else {
                countdownOverlay.visibility = View.GONE
                beginRun()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Palette.BG_BOTTOM
        window.navigationBarColor = Palette.BG_BOTTOM
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sound = SoundManager(this)
        sound.load()
        sound.prepareFaceMusic(FaceRepository.bpms(), FaceRepository.actionCounts())
        buzz = Buzz(this)
        metro = Metronome(emptyList())

        buildLayout()
        faceView.clock = { metro.elapsedMs(SystemClock.uptimeMillis()) }
        metro.setListener(object : Metronome.Listener {
            override fun onBeat(beat: TimedBeat, elapsedMs: Long) {
                if (state != State.RUNNING) return
                faceView.onBeat(beat)
                if (beat.phase == Phase.RAISE) {
                    sound.kick()
                    sound.lead(beat.side, melodyStep)
                    melodyStep++
                    buzz.tap(true)
                    totalDone = (totalDone + 1).coerceAtMost(FaceRepository.TOTAL_COUNT)
                    updateCount()
                    updatePrompt(beat)
                } else {
                    sound.hat()
                    updatePrompt(beat)
                }
            }

            override fun onFinish(totalMs: Long) {
                onStageFinish()
            }
        })
        selectStage(0, keepCount = false)
    }

    // ---------- 界面搭建 ----------
    private fun buildLayout() {
        rootBox = FrameLayout(this)
        rootBox.addView(BackdropView(this), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(14))
        }
        rootBox.addView(content, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        // 顶栏
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val back = TextView(this).apply {
            text = "‹"
            setTextColor(Palette.TEXT)
            textSize = 26f
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = ripple(roundBg(Palette.SURFACE, 20, 1, Palette.STROKE), 20)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setOnClickListener { handleExitClick() }
        }
        topBar.addView(back)
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { leftMargin = dp(12) }
        }
        titleCol.addView(TextView(this).apply {
            text = "1 分钟瘦脸"
            setTextColor(Palette.TEXT)
            textSize = 18f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        titleCol.addView(TextView(this).apply {
            text = "面部微练 · 3 步循环"
            setTextColor(Palette.TEXT_SUB)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(3) }
        })
        topBar.addView(titleCol)
        bpmChip = TextView(this).apply {
            textSize = 12f
            setTypeface(boldTypeface())
            setPadding(dp(11), dp(6), dp(11), dp(6))
            gravity = Gravity.CENTER
        }
        topBar.addView(bpmChip)
        content.addView(topBar)

        // 总进度
        val progressHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        progressHead.addView(TextView(this).apply {
            text = "总进度 · ${FaceRepository.TOTAL_COUNT} 次"
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        progressPct = TextView(this).apply {
            text = "0%"
            setTextColor(Palette.TEXT_SUB)
            textSize = 11f
            setTypeface(boldTypeface())
        }
        progressHead.addView(progressPct)
        content.addView(progressHead)

        progressWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(6)
            ).apply { topMargin = dp(5) }
            addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
                progressWidth = r - l
                updateProgress()
            }
        }
        progressWrap.addView(View(this).apply {
            background = roundBg(Palette.STROKE, 3)
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        progressFill = View(this)
        progressWrap.addView(progressFill, FrameLayout.LayoutParams(
            0, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        content.addView(progressWrap)

        // 三步标签
        tabBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(Palette.SURFACE, 18, 1, Palette.STROKE)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        FaceRepository.stages.forEachIndexed { i, stage ->
            val tab = TextView(this).apply {
                text = stage.tab
                textSize = 12f
                setTypeface(boldTypeface())
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(10))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { onTabClick(i) }
            }
            tabViews.add(tab)
            tabBox.addView(tab)
        }
        content.addView(tabBox)

        // 计数 + 当前步骤说明
        val countRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        countNumber = TextView(this).apply {
            text = "000"
            setTextColor(Palette.TEXT)
            textSize = 42f
            setTypeface(boldTypeface())
            includeFontPadding = false
        }
        countRow.addView(countNumber)
        countRow.addView(TextView(this).apply {
            text = "/${FaceRepository.TOTAL_COUNT}"
            setTextColor(Palette.TEXT_MUTED)
            textSize = 14f
            setTypeface(boldTypeface())
            setPadding(dp(6), dp(4), 0, 0)
        })
        countRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        descChip = TextView(this).apply {
            text = ""
            textSize = 12f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            setPadding(dp(13), dp(7), dp(13), dp(7))
        }
        countRow.addView(descChip)
        content.addView(countRow)

        // 人脸动画区
        heroBox = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(8) }
            clipToOutline = true
        }
        faceView = FaceView(this)
        heroBox.addView(faceView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        heroStageBadge = TextView(this).apply {
            text = "STEP 1 / 3"
            textSize = 11f
            setTypeface(boldTypeface())
            setPadding(dp(11), dp(6), dp(11), dp(6))
        }
        heroBox.addView(heroStageBadge, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
        ).apply {
            leftMargin = dp(14)
            topMargin = dp(14)
        })
        // 当前动作提示：浮在人脸下方
        promptChip = TextView(this).apply {
            text = ""
            textSize = 15f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        heroBox.addView(promptChip, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply { bottomMargin = dp(14) })
        pauseBadge = TextView(this).apply {
            text = getString(R.string.paused_badge)
            setTextColor(Palette.TEXT)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = roundBg(withAlpha(Palette.INK, 210), 18, 1, Palette.STROKE)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            visibility = View.GONE
        }
        heroBox.addView(pauseBadge, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))
        countdownOverlay = FrameLayout(this).apply {
            background = roundBg(withAlpha(Palette.INK, 205), 26)
            visibility = View.GONE
        }
        countdownText = TextView(this).apply {
            text = "3"
            textSize = 82f
            setTypeface(boldTypeface())
            setTextColor(Palette.CORAL)
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        countdownOverlay.addView(countdownText, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))
        heroBox.addView(countdownOverlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        content.addView(heroBox)

        // 要领提示
        tipLabel = TextView(this).apply {
            textSize = 11.5f
            setTextColor(Palette.TEXT_SUB)
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(10), dp(4), dp(2))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        content.addView(tipLabel)

        // 底部按钮
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        mainButton = TextView(this).apply {
            text = getString(R.string.start)
            textSize = 16f
            setTextColor(Palette.INK)
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            elevation = dp(4).toFloat()
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f)
            setOnClickListener { onMainClick() }
        }
        bottomRow.addView(mainButton)
        finishButton = TextView(this).apply {
            text = "返回"
            textSize = 14f
            setTextColor(Palette.TEXT_SUB)
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = ripple(roundBg(Palette.SURFACE, 24, 1, Palette.STROKE), 24)
            setPadding(dp(20), 0, dp(20), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(52)
            ).apply { leftMargin = dp(10) }
            setOnClickListener { onFinishButtonClick() }
        }
        bottomRow.addView(finishButton)
        content.addView(bottomRow)

        setContentView(rootBox)
    }

    // ---------- 关卡与状态 ----------
    private fun selectStage(index: Int, keepCount: Boolean) {
        val stage = FaceRepository.stages[index]
        val plan = FaceRepository.plan(index)
        metro.setPlan(plan)
        sound.stopMusic()
        faceView.stop()
        faceView.bind(plan, stage.accent)
        currentStage = index
        melodyStep = 0
        if (!keepCount) totalDone = FaceRepository.baseCount(index)
        applyStageChrome(stage)
        state = State.IDLE
        pauseBadge.visibility = View.GONE
        countdownOverlay.visibility = View.GONE
        mainButton.text = getString(R.string.start)
        mainButton.alpha = 1f
        finishButton.text = "返回"
        updateCount()
        updateProgress()
    }

    private fun applyStageChrome(stage: FaceStage) {
        val accent = stage.accent
        bpmChip.text = "${stage.bpm} BPM"
        bpmChip.setTextColor(accent)
        bpmChip.background = roundBg(withAlpha(accent, 26), 14)
        // 人脸舞台随步骤换主题色
        heroBox.background = gradientBg(
            colors = intArrayOf(
                mixColors(Palette.SURFACE_HI, accent, 0.22f),
                mixColors(Palette.SURFACE, accent, 0.05f)
            ),
            radiusDp = 28,
            orientation = GradientDrawable.Orientation.TOP_BOTTOM,
            strokeDp = 1,
            strokeColor = withAlpha(accent, 110)
        )
        heroStageBadge.text = "STEP ${currentStage + 1} / ${FaceRepository.stages.size}"
        heroStageBadge.setTextColor(accent)
        heroStageBadge.background = roundBg(withAlpha(Palette.INK, 160), 12, 1, withAlpha(accent, 120))
        tabViews.forEachIndexed { i, tab ->
            val st = FaceRepository.stages[i]
            if (i == currentStage) {
                tab.setTextColor(Color.WHITE)
                tab.background = gradientBg(
                    colors = intArrayOf(withAlpha(st.accent, 150), withAlpha(st.accent, 65)),
                    radiusDp = 15,
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT,
                    strokeDp = 1,
                    strokeColor = withAlpha(st.accent, 200)
                )
            } else {
                tab.setTextColor(Palette.TEXT_SUB)
                tab.background = null
            }
        }
        descChip.text = stage.desc
        descChip.setTextColor(accent)
        descChip.background = roundBg(withAlpha(accent, 24), 12, 1, withAlpha(accent, 80))
        // 人脸上的动作提示
        promptChip.text = stage.desc
        promptChip.setTextColor(Palette.TEXT)
        promptChip.background = roundBg(withAlpha(Palette.INK, 190), 20, 1, withAlpha(accent, 170))
        tipLabel.text = stage.tip
        countNumber.setTextColor(accent)
        mainButton.background = ripple(
            gradientBg(
                colors = intArrayOf(accent, mixColors(accent, Color.WHITE, 0.32f)),
                radiusDp = 26,
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
            ),
            26,
            withAlpha(accent, 60)
        )
        progressFill.background = gradientBg(
            colors = intArrayOf(accent, mixColors(accent, Color.WHITE, 0.35f)),
            radiusDp = 3,
            orientation = GradientDrawable.Orientation.LEFT_RIGHT
        )
    }

    private fun onMainClick() {
        when (state) {
            State.IDLE -> startCountdown()
            State.RUNNING -> performPause()
            State.PAUSED -> performResume()
            State.FINISHED -> {
                dismissOverlay()
                selectStage(0, keepCount = false)
            }
            State.COUNTDOWN -> Unit
        }
    }

    private fun onFinishButtonClick() {
        when (state) {
            State.IDLE, State.FINISHED -> handleExitClick()
            State.RUNNING -> {
                performPause()
                showExitConfirm()
            }
            State.PAUSED -> showExitConfirm()
            State.COUNTDOWN -> handleExitClick()
        }
    }

    private fun startCountdown() {
        if (state != State.IDLE) return
        dismissOverlay()
        state = State.COUNTDOWN
        countLeft = 3
        countdownText.setTextColor(FaceRepository.stages[currentStage].accent)
        countdownOverlay.visibility = View.VISIBLE
        countHandler.post(countTask)
    }

    private fun showCountdownTick(n: Int) {
        countdownText.animate().cancel()
        countdownText.text = n.toString()
        countdownText.alpha = 1f
        countdownText.scaleX = 1.3f
        countdownText.scaleY = 1.3f
        countdownText.animate()
            .scaleX(1f).scaleY(1f).alpha(0.5f)
            .setDuration(500)
            .start()
    }

    private fun beginRun() {
        countdownOverlay.visibility = View.GONE
        sound.playFaceMusic(currentStage)
        metro.start()
        faceView.start()
        state = State.RUNNING
        pauseBadge.visibility = View.GONE
        mainButton.text = getString(R.string.pause)
        mainButton.alpha = 1f
        finishButton.text = "结束"
    }

    private fun performPause() {
        if (state != State.RUNNING) return
        metro.pause()
        sound.pauseMusic()
        faceView.stop()
        state = State.PAUSED
        pauseBadge.visibility = View.VISIBLE
        mainButton.text = getString(R.string.resume)
        finishButton.text = "结束"
    }

    private fun performResume() {
        if (state != State.PAUSED) return
        dismissOverlay()
        metro.resume()
        sound.resumeMusic()
        faceView.start()
        state = State.RUNNING
        pauseBadge.visibility = View.GONE
        mainButton.text = getString(R.string.pause)
    }

    private fun onStageFinish() {
        if (state != State.RUNNING) return
        if (currentStage < FaceRepository.stages.lastIndex) {
            // 直接进入下一步，音乐与节拍重新对齐起拍
            selectStage(currentStage + 1, keepCount = true)
            beginRun()
            return
        }
        faceView.stop()
        sound.stopMusic()
        buzz.cancel()
        countHandler.removeCallbacks(countTask)
        totalDone = FaceRepository.TOTAL_COUNT
        state = State.FINISHED
        updateCount()
        updateProgress()
        promptChip.text = getString(R.string.prompt_done)
        mainButton.text = "再练一次"
        finishButton.text = "返回首页"
        // 完成整套后写入本机打卡记录（与腿操共用 desk_pref：今日次数 / 累计次数 / 连续天数）
        val prefs = getSharedPreferences("desk_pref", MODE_PRIVATE)
        val todayKey = "today_" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val todayCount = prefs.getInt(todayKey, 0) + 1
        val totalCount = prefs.getInt("total_count", 0) + 1
        prefs.edit().putInt(todayKey, todayCount).putInt("total_count", totalCount).apply()
        showFinishOverlay(todayCount, totalCount)
    }

    private fun onTabClick(index: Int) {
        if (index == currentStage && (state == State.IDLE || state == State.COUNTDOWN)) return
        countHandler.removeCallbacks(countTask)
        metro.stop()
        sound.stopMusic()
        faceView.stop()
        buzz.cancel()
        dismissOverlay()
        totalDone = FaceRepository.baseCount(index)
        selectStage(index, keepCount = true)
    }

    private fun handleExitClick() {
        when (state) {
            State.IDLE, State.FINISHED -> finish()
            State.COUNTDOWN -> {
                countHandler.removeCallbacks(countTask)
                selectStage(currentStage, keepCount = false)
            }
            State.RUNNING -> {
                performPause()
                showExitConfirm()
            }
            State.PAUSED -> showExitConfirm()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        handleExitClick()
    }

    // ---------- 刷新 ----------
    private fun updateCount() {
        countNumber.text = String.format(Locale.US, "%03d", totalDone)
    }

    private fun updateProgress() {
        val ratio = (totalDone.toFloat() / FaceRepository.TOTAL_COUNT).coerceIn(0f, 1f)
        val lp = progressFill.layoutParams
        lp.width = (progressWidth * ratio).toInt()
        progressFill.layoutParams = lp
        progressPct.text = "${(ratio * 100).toInt()}%"
    }

    private fun updatePrompt(beat: TimedBeat) {
        val txt = when (currentStage) {
            FaceRepository.PUFF -> if (beat.phase == Phase.RAISE) "鼓腮" else "吸脸嘟嘴"
            FaceRepository.TONGUE_SIDE ->
                if (beat.side == Side.LEFT) "左顶舌" else "右顶舌"
            else -> if (beat.actionIndex < 20) "正转 →" else "反转 ←"
        }
        promptChip.text = txt
    }

    // ---------- 弹层 ----------
    private fun showOverlayCard(
        title: String,
        msg: String,
        primary: String,
        secondary: String,
        onPrimary: () -> Unit,
        onSecondary: () -> Unit
    ) {
        dismissOverlay()
        val wrap = FrameLayout(this).apply {
            setBackgroundColor(withAlpha(Palette.INK, 205))
            isClickable = true
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(Palette.SURFACE_HI, 26, 1, Palette.STROKE)
            setPadding(dp(22), dp(22), dp(22), dp(18))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        card.addView(TextView(this).apply {
            text = title
            setTextColor(Palette.TEXT)
            textSize = 20f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = msg
            setTextColor(Palette.TEXT_SUB)
            textSize = 13f
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        })
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }
        btnRow.addView(TextView(this).apply {
            text = secondary
            setTextColor(Palette.TEXT_SUB)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = ripple(roundBg(Palette.SURFACE, 22, 1, Palette.STROKE), 22)
            setPadding(0, dp(12), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { rightMargin = dp(10) }
            setOnClickListener { onSecondary() }
        })
        btnRow.addView(TextView(this).apply {
            text = primary
            setTextColor(Palette.INK)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            background = ripple(
                gradientBg(
                    colors = intArrayOf(Palette.CORAL, mixColors(Palette.CORAL, Color.WHITE, 0.32f)),
                    radiusDp = 22
                ),
                22
            )
            setPadding(0, dp(12), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onPrimary() }
        })
        card.addView(btnRow)
        wrap.addView(card, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ).apply {
            leftMargin = dp(26)
            rightMargin = dp(26)
        })
        rootBox.addView(wrap, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        overlay = wrap
    }

    private fun dismissOverlay() {
        overlay?.let { rootBox.removeView(it) }
        overlay = null
    }

    private fun showFinishOverlay(todayCount: Int, totalCount: Int) {
        showOverlayCard(
            title = "瘦脸操完成",
            msg = "3 步共 ${FaceRepository.TOTAL_COUNT} 次完成\n今日打卡 $todayCount 次 · 累计打卡 $totalCount 次\n脸颊微酸发热就对了，明天继续！",
            primary = "回到首页",
            secondary = "再练一组",
            onPrimary = { finish() },
            onSecondary = {
                dismissOverlay()
                selectStage(0, keepCount = false)
            }
        )
    }

    private fun showExitConfirm() {
        showOverlayCard(
            title = getString(R.string.exit_title),
            msg = "本次未完成的进度不会保存",
            primary = getString(R.string.keep_training),
            secondary = getString(R.string.quit),
            onPrimary = {
                dismissOverlay()
                if (state == State.PAUSED) performResume()
            },
            onSecondary = {
                dismissOverlay()
                countHandler.removeCallbacks(countTask)
                metro.stop()
                sound.stopMusic()
                faceView.stop()
                buzz.cancel()
                finish()
            }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        metro.stop()
        faceView.stop()
        buzz.cancel()
        countHandler.removeCallbacks(countTask)
        sound.release()
    }
}
