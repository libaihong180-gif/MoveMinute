package com.example.deskminute.data

/**
 * 瘦肚子（吸肚子卡点）：无关卡，单曲 128 BPM 连续跟练 64 次（约 1 分钟）。
 * 每个动作 = 吸肚子（RAISE 一拍）+ 放松（LOWER 一拍）。
 */
object BellyRepository {

    const val BPM = 128
    const val ACTIONS = 64
    const val TOTAL_COUNT = ACTIONS

    /** 主题色：高能玫红，与颈部琥珀 / 眼部青 / 瘦脸青柠区分 */
    val COLOR = 0xFFFF5C8A.toInt()

    const val TITLE = "瘦肚子"
    const val DESC = "吸肚子 → 放松"
    const val TIP = "呼气把肚子用力吸向脊柱、保持一下再放松，跟着卡点节奏收紧核心"

    /**
     * 单曲拍点表：每个动作 RAISE 在 300 + k*2*beatMs，LOWER 在 RAISE + beatMs；
     * 与 SoundManager 合成的瘦肚子卡点 BGM 时间轴一致。
     */
    fun plan(): List<TimedBeat> {
        val beatMs = 60000.0 / BPM
        val out = ArrayList<TimedBeat>(ACTIONS * 2)
        for (k in 0 until ACTIONS) {
            val raiseAt = (300.0 + k * 2.0 * beatMs).toLong()
            out.add(TimedBeat(0, k, Side.BOTH, Phase.RAISE, raiseAt, ACTIONS))
            out.add(TimedBeat(0, k, Side.BOTH, Phase.LOWER, raiseAt + beatMs.toLong(), ACTIONS))
        }
        return out
    }
}
