package com.example.deskminute.data

import com.example.deskminute.R

/** 脚别：左脚 / 右脚 / 双脚 */
enum class Side { LEFT, RIGHT, BOTH }

/** 动作相位：起（勾起 / 抬起）/ 落（放回） */
enum class Phase { RAISE, LOWER }

/** 动作类型：勾脚尖（抬前脚）/ 抬脚跟（抬后脚） */
enum class ActionKind { DORSIFLEX, PLANTARFLEX }

data class Stage(
    val tabRes: Int,
    val titleRes: Int,
    val descRes: Int,
    val bpm: Int,
    /** 关卡主题色（ARGB） */
    val accent: Int,
    /** 每个动作由哪只脚完成；动作内部再分 RAISE / LOWER 两拍 */
    val sides: List<Side>
)

data class Exercise(
    val id: String,
    val title: String,
    val muscle: String,
    val benefit: String,
    val kind: ActionKind,
    val stages: List<Stage>
)

/** 已经排好时间戳的一拍事件，动画 / 音效 / 震动都由它统一驱动，保证三者严格同步 */
data class TimedBeat(
    val stageIndex: Int,
    val actionIndex: Int,
    val side: Side,
    val phase: Phase,
    val atMs: Long,
    val actionTotal: Int
)

object ExerciseRepository {

    const val DORSIFLEX = "dorsiflex"
    const val PLANTARFLEX = "plantarflex"

    /** 全套目标动作次数（对齐视频 100 次） */
    const val TOTAL_COUNT = 100

    const val SYNC_COLOR = 0xFFC9FF3D.toInt()
    const val ALT_COLOR = 0xFF38D9F5.toInt()
    const val SPRINT_COLOR = 0xFFFF9A3D.toInt()
    const val LEFT_COLOR = 0xFF2EE6E6.toInt()
    const val RIGHT_COLOR = 0xFFFF8A3D.toInt()

    private const val N_SYNC = 34
    private const val N_ALT = 33
    private const val N_SPRINT = 33

    private fun sidesBase(n: Int): List<Side> = List(n) { Side.BOTH }

    /** 左右严格交替；动作数为奇数时最后一拍用双脚平衡收尾，保证左右次数一致 */
    private fun sidesAlt(n: Int): List<Side> = List(n) {
        when {
            it == n - 1 && n % 2 == 1 -> Side.BOTH
            it % 2 == 0 -> Side.LEFT
            else -> Side.RIGHT
        }
    }

    /** 冲刺关：左 → 右 → 双脚 循环，33 次正好 11 左 + 11 右 + 11 双，完全均衡 */
    private fun sidesBalancedSprint(n: Int): List<Side> {
        val pattern = listOf(Side.LEFT, Side.RIGHT, Side.BOTH)
        return List(n) { pattern[it % pattern.size] }
    }

    fun all(): List<Exercise> = listOf(
        Exercise(
            id = DORSIFLEX,
            title = "勾脚尖 · 抬前脚",
            muscle = "目标：胫骨前肌",
            benefit = "脚跟贴地、脚尖上勾，促进下肢回流，缓解小腿紧绷，餐后稳糖",
            kind = ActionKind.DORSIFLEX,
            stages = listOf(
                Stage(R.string.tab_sync, R.string.stage1_title, R.string.desc_sync, 100, SYNC_COLOR, sidesBase(N_SYNC)),
                Stage(R.string.tab_alt, R.string.stage2_title, R.string.desc_alt, 130, ALT_COLOR, sidesAlt(N_ALT)),
                Stage(R.string.tab_sprint, R.string.stage3_title, R.string.desc_sprint, 150, SPRINT_COLOR, sidesBalancedSprint(N_SPRINT))
            )
        ),
        Exercise(
            id = PLANTARFLEX,
            title = "抬脚跟 · 抬后脚",
            muscle = "目标：比目鱼肌",
            benefit = "前掌贴地、脚跟提起，收缩比目鱼肌，消水肿、塑线条、提神",
            kind = ActionKind.PLANTARFLEX,
            stages = listOf(
                Stage(R.string.tab_sync, R.string.stage1_title, R.string.desc_sync, 100, SYNC_COLOR, sidesBase(N_SYNC)),
                Stage(R.string.tab_alt, R.string.stage2_title, R.string.desc_alt, 130, ALT_COLOR, sidesAlt(N_ALT)),
                Stage(R.string.tab_sprint, R.string.stage3_title, R.string.desc_sprint, 150, SPRINT_COLOR, sidesBalancedSprint(N_SPRINT))
            )
        )
    )

    fun byId(id: String): Exercise = all().first { it.id == id }

    /** 生成某一关的节拍计划（时间从 0 开始，含该关开场预备），全程匀速跟随节拍 */
    fun buildStagePlan(exercise: Exercise, stageIndex: Int): List<TimedBeat> {
        val stage = exercise.stages[stageIndex]
        val plan = ArrayList<TimedBeat>()
        val beatMs = 60_000L / stage.bpm
        val leadInMs = 300L
        var cursorMs = 0L
        val actionTotal = stage.sides.size

        stage.sides.forEachIndexed { actionIndex, side ->
            val raiseAt = leadInMs + cursorMs
            val lowerAt = raiseAt + beatMs
            plan.add(
                TimedBeat(stageIndex, actionIndex, side, Phase.RAISE, raiseAt, actionTotal)
            )
            plan.add(
                TimedBeat(stageIndex, actionIndex, side, Phase.LOWER, lowerAt, actionTotal)
            )
            cursorMs += beatMs * 2
        }
        return plan
    }

    fun stageDurationMs(exercise: Exercise, stageIndex: Int): Long =
        buildStagePlan(exercise, stageIndex).lastOrNull()?.atMs ?: 0L
}
