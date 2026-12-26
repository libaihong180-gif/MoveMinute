package com.example.deskminute.data

/** 转眼球三步：上下扫视 / 左右扫视 / 环绕转眼 */
data class EyeStage(
    /** 标签页文字 */
    val tab: String,
    /** 标题 */
    val title: String,
    /** 阶段说明（提示条） */
    val desc: String,
    /** 动作要领 */
    val tip: String,
    val bpm: Int,
    /** 本步动作数（每个动作 = RAISE 一拍 + LOWER 一拍） */
    val actions: Int,
    /** 主题色 */
    val accent: Int
)

object EyeRepository {

    const val VERTICAL = 0
    const val HORIZONTAL = 1
    const val ROLL = 2

    /** 环绕转眼：正向 20 圈后反向 20 圈 */
    const val ROLL_TURNS = 20

    val COLOR_VERTICAL = 0xFF2EE6E6.toInt()
    val COLOR_HORIZONTAL = 0xFFC9FF3D.toInt()
    val COLOR_ROLL = 0xFFFF8A3D.toInt()

    val stages: List<EyeStage> = listOf(
        EyeStage(
            tab = "01 上下扫视",
            title = "第1步 · 上下转眼",
            desc = "向上看 → 向下看",
            tip = "眼球向上看到顶，再向下看到底，头保持不动 · 跟着节拍",
            bpm = 112,
            actions = 24,
            accent = COLOR_VERTICAL
        ),
        EyeStage(
            tab = "02 左右扫视",
            title = "第2步 · 左右转眼",
            desc = "向左看 → 向右看",
            tip = "眼球向左看到边再直接转到右边，头别跟着晃 · 加快节奏",
            bpm = 132,
            actions = 32,
            accent = COLOR_HORIZONTAL
        ),
        EyeStage(
            tab = "03 环绕转眼",
            title = "第3步 · 环绕转眼",
            desc = "眼球绕圈转动",
            tip = "眼球用最大幅度画圆，顺时针转 20 圈后逆时针再转 20 圈 · 跟着节拍",
            bpm = 96,
            actions = 40,
            accent = COLOR_ROLL
        )
    )

    val TOTAL_COUNT: Int = stages.sumOf { it.actions }

    fun baseCount(stageIndex: Int): Int = stages.take(stageIndex).sumOf { it.actions }

    fun bpms(): IntArray = IntArray(stages.size) { stages[it].bpm }

    fun actionCounts(): IntArray = IntArray(stages.size) { stages[it].actions }

    /**
     * 生成某一阶段的拍点表：每个动作 RAISE 在 300 + k*2*beatMs，LOWER 在 RAISE + beatMs；
     * 与 SoundManager 合成的眼球 BGM 时间轴一致。
     */
    fun plan(stageIndex: Int): List<TimedBeat> {
        val st = stages[stageIndex]
        val beatMs = 60000.0 / st.bpm
        val out = ArrayList<TimedBeat>(st.actions * 2)
        for (k in 0 until st.actions) {
            val side = if (stageIndex == HORIZONTAL) {
                if (k % 2 == 0) Side.LEFT else Side.RIGHT
            } else {
                Side.BOTH
            }
            val raiseAt = (300.0 + k * 2.0 * beatMs).toLong()
            out.add(TimedBeat(stageIndex, k, side, Phase.RAISE, raiseAt, st.actions))
            out.add(TimedBeat(stageIndex, k, side, Phase.LOWER, raiseAt + beatMs.toLong(), st.actions))
        }
        return out
    }
}
