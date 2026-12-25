package com.example.deskminute.data

/** 瘦脸三步：鼓腮吸脸 / 舌头左右交替顶 / 舌头在口腔转圈 */
data class FaceStage(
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

object FaceRepository {

    const val PUFF = 0
    const val TONGUE_SIDE = 1
    const val TONGUE_CIRCLE = 2

    /** 舌头转圈：一圈拆成 8 个 45° 步进 */
    const val CIRCLE_STEPS = 8

    val COLOR_PUFF = 0xFFFF8A3D.toInt()
    val COLOR_TONGUE = 0xFF2EE6E6.toInt()
    val COLOR_CIRCLE = 0xFFC9FF3D.toInt()

    /** 鼓腮吸脸 30 次 + 舌头左右顶 40 次 + 舌头转圈 30 步（1.2 秒/圈，约 17 圈）≈ 1 分半 */
    val stages: List<FaceStage> = listOf(
        FaceStage(
            tab = "01 鼓腮吸脸",
            title = "第1步 · 鼓腮吸脸",
            desc = "鼓腮 → 吸脸嘟嘴",
            tip = "腮帮用力鼓起来，再把脸颊吸进去嘟嘴 · 跟着节拍",
            bpm = 104,
            actions = 30,
            accent = COLOR_PUFF
        ),
        FaceStage(
            tab = "02 舌头交替",
            title = "第2步 · 舌头交替伸展",
            desc = "舌头左右交替顶腮",
            tip = "舌头左顶完直接换右顶、不用收回，外面看鼓包来回跑 · 加快节奏",
            bpm = 132,
            actions = 40,
            accent = COLOR_TONGUE
        ),
        FaceStage(
            tab = "03 舌头转圈",
            title = "第3步 · 舌头转圈伸展",
            desc = "舌头转圈 · 1.2 秒/圈",
            tip = "舌头贴着口腔内壁画圆，1.2 秒转一圈、全程约 17 圈 · 跟着节拍",
            bpm = 168,
            actions = 30,
            accent = COLOR_CIRCLE
        )
    )

    val TOTAL_COUNT: Int = stages.sumOf { it.actions }

    fun baseCount(stageIndex: Int): Int = stages.take(stageIndex).sumOf { it.actions }

    fun bpms(): IntArray = IntArray(stages.size) { stages[it].bpm }

    fun actionCounts(): IntArray = IntArray(stages.size) { stages[it].actions }

    /**
     * 生成某一阶段的拍点表：每个动作 RAISE 在 300 + k*2*beatMs，LOWER 在 RAISE + beatMs；
     * 与 SoundManager 合成面部 BGM 的时间轴一致。
     */
    fun plan(stageIndex: Int): List<TimedBeat> {
        val st = stages[stageIndex]
        val beatMs = 60000.0 / st.bpm
        val out = ArrayList<TimedBeat>(st.actions * 2)
        for (k in 0 until st.actions) {
            val side = if (stageIndex == TONGUE_SIDE) {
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
