package com.example.deskminute.data

/** 颈部运动三步：乌龟伸脖 / 左右歪头 / 绕颈画圆 */
data class NeckStage(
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

object NeckRepository {

    const val NECK_FORWARD = 0
    const val NECK_SIDE = 1
    const val NECK_ROLL = 2

    /** 绕颈画圆：顺时针 10 圈后逆时针 10 圈 */
    const val ROLL_TURNS = 10

    val COLOR_FORWARD = 0xFFFFC247.toInt()
    val COLOR_SIDE = 0xFF2EE6E6.toInt()
    val COLOR_ROLL = 0xFFFF8A3D.toInt()

    val stages: List<NeckStage> = listOf(
        NeckStage(
            tab = "01 乌龟伸脖",
            title = "第1步 · 乌龟伸脖",
            desc = "伸脖子 → 收回",
            tip = "下巴向前探出去像乌龟伸脖子，再慢慢收回来 · 跟着节拍",
            bpm = 104,
            actions = 24,
            accent = COLOR_FORWARD
        ),
        NeckStage(
            tab = "02 左右歪头",
            title = "第2步 · 左右侧倾",
            desc = "向左歪头 → 向右歪头",
            tip = "耳朵去找肩膀，向左歪完直接换右侧，肩膀保持放平 · 加快节奏",
            bpm = 124,
            actions = 32,
            accent = COLOR_SIDE
        ),
        NeckStage(
            tab = "03 绕颈画圆",
            title = "第3步 · 绕颈画圆",
            desc = "头绕脖子转圈",
            tip = "头带着脖子画最大的圆，顺时针 10 圈后逆时针 10 圈 · 慢慢来",
            bpm = 84,
            actions = 20,
            accent = COLOR_ROLL
        )
    )

    val TOTAL_COUNT: Int = stages.sumOf { it.actions }

    fun baseCount(stageIndex: Int): Int = stages.take(stageIndex).sumOf { it.actions }

    fun bpms(): IntArray = IntArray(stages.size) { stages[it].bpm }

    fun actionCounts(): IntArray = IntArray(stages.size) { stages[it].actions }

    /**
     * 生成某一阶段的拍点表：每个动作 RAISE 在 300 + k*2*beatMs，LOWER 在 RAISE + beatMs；
     * 与 SoundManager 合成的颈部 BGM 时间轴一致。
     */
    fun plan(stageIndex: Int): List<TimedBeat> {
        val st = stages[stageIndex]
        val beatMs = 60000.0 / st.bpm
        val out = ArrayList<TimedBeat>(st.actions * 2)
        for (k in 0 until st.actions) {
            val side = if (stageIndex == NECK_SIDE) {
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
