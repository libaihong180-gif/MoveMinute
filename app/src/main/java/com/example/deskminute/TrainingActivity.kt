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
import com.example.deskminute.data.ActionKind
import com.example.deskminute.data.Exercise
import com.example.deskminute.data.ExerciseRepository
import com.example.deskminute.data.Phase
import com.example.deskminute.data.Side
import com.example.deskminute.data.TimedBeat
import com.example.deskminute.engine.Metronome
import com.example.deskminute.ui.BackdropView
import com.example.deskminute.ui.Palette
import com.example.deskminute.ui.TrainingView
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
import kotlin.math.roundToInt

class TrainingActivity : Activity() {

    private lateinit var exercise: Exercise
    private lateinit var metro: Metronome
    private lateinit var view: TrainingView
    private lateinit var sound: SoundManager
    private lateinit var buzz: Buzz

    private lateinit var rootBox: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var heroBox: FrameLayout
    private lateinit var titleLabel: TextView
    private lateinit var subLabel: TextView
    private lateinit var bpmChip: TextView
    private lateinit var progressWrap: FrameLayout
    private lateinit var progressFill: View
    private lateinit var progressPct: TextView
    private lateinit var tabBox: LinearLayout
    private lateinit var countNumber: TextView
    private lateinit var promptChip: TextView
    private lateinit var pauseBadge: TextView
    private lateinit var countdownOverlay: FrameLayout
    private lateinit var countdownText: TextView
    private lateinit var leftBtn: TextView
    private lateinit var rightBtn: TextView
    private lateinit var mainButton: TextView
    private lateinit var finishButton: TextView
    private lateinit var tipLabel: TextView

    private val tabViews = ArrayList<TextView>()
    private val leftOnBg: GradientDrawable by lazy { lrGradient(Palette.LEFT) }
    private val leftOffBg: GradientDrawable by lazy { lrIdle(Palette.LEFT) }
    private val rightOnBg: GradientDrawable by lazy { lrGradient(Palette.RIGHT) }
    private val rightOffBg: GradientDrawable by lazy { lrIdle(Palette.RIGHT) }

