package com.example.deskminute.data

/** 颈部运动三步：乌龟伸脖（45° 侧身展示）/ 新疆横脖子舞 / 米字拉伸 */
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
    const val NECK_STAR = 2

    /** 米字拉伸的 8 个方向：上、右上、右、右下、下、左下、左、左上 */
    val STAR_DX = floatArrayOf(0f, 0.72f, 1f, 0.72f, 0f, -0.72f, -1f, -0.72f)
    val STAR_DY = floatArrayOf(-1f, -0.72f, 0f, 0.72f, 1f, 0.72f, 0f, -0.72f)
    val STAR_LABELS = arrayOf("向上", "右上", "向右", "右下", "向下", "左下", "向左", "左上")

    val COLOR_FORWARD = 0xFFFFC247.toInt()
    val COLOR_SIDE = 0xFFFF8A3D.toInt()
    val COLOR_STAR = 0xFF2EE6E6.toInt()

    val stages: List<NeckStage> = listOf(
        NeckStage(
            tab = "01 乌龟伸脖",
            title = "第1步 · 乌龟伸脖",
            desc = "伸脖子 → 收回",
            tip = "下巴向前探出去像乌龟伸脖子，再收回来 · 跟着快节奏",
            bpm = 120,
            actions = 24,
            accent = COLOR_FORWARD
        ),
        NeckStage(
            tab = "02 横脖子舞",
            title = "第2步 · 新疆横脖子舞",
            desc = "向左横 → 向右横",
            tip = "肩膀放平不动，头水平左右平移，像新疆舞那样横着动脖子 · 跟鼓点",
            bpm = 132,
            actions = 32,
            accent = COLOR_SIDE
        ),
        NeckStage(
            tab = "03 米字拉伸",
            title = "第3步 · 米字拉伸",
            desc = "八个方向拉伸颈部",
            tip = "头依次向上、右上、右、右下、下、左下、左、左上轻轻拉伸，像写「米」字 · 放松肩颈",
            bpm = 96,
            actions = 24,
            accent = COLOR_STAR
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