    private var currentStage = 0
    private var totalDone = 0
    private var melodyStep = 0
    private var countLeft = 3
    private var progressRatio = 0f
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
            } else if (sound.musicPending(currentStage)) {
                // BGM 仍在后台合成：稍等片刻再起拍，保证每一关都有完整音乐且与拍点对齐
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
        val id = intent.getStringExtra("exerciseId") ?: ExerciseRepository.DORSIFLEX
        exercise = ExerciseRepository.byId(id)

        window.statusBarColor = Palette.BG_BOTTOM
        window.navigationBarColor = Palette.BG_BOTTOM
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        sound = SoundManager(this)
        sound.load()
        sound.prepareMusic(
            IntArray(exercise.stages.size) { exercise.stages[it].bpm },
            IntArray(exercise.stages.size) { exercise.stages[it].sides.size }
        )
        buzz = Buzz(this)
        metro = Metronome(emptyList())

        buildLayout()
        view.clock = { metro.elapsedMs(SystemClock.uptimeMillis()) }
        selectStage(0, keepCount = false)

        metro.setListener(object : Metronome.Listener {
            override fun onBeat(beat: TimedBeat, elapsedMs: Long) {
                view.onBeat(beat)
                if (beat.phase == Phase.RAISE) {
                    sound.kick()
                    sound.lead(beat.side, melodyStep)
                    melodyStep++
                    buzz.tap(beat.side == Side.BOTH)
                    totalDone = (totalDone + 1).coerceAtMost(ExerciseRepository.TOTAL_COUNT)
                    updateCount()
                    updatePrompt(beat)
                    updateLrButtons(beat.side)
                } else {
                    sound.hat()
                }
            }

            override fun onFinish(totalMs: Long) {
                onStageFinish()
            }
        })
    }

    private fun buildLayout() {
        rootBox = FrameLayout(this)
        rootBox.addView(BackdropView(this), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(14))
        }
        rootBox.addView(content, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))

        // ---- 顶部栏：返回 + 标题 + BPM ----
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
        titleLabel = TextView(this).apply {
            text = exercise.title
            setTextColor(Palette.TEXT)
            textSize = 17f
            setTypeface(boldTypeface())
            includeFontPadding = false
        }
        subLabel = TextView(this).apply {
            setTextColor(Palette.TEXT_SUB)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(3) }
        }
        titleCol.addView(titleLabel)
        titleCol.addView(subLabel)
        topBar.addView(titleCol)
        bpmChip = TextView(this).apply {
            textSize = 12f
            setTypeface(boldTypeface())
            setPadding(dp(11), dp(6), dp(11), dp(6))
            gravity = Gravity.CENTER
        }
        topBar.addView(bpmChip)
        content.addView(topBar)

        // ---- 总进度 ----
        val progressHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        progressHead.addView(TextView(this).apply {
            text = getString(R.string.progress_label)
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
                setProgressWidth(r - l)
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

        // ---- 三关切换 ----
        tabBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(Palette.SURFACE, 17, 1, Palette.STROKE)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        exercise.stages.forEachIndexed { i, stage ->
            val tab = TextView(this).apply {
                text = getString(stage.tabRes)
                gravity = Gravity.CENTER
                textSize = 13f
                setTypeface(boldTypeface())
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
                isClickable = true
                setOnClickListener { onTabClick(i) }
            }
            tabViews.add(tab)
            tabBox.addView(tab)
        }
        content.addView(tabBox)

        // ---- 大计数 + 当前动作提示 ----
        val scoreRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        val countRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        countNumber = TextView(this).apply {
            text = "000"
            setTextColor(Palette.TEXT)
            textSize = 40f
            setTypeface(boldTypeface())
            includeFontPadding = false
        }
        countRow.addView(countNumber)
        countRow.addView(TextView(this).apply {
            text = " /100"
            setTextColor(Palette.TEXT_MUTED)
            textSize = 15f
            setTypeface(boldTypeface())
            setPadding(dp(4), dp(4), 0, 0)
        })
        scoreRow.addView(countRow)
        promptChip = TextView(this).apply {
            text = getString(R.string.prompt_ready)
            textSize = 14f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            minWidth = dp(112)
            setPadding(dp(12), dp(9), dp(12), dp(9))
        }
        scoreRow.addView(promptChip)
        content.addView(scoreRow)

        // ---- 主视觉：坐姿教练 + 节拍动画 ----
        heroBox = FrameLayout(this)
        view = TrainingView(this)
        heroBox.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        pauseBadge = TextView(this).apply {
            text = getString(R.string.paused_badge)
            gravity = Gravity.CENTER
            setTextColor(Palette.TEXT)
            textSize = 14f
            setTypeface(boldTypeface())
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            background = roundBg(withAlpha(Palette.INK, 205), 18, 1, Palette.STROKE)
            visibility = View.GONE
        }
        heroBox.addView(pauseBadge, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))
        countdownOverlay = FrameLayout(this).apply { visibility = View.GONE }
        countdownText = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 84f
            setTypeface(boldTypeface())
            includeFontPadding = false
            layoutParams = FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER)
        }
        countdownOverlay.addView(countdownText)
        heroBox.addView(countdownOverlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        content.addView(heroBox, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ).apply { topMargin = dp(2) })

        // ---- 左右脚拍点 ----
        val padRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }
        leftBtn = buildLrPad(getString(R.string.left_btn))
        rightBtn = buildLrPad(getString(R.string.right_btn))
        leftBtn.layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(8) }
        rightBtn.layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { leftMargin = dp(8) }
        padRow.addView(leftBtn)
        padRow.addView(rightBtn)
        content.addView(padRow)

        tipLabel = TextView(this).apply {
            gravity = Gravity.CENTER
            text = if (exercise.kind == ActionKind.DORSIFLEX) getString(R.string.dorsiflex_tip)
            else getString(R.string.plantarflex_tip)
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        content.addView(tipLabel)

        // ---- 底部主控 ----
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        mainButton = TextView(this).apply {
            text = getString(R.string.start)
            gravity = Gravity.CENTER
            setTextColor(Palette.INK)
            textSize = 17f
            setTypeface(boldTypeface())
            layoutParams = LinearLayout.LayoutParams(0, dp(50), 1f)
            isClickable = true
            setOnClickListener { onMainClick() }
        }
        finishButton = TextView(this).apply {
            text = getString(R.string.finish)
            gravity = Gravity.CENTER
            setTextColor(Palette.TEXT_SUB)
            textSize = 14f
            setTypeface(boldTypeface())
            background = ripple(roundBg(Palette.SURFACE, 20, 1, Palette.STROKE), 20)
            setPadding(dp(18), 0, dp(18), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(50)
            ).apply { leftMargin = dp(12) }
            isClickable = true
            setOnClickListener { handleExitClick() }
        }
        controls.addView(mainButton)
        controls.addView(finishButton)
        content.addView(controls)

        setContentView(rootBox)
    }

    // ---------- 左右脚拍点胶囊 ----------
    private fun buildLrPad(text: String): TextView = TextView(this).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 14f
        setTypeface(boldTypeface())
        isClickable = false
    }

    private fun lrGradient(color: Int): GradientDrawable =
        gradientBg(
            intArrayOf(color, mixColors(color, Color.WHITE, 0.28f)),
            16, GradientDrawable.Orientation.LEFT_RIGHT
        )

    private fun lrIdle(color: Int): GradientDrawable =
        roundBg(Palette.SURFACE, 16, 1, withAlpha(color, 120))

    // ---------- 关卡切换 ----------
    private fun onTabClick(index: Int) {
        if (state == State.FINISHED) return
        if (index == currentStage && state == State.IDLE) return
        selectStage(index, keepCount = false)
    }

    private fun stageBaseCount(index: Int): Int = exercise.stages.take(index).sumOf { it.sides.size }

    private fun selectStage(index: Int, keepCount: Boolean) {
        countHandler.removeCallbacks(countTask)
        countdownOverlay.visibility = View.GONE
        pauseBadge.visibility = View.GONE
        currentStage = index
        val stage = exercise.stages[index]
        val plan = ExerciseRepository.buildStagePlan(exercise, index)
        metro.setPlan(plan)
        sound.stopMusic()
        view.stop()
        view.bind(plan, exercise.kind, stage.accent)

        if (!keepCount) {
            totalDone = stageBaseCount(index)
            melodyStep = 0
        }

        subLabel.text = exercise.muscle.replace("目标：", "") +
            " · 第 " + (index + 1) + " / " + exercise.stages.size + " 关"
        bpmChip.text = stage.bpm.toString() + " BPM"
        bpmChip.setTextColor(stage.accent)
        bpmChip.background = roundBg(withAlpha(stage.accent, 26), 12, 1, withAlpha(stage.accent, 90))
        heroBox.background = gradientBg(
            intArrayOf(mixColors(Palette.SURFACE, stage.accent, 0.10f), Palette.SURFACE),
            28, GradientDrawable.Orientation.TOP_BOTTOM, 1, withAlpha(stage.accent, 45)
        )
        progressFill.background = gradientBg(
            intArrayOf(mixColors(stage.accent, Color.WHITE, 0.2f), stage.accent),
            3, GradientDrawable.Orientation.LEFT_RIGHT
        )
        mainButton.background = ripple(
            gradientBg(
                intArrayOf(stage.accent, mixColors(stage.accent, Color.WHITE, 0.28f)),
                20, GradientDrawable.Orientation.LEFT_RIGHT
            ), 20, withAlpha(Palette.INK, 40)
        )

        updateTabs()
        resetPrompt()
        updateLrButtons(null)
        state = State.IDLE
        mainButton.text = getString(R.string.start)
        mainButton.alpha = 1f
        updateCount()
    }

    private fun updateTabs() {
        val accent = exercise.stages[currentStage].accent
        tabViews.forEachIndexed { i, t ->
            if (i == currentStage) {
                t.background = gradientBg(
                    intArrayOf(accent, mixColors(accent, Color.WHITE, 0.25f)), 13
                )
                t.setTextColor(Palette.INK)
            } else {
                t.background = null
                t.setTextColor(Palette.TEXT_SUB)
            }
        }
    }

    // ---------- 主按钮流程 ----------
    private fun onMainClick() {
        when (state) {
            State.IDLE -> startCountdown()
            State.COUNTDOWN -> Unit
            State.RUNNING -> performPause()
            State.PAUSED -> performResume()
            State.FINISHED -> Unit
        }
    }

    private fun startCountdown() {
        state = State.COUNTDOWN
        mainButton.text = getString(R.string.preparing)
        mainButton.alpha = 0.72f
        countLeft = 3
        countHandler.removeCallbacks(countTask)
        countHandler.post(countTask)
    }

    private fun showCountdownTick(n: Int) {
        val accent = exercise.stages[currentStage].accent
        countdownText.text = n.toString()
        countdownText.setTextColor(accent)
        countdownText.background = roundBg(withAlpha(Palette.SURFACE, 242), 100, 3, withAlpha(accent, 200))
        countdownOverlay.visibility = View.VISIBLE
        countdownText.animate().cancel()
        countdownText.scaleX = 0.72f
        countdownText.scaleY = 0.72f
        countdownText.alpha = 0.25f
        countdownText.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).start()
    }

    private fun beginRun() {
        countdownOverlay.visibility = View.GONE
        pauseBadge.visibility = View.GONE
        sound.playMusic(currentStage)
        metro.start()
        view.start()
        state = State.RUNNING
        mainButton.text = getString(R.string.pause)
        mainButton.alpha = 1f
        refreshBanner()
    }

    private fun performPause() {
        metro.pause()
        sound.pauseMusic()
        view.stop()
        state = State.PAUSED
        mainButton.text = getString(R.string.resume)
        mainButton.alpha = 1f
        pauseBadge.visibility = View.VISIBLE
        refreshBanner()
    }

    private fun performResume() {
        metro.resume()
        sound.resumeMusic()
        view.start()
        state = State.RUNNING
        mainButton.text = getString(R.string.pause)
        pauseBadge.visibility = View.GONE
        refreshBanner()
    }

    // ---------- 退出确认 ----------
    private fun handleExitClick() {
        if (state == State.RUNNING || state == State.PAUSED || state == State.COUNTDOWN) {
            if (state == State.RUNNING) performPause()
            if (state == State.COUNTDOWN) {
                countHandler.removeCallbacks(countTask)
                countdownOverlay.visibility = View.GONE
                state = State.IDLE
                mainButton.text = getString(R.string.start)
                mainButton.alpha = 1f
            }
            showExitConfirm()
        } else {
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        handleExitClick()
    }

    override fun onPause() {
        super.onPause()
        if (state == State.RUNNING) performPause()
    }

    // ---------- 计数 / 提示 ----------
    private fun updateCount() {
        countNumber.text = String.format(Locale.US, "%03d", totalDone)
        progressRatio = (totalDone.toFloat() / ExerciseRepository.TOTAL_COUNT).coerceIn(0f, 1f)
        progressPct.text = (progressRatio * 100).roundToInt().toString() + "%"
        setProgressWidth(progressWrap.width)
        refreshBanner()
    }

    private fun setProgressWidth(barW: Int) {
        if (barW <= 0) return
        val lp = progressFill.layoutParams
        val target = (barW * progressRatio).roundToInt().coerceIn(0, barW)
        if (lp.width != target) {
            lp.width = target
            progressFill.layoutParams = lp
        }
    }

    private fun refreshBanner() {
        val sprint = currentStage == 2 && totalDone >= 90 &&
            (state == State.RUNNING || state == State.PAUSED)
        if (sprint) {
            tipLabel.text = getString(R.string.sprint_banner)
            tipLabel.setTextColor(Palette.STAGE_SPRINT)
            tipLabel.setTypeface(boldTypeface())
        } else {
            tipLabel.text = if (exercise.kind == ActionKind.DORSIFLEX) getString(R.string.dorsiflex_tip)
            else getString(R.string.plantarflex_tip)
            tipLabel.setTextColor(Palette.TEXT_MUTED)
            tipLabel.setTypeface(null)
        }
    }

    private fun resetPrompt() {
        val accent = exercise.stages[currentStage].accent
        promptChip.text = getString(exercise.stages[currentStage].descRes)
        promptChip.setTextColor(accent)
        promptChip.background = roundBg(withAlpha(accent, 22), 14, 1, withAlpha(accent, 90))
    }

    private fun updatePrompt(beat: TimedBeat) {
        val sideText = when (beat.side) {
            Side.LEFT -> "左脚"
            Side.RIGHT -> "右脚"
            Side.BOTH -> "双脚"
        }
        val phaseText = when (exercise.kind) {
            ActionKind.DORSIFLEX -> if (beat.phase == Phase.RAISE) "勾起" else "放回"
            ActionKind.PLANTARFLEX -> if (beat.phase == Phase.RAISE) "抬起" else "落下"
        }
        val color = when (beat.side) {
            Side.LEFT -> Palette.LEFT
            Side.RIGHT -> Palette.RIGHT
            Side.BOTH -> exercise.stages[currentStage].accent
        }
        promptChip.text = sideText + " · " + phaseText
        promptChip.setTextColor(color)
        promptChip.background = roundBg(withAlpha(color, 26), 14, 1, withAlpha(color, 120))
    }

    private fun updateLrButtons(side: Side?) {
        val leftOn = side == Side.LEFT || side == Side.BOTH
        val rightOn = side == Side.RIGHT || side == Side.BOTH
        leftBtn.background = if (leftOn) leftOnBg else leftOffBg
        rightBtn.background = if (rightOn) rightOnBg else rightOffBg
        leftBtn.setTextColor(if (leftOn) Palette.INK else Palette.LEFT)
        rightBtn.setTextColor(if (rightOn) Palette.INK else Palette.RIGHT)
    }

    // ---------- 关卡 / 全套完成 ----------
    private fun onStageFinish() {
        if (currentStage < exercise.stages.size - 1) {
            selectStage(currentStage + 1, keepCount = true)
            beginRun()
        } else {
            onTrainingFinish()
        }
    }

    private fun onTrainingFinish() {
        view.stop()
        sound.stopMusic()
        buzz.cancel()
        countHandler.removeCallbacks(countTask)
        state = State.FINISHED
        mainButton.text = getString(R.string.finished)
        mainButton.alpha = 0.55f
        refreshBanner()
        updateLrButtons(null)
        promptChip.text = getString(R.string.prompt_done)
        promptChip.setTextColor(Palette.LIME)
        promptChip.background = roundBg(withAlpha(Palette.LIME, 26), 14, 1, withAlpha(Palette.LIME, 110))

        val prefs = getSharedPreferences("desk_pref", MODE_PRIVATE)
        val todayKey = "today_" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val todayCount = prefs.getInt(todayKey, 0) + 1
        val totalCount = prefs.getInt("total_count", 0) + 1
        prefs.edit().putInt(todayKey, todayCount).putInt("total_count", totalCount).apply()
        showFinishOverlay(todayCount, totalCount)
    }

    // ---------- 完成弹层 ----------
    private fun showFinishOverlay(todayCount: Int, totalCount: Int) {
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(withAlpha(Palette.INK, 222))
            isClickable = true
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = gradientBg(
                intArrayOf(mixColors(Palette.SURFACE_HI, Palette.LIME, 0.08f), Palette.SURFACE),
                28, GradientDrawable.Orientation.TOP_BOTTOM, 1, withAlpha(Palette.LIME, 80)
            )
            setPadding(dp(22), dp(26), dp(22), dp(22))
        }
        card.addView(TextView(this).apply {
            text = "✓"
            setTextColor(Palette.LIME)
            textSize = 34f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = roundBg(withAlpha(Palette.LIME, 26), 100, 2, withAlpha(Palette.LIME, 150))
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72))
        })
        card.addView(TextView(this).apply {
            text = getString(R.string.finish_title)
            setTextColor(Palette.TEXT)
            textSize = 24f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        })
        card.addView(TextView(this).apply {
            text = getString(R.string.finish_msg)
            setTextColor(Palette.TEXT_SUB)
            textSize = 13f
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        })

        val statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }
        statsRow.addView(finishStat(getString(R.string.stat_today), todayCount.toString(),
            getString(R.string.unit_ci), Palette.LIME))
        statsRow.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        statsRow.addView(finishStat(getString(R.string.stat_total), totalCount.toString(),
            getString(R.string.unit_ci), Palette.TEXT))
        card.addView(statsRow)

        card.addView(TextView(this).apply {
            text = getString(R.string.back_home)
            gravity = Gravity.CENTER
            setTextColor(Palette.INK)
            textSize = 16f
            setTypeface(boldTypeface())
            background = ripple(
                gradientBg(
                    intArrayOf(Palette.LIME, mixColors(Palette.LIME, Color.WHITE, 0.28f)), 18
                ), 18, withAlpha(Palette.INK, 40)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
            ).apply { topMargin = dp(20) }
            isClickable = true
            setOnClickListener {
                overlay.animate().cancel()
                rootBox.removeView(overlay)
                finish()
            }
        })
        card.addView(TextView(this).apply {
            text = getString(R.string.again)
            gravity = Gravity.CENTER
            setTextColor(Palette.TEXT)
            textSize = 14f
            setTypeface(boldTypeface())
            background = ripple(roundBg(Palette.SURFACE_HI, 18, 1, Palette.STROKE), 18)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
            ).apply { topMargin = dp(10) }
            isClickable = true
            setOnClickListener {
                overlay.animate().cancel()
                rootBox.removeView(overlay)
                totalDone = 0
                selectStage(0, keepCount = false)
            }
        })

        overlay.addView(card, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ).apply {
            leftMargin = dp(26)
            rightMargin = dp(26)
        })
        rootBox.addView(overlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        overlay.alpha = 0f
        overlay.animate().alpha(1f).setDuration(220).start()
    }

    private fun finishStat(label: String, value: String, unit: String, color: Int): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundBg(Palette.SURFACE_HI, 16, 1, Palette.STROKE)
            setPadding(dp(10), dp(11), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val valueRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        valueRow.addView(TextView(this).apply {
            text = value
            setTextColor(color)
            textSize = 22f
            setTypeface(boldTypeface())
            includeFontPadding = false
        })
        valueRow.addView(TextView(this).apply {
            text = " " + unit
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            setPadding(0, dp(4), 0, 0)
        })
        box.addView(valueRow)
        box.addView(TextView(this).apply {
            text = label
            setTextColor(Palette.TEXT_MUTED)
            textSize = 11f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        })
        return box
    }

    // ---------- 退出确认弹层 ----------
    private fun showExitConfirm() {
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(withAlpha(Palette.INK, 215))
            isClickable = true
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = gradientBg(
                intArrayOf(Palette.SURFACE_HI, Palette.SURFACE),
                26, GradientDrawable.Orientation.TOP_BOTTOM, 1, Palette.STROKE
            )
            setPadding(dp(22), dp(22), dp(22), dp(20))
        }
        card.addView(TextView(this).apply {
            text = getString(R.string.exit_title)
            setTextColor(Palette.TEXT)
            textSize = 19f
            setTypeface(boldTypeface())
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = getString(R.string.exit_msg)
            setTextColor(Palette.TEXT_SUB)
            textSize = 13f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        })
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }
        row.addView(TextView(this).apply {
            text = getString(R.string.keep_training)
            gravity = Gravity.CENTER
            setTextColor(Palette.INK)
            textSize = 15f
            setTypeface(boldTypeface())
            background = ripple(
                gradientBg(
                    intArrayOf(Palette.LIME, mixColors(Palette.LIME, Color.WHITE, 0.28f)), 17
                ), 17, withAlpha(Palette.INK, 40)
            )
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            isClickable = true
            setOnClickListener { rootBox.removeView(overlay) }
        })
        row.addView(TextView(this).apply {
            text = getString(R.string.quit)
            gravity = Gravity.CENTER
            setTextColor(Palette.TEXT_SUB)
            textSize = 15f
            setTypeface(boldTypeface())
            background = ripple(roundBg(Palette.SURFACE, 17, 1, Palette.STROKE), 17)
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(10) }
            isClickable = true
            setOnClickListener {
                rootBox.removeView(overlay)
                finish()
            }
        })
        card.addView(row)

        overlay.addView(card, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ).apply {
            leftMargin = dp(26)
            rightMargin = dp(26)
        })
        rootBox.addView(overlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
    }

    override fun onDestroy() {
        super.onDestroy()
        metro.stop()
        view.stop()
        buzz.cancel()
        countHandler.removeCallbacks(countTask)
        sound.release()
    }
}
