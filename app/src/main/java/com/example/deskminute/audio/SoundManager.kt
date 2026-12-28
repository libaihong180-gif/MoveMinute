package com.example.deskminute.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import com.example.deskminute.data.Side
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * 声音系统：
 * 1) 背景音乐：按关卡 BPM 后台合成完整电子流行单曲（底鼓 / 军鼓 / 踩镲 / 镲片 / 贝斯 / 合成器琶音 / 和弦 stab），
 *    第一拍与动作拍点同为开始后 300ms，之后逐拍严格对齐；AudioTrack 静态缓冲低延迟整段播放。
 * 2) 打击反馈：SoundPool 播放短促底鼓 / 琴音 / 踩镲 / 预备音，与落点亮棒同一时刻触发。
 */
class SoundManager(context: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(12)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var kick = 0
    private var hat = 0
    private var lead = 0
    private var count = 0
    private val dir: File = context.filesDir
    private val assets = context.assets

    /** C 大调五声音阶（半音偏移），循环弹出旋律，与 BGM 的 C/Am 和声兼容 */
    private val pentatonic = intArrayOf(0, 2, 4, 7, 9, 12, 14, 16)

    // ---------- 背景音乐缓冲 ----------
    private val sr = 44100
    private val leadInMs = 300
    private val cacheTag = "bgm_v2"
    /** 预生成噪声表，替代逐采样 Random，合成快很多 */
    private val noiseTable = FloatArray(1 shl 16) { Random.nextFloat() * 2f - 1f }

    private val tracks = arrayOfNulls<ShortArray>(3)
    private val trackLatches = Array(3) { CountDownLatch(1) }
    @Volatile
    private var started = false
    private var savedBpms = IntArray(0)
    private var savedCounts = IntArray(0)

    // ---------- 瘦脸操背景音乐（野蜂飞舞风） ----------
    private val faceCacheTag = "face_v1"
    private val faceTracks = arrayOfNulls<ShortArray>(3)
    private val faceLatches = Array(3) { CountDownLatch(1) }
    @Volatile
    private var faceStarted = false
    private var faceBpms = IntArray(0)
    private var faceCounts = IntArray(0)

    // ---------- 转眼球背景音乐（与瘦脸同一套合成器，独立缓存） ----------
    private val eyeCacheTag = "eye_v1"
    private val eyeTracks = arrayOfNulls<ShortArray>(3)
    private val eyeLatches = Array(3) { CountDownLatch(1) }
    @Volatile
    private var eyeStarted = false
    private var eyeBpms = IntArray(0)
    private var eyeCounts = IntArray(0)

    // ---------- 颈部运动背景音乐 ----------
    private val neckCacheTag = "neck_v2"
    private val neckTracks = arrayOfNulls<ShortArray>(3)
    private val neckLatches = Array(3) { CountDownLatch(1) }
    @Volatile
    private var neckStarted = false
    private var neckBpms = IntArray(0)
    private var neckCounts = IntArray(0)

    // ---------- 瘦肚子 BGM（单曲：热门卡点音乐剪辑版，内置 assets/belly_bgm.pcm） ----------
    private var bellyTrack: ShortArray? = null
    private val bellyLatch = CountDownLatch(1)
    @Volatile
    private var bellyStarted = false
    private var bellyBpm = 0
    private var bellyActions = 0

    private var musicTrack: AudioTrack? = null

    fun load() {
        kick = soundPool.load(writeWav("kick.wav", synthKick(130)), 1)
        hat = soundPool.load(writeWav("hat.wav", synthHat(55)), 1)
        lead = soundPool.load(writeWav("lead.wav", synthLead(120, 523.25)), 1)
        count = soundPool.load(writeWav("count.wav", synthLead(90, 880.0)), 1)
    }

    /** 后台按关卡 BPM / 动作数合成每关 BGM（优先读磁盘缓存），进入跟练时即可秒播 */
    fun prepareMusic(bpms: IntArray, counts: IntArray) {
        savedBpms = bpms.copyOf()
        savedCounts = counts.copyOf()
        if (started) return
        started = true
        Thread {
            try {
                for (i in savedBpms.indices) {
                    val data = loadOrRender(i, savedBpms[i], savedCounts[i])
                    tracks[i] = data
                    trackLatches[i].countDown()
                }
            } catch (_: Throwable) {
            } finally {
                for (l in trackLatches) l.countDown()
            }
        }.start()
    }

    /** 该关 BGM 是否仍在后台合成中（用于开场倒数时短暂等待，避免整关没有音乐） */
    fun musicPending(stageIndex: Int): Boolean =
        started && stageIndex in trackLatches.indices && trackLatches[stageIndex].count > 0L

    /** 从曲首开始播放某关 BGM；与 Metronome.start() 紧邻调用保证拍点对齐 */
    fun playMusic(stageIndex: Int) {
        stopMusic()
        val data = ensureTrack(stageIndex) ?: return
        playPcm(data)
    }

    private fun playPcm(data: ShortArray) {
        try {
            val at = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            at.write(data, 0, data.size)
            at.play()
            musicTrack = at
        } catch (_: Throwable) {
        }
    }

    // ---------- 瘦脸操 BGM ----------
    fun prepareFaceMusic(bpms: IntArray, counts: IntArray) {
        faceBpms = bpms.copyOf()
        faceCounts = counts.copyOf()
        if (faceStarted) return
        faceStarted = true
        Thread {
            try {
                for (i in faceBpms.indices) {
                    faceTracks[i] = loadOrRenderCached(faceCacheTag, i, faceBpms[i], faceCounts[i]) {
                        renderFaceTrack(faceBpms[i], faceCounts[i], i)
                    }
                    faceLatches[i].countDown()
                }
            } catch (_: Throwable) {
            } finally {
                for (l in faceLatches) l.countDown()
            }
        }.start()
    }

    fun faceMusicPending(stageIndex: Int): Boolean =
        faceStarted && stageIndex in faceLatches.indices && faceLatches[stageIndex].count > 0L

    fun playFaceMusic(stageIndex: Int) {
        stopMusic()
        val data = ensureFaceTrack(stageIndex) ?: return
        playPcm(data)
    }

    private fun ensureFaceTrack(stageIndex: Int): ShortArray? {
        if (stageIndex !in faceTracks.indices) return null
        val latch = faceLatches[stageIndex]
        if (latch.count > 0L) {
            try {
                latch.await(6000, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
            }
        }
        faceTracks[stageIndex]?.let { return it }
        val bpm = faceBpms.getOrNull(stageIndex) ?: return null
        val cnt = faceCounts.getOrNull(stageIndex) ?: return null
        return try {
            val data = loadOrRenderCached(faceCacheTag, stageIndex, bpm, cnt) {
                renderFaceTrack(bpm, cnt, stageIndex)
            }
            faceTracks[stageIndex] = data
            data
        } catch (_: Throwable) {
            null
        }
    }

    // ---------- 转眼球 BGM ----------
    fun prepareEyeMusic(bpms: IntArray, counts: IntArray) {
        eyeBpms = bpms.copyOf()
        eyeCounts = counts.copyOf()
        if (eyeStarted) return
        eyeStarted = true
        Thread {
            try {
                for (i in eyeBpms.indices) {
                    eyeTracks[i] = loadOrRenderCached(eyeCacheTag, i, eyeBpms[i], eyeCounts[i]) {
                        renderFaceTrack(eyeBpms[i], eyeCounts[i], i)
                    }
                    eyeLatches[i].countDown()
                }
            } catch (_: Throwable) {
            } finally {
                for (l in eyeLatches) l.countDown()
            }
        }.start()
    }

    fun eyeMusicPending(stageIndex: Int): Boolean =
        eyeStarted && stageIndex in eyeLatches.indices && eyeLatches[stageIndex].count > 0L

    fun playEyeMusic(stageIndex: Int) {
        stopMusic()
        val data = ensureEyeTrack(stageIndex) ?: return
        playPcm(data)
    }

    private fun ensureEyeTrack(stageIndex: Int): ShortArray? {
        if (stageIndex !in eyeTracks.indices) return null
        val latch = eyeLatches[stageIndex]
        if (latch.count > 0L) {
            try {
                latch.await(6000, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
            }
        }
        eyeTracks[stageIndex]?.let { return it }
        val bpm = eyeBpms.getOrNull(stageIndex) ?: return null
        val cnt = eyeCounts.getOrNull(stageIndex) ?: return null
        return try {
            val data = loadOrRenderCached(eyeCacheTag, stageIndex, bpm, cnt) {
                renderFaceTrack(bpm, cnt, stageIndex)
            }
            eyeTracks[stageIndex] = data
            data
        } catch (_: Throwable) {
            null
        }
    }

    // ---------- 颈部运动 BGM ----------
    fun prepareNeckMusic(bpms: IntArray, counts: IntArray) {
        neckBpms = bpms.copyOf()
        neckCounts = counts.copyOf()
        if (neckStarted) return
        neckStarted = true
        Thread {
            try {
                for (i in neckBpms.indices) {
                    neckTracks[i] = loadOrRenderCached(neckCacheTag, i, neckBpms[i], neckCounts[i]) {
                        renderNeckTrack(neckBpms[i], neckCounts[i], i)
                    }
                    neckLatches[i].countDown()
                }
            } catch (_: Throwable) {
            } finally {
                for (l in neckLatches) l.countDown()
            }
        }.start()
    }

    fun neckMusicPending(stageIndex: Int): Boolean =
        neckStarted && stageIndex in neckLatches.indices && neckLatches[stageIndex].count > 0L

    fun playNeckMusic(stageIndex: Int) {
        stopMusic()
        val data = ensureNeckTrack(stageIndex) ?: return
        playPcm(data)
    }

    private fun ensureNeckTrack(stageIndex: Int): ShortArray? {
        if (stageIndex !in neckTracks.indices) return null
        val latch = neckLatches[stageIndex]
        if (latch.count > 0L) {
            try {
                latch.await(6000, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
            }
        }
        neckTracks[stageIndex]?.let { return it }
        val bpm = neckBpms.getOrNull(stageIndex) ?: return null
        val cnt = neckCounts.getOrNull(stageIndex) ?: return null
        return try {
            val data = loadOrRenderCached(neckCacheTag, stageIndex, bpm, cnt) {
                renderNeckTrack(bpm, cnt, stageIndex)
            }
            neckTracks[stageIndex] = data
            data
        } catch (_: Throwable) {
            null
        }
    }

    // ---------- 瘦肚子 BGM（单曲） ----------
    fun prepareBellyMusic(bpm: Int, actions: Int) {
        bellyBpm = bpm
        bellyActions = actions
        if (bellyStarted) return
        bellyStarted = true
        Thread {
            try {
                bellyTrack = loadBellyPcm() ?: renderBellyTrack(bellyBpm, bellyActions)
            } catch (_: Throwable) {
            } finally {
                bellyLatch.countDown()
            }
        }.start()
    }

    fun bellyMusicPending(): Boolean = bellyStarted && bellyLatch.count > 0L

    fun playBellyMusic() {
        stopMusic()
        val data = ensureBellyTrack() ?: return
        playPcm(data)
    }

    private fun ensureBellyTrack(): ShortArray? {
        if (bellyLatch.count > 0L) {
            try {
                bellyLatch.await(6000, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
            }
        }
        bellyTrack?.let { return it }
        return try {
            val data = loadBellyPcm()
                ?: if (bellyBpm > 0 && bellyActions > 0) renderBellyTrack(bellyBpm, bellyActions) else null
            bellyTrack = data
            data
        } catch (_: Throwable) {
            null
        }
    }

    /** 读取内置剪辑版卡点音乐（44.1kHz 单声道 16bit PCM，已前置 300ms 静音对齐首拍） */
    private fun loadBellyPcm(): ShortArray? {
        return try {
            assets.open("belly_bgm.pcm").use { input ->
                val bytes = input.readBytes()
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                val out = ShortArray(bytes.size / 2)
                bb.asShortBuffer().get(out)
                out
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** 取某关 PCM：未就绪则等待后台合成；若合成未覆盖到该关则当场补合成 */
    private fun ensureTrack(stageIndex: Int): ShortArray? {
        if (stageIndex !in tracks.indices) return null
        val latch = trackLatches[stageIndex]
        if (latch.count > 0L) {
            try {
                latch.await(6000, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
            }
        }
        val cached = tracks[stageIndex]
        if (cached != null) return cached
        val bpm = savedBpms.getOrNull(stageIndex) ?: return null
        val cnt = savedCounts.getOrNull(stageIndex) ?: return null
        return try {
            val data = loadOrRender(stageIndex, bpm, cnt)
            tracks[stageIndex] = data
            data
        } catch (_: Throwable) {
            null
        }
    }

    // ---------- BGM 磁盘缓存 ----------
    private fun cacheFile(tag: String, stage: Int, bpm: Int, actions: Int): File =
        File(dir, "${tag}_s${stage}_${bpm}_${actions}.pcm")

    private fun expectedSamples(bpm: Int, actions: Int): Int {
        val beatMs = 60000.0 / bpm
        val totalMs = leadInMs + actions * 2 * beatMs + 480.0
        return (totalMs * sr / 1000.0).toInt()
    }

    private fun loadOrRender(stage: Int, bpm: Int, actions: Int): ShortArray =
        loadOrRenderCached(cacheTag, stage, bpm, actions) { renderTrack(bpm, actions, stage) }

    private fun loadOrRenderCached(
        tag: String,
        stage: Int,
        bpm: Int,
        actions: Int,
        render: () -> ShortArray
    ): ShortArray {
        val file = cacheFile(tag, stage, bpm, actions)
        val want = expectedSamples(bpm, actions)
        if (file.exists() && file.length() == (want * 2).toLong()) {
            try {
                val bytes = file.readBytes()
                val arr = ShortArray(want)
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(arr)
                return arr
            } catch (_: Throwable) {
            }
        }
        val data = render()
        try {
            val buf = ByteBuffer.allocate(data.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            buf.asShortBuffer().put(data)
            val tmp = File(dir, file.name + ".tmp")
            tmp.writeBytes(buf.array())
            if (!tmp.renameTo(file)) {
                file.writeBytes(buf.array())
                tmp.delete()
            }
        } catch (_: Throwable) {
        }
        return data
    }

    fun pauseMusic() {
        val at = musicTrack ?: return
        try {
            if (at.playState == AudioTrack.PLAYSTATE_PLAYING) at.pause()
        } catch (_: Throwable) {
        }
    }

    fun resumeMusic() {
        val at = musicTrack ?: return
        try {
            if (at.playState == AudioTrack.PLAYSTATE_PAUSED) at.play()
        } catch (_: Throwable) {
        }
    }

    fun stopMusic() {
        val at = musicTrack ?: return
        musicTrack = null
        try {
            if (at.playState == AudioTrack.PLAYSTATE_PLAYING) at.pause()
            at.flush()
            at.stop()
            at.release()
        } catch (_: Throwable) {
        }
    }

    // ---------- 打击反馈音（SoundPool） ----------
    /** 底鼓：起拍强拍，与落点亮棒同帧触发 */
    fun kick() {
        if (kick != 0) soundPool.play(kick, 0.72f, 0.72f, 1, 0, 1f)
    }

    /** 踩镲：落拍 / 反拍 */
    fun hat() {
        if (hat != 0) soundPool.play(hat, 0.36f, 0.36f, 1, 0, 1f)
    }

    /** 电子琴琴音：按动作序号在五声音阶上走位，左右脚错开和弦音，不跑调 */
    fun lead(side: Side, step: Int) {
        if (lead == 0) return
        val idx = when (side) {
            Side.LEFT -> step
            Side.RIGHT -> step + 2
            Side.BOTH -> step + 4
        }
        val semi = pentatonic[idx % pentatonic.size]
        val rate = 2.0.pow(semi / 12.0).toFloat()
        soundPool.play(lead, 0.5f, 0.5f, 1, 0, rate)
    }

    /** 预备拍提示音 */
    fun count() {
        if (count != 0) soundPool.play(count, 0.75f, 0.75f, 1, 0, 1f)
    }

    fun release() {
        stopMusic()
        soundPool.release()
    }

    private fun writeWav(name: String, samples: ShortArray): String {
        val file = File(dir, name)
        file.writeBytes(toWav(samples))
        return file.absolutePath
    }

    // ---------- BGM 编曲 ----------
    private fun renderTrack(bpm: Int, actions: Int, stage: Int): ShortArray {
        val beatMs = 60000.0 / bpm
        val totalBeats = actions * 2
        val totalMs = leadInMs + totalBeats * beatMs + 480.0
        val totalSamples = (totalMs * sr / 1000.0).toInt()
        val mix = FloatArray(totalSamples)
        val stepMs = beatMs / 4.0
        // 和声进行：Am - F - C - G（每小节 4 拍 = 2 个动作）
        val chords = arrayOf(
            intArrayOf(57, 60, 64, 69),
            intArrayOf(53, 57, 60, 65),
            intArrayOf(60, 64, 67, 72),
            intArrayOf(55, 59, 62, 67)
        )
        val roots = intArrayOf(45, 41, 48, 43)
        val arpPattern = intArrayOf(0, 2, 1, 3, 2, 1, 3, 2, 0, 2, 3, 1, 2, 1, 3, 2)
        val totalSteps = totalBeats * 4
        // 三关编曲保持一致（第一关只是 BPM 更慢），冲刺关再叠加更密的鼓点与贝斯
        val stabAmp = if (stage == 2) 0.28f else 0.24f

        for (step in 0 until totalSteps) {
            val beat = step / 4
            val sub = step % 4
            val start = ((leadInMs + step * stepMs) * sr / 1000.0).toInt()
            if (start >= totalSamples) break
            val chord = chords[(beat / 4) % 4]
            val root = roots[(beat / 4) % 4]
            val evenBeat = beat % 2 == 0
            val lastRaise = beat == totalBeats - 2

            // 鼓组：偶数拍 = 抬脚动作拍（重音，和落点亮棒同拍），奇数拍 = 回落拍（轻）
            if (sub == 0) addKick(mix, start, if (evenBeat) 0.95f else 0.52f)
            if (stage == 2 && evenBeat && sub == 2) addKick(mix, start, 0.32f)
            if (sub == 0) addSnare(mix, start, if (evenBeat) 0.50f else 0.22f)
            if (!evenBeat && sub == 2) addSnare(mix, start, 0.15f)
            if (sub == 2) addHat(mix, start, 0.20f)
            else if (sub == 1 || sub == 3) addHat(mix, start, 0.13f)
            if (sub == 0 && beat % 8 == 0) addCrash(mix, start, 0.22f)
            if (sub == 0 && lastRaise) addCrash(mix, start, 0.26f)

            // 贝斯：根音 + 五度 / 高八度推进
            if (sub == 0) addBass(mix, start, root, beatMs * 0.86 / 1000.0, 0.52f)
            if (sub == 2) addBass(mix, start, root + if (evenBeat) 7 else 12, beatMs * 0.40 / 1000.0, 0.36f)
            if (stage == 2 && sub == 3) addBass(mix, start, root + 12, beatMs * 0.20 / 1000.0, 0.24f)

            // 和弦 stab：每个动作起拍切一下，营造节奏大师式电子流行律动
            if (evenBeat && sub == 0) {
                val durSec = beatMs * 0.9 / 1000.0
                for (m in chord) addStab(mix, start, m, durSec, stabAmp)
            }

            // 合成器琶音：三关统一 16 分律动
            run {
                val note = chord[arpPattern[step % 16] % 4] + 12
                val durSec = stepMs * 1.7 / 1000.0
                addPluck(mix, start, note, durSec, if (sub == 0) 0.30f else 0.20f)
            }
            // 亮拍高音点缀
            if (evenBeat && sub == 2) {
                addPluck(mix, start, chord[3] + 12, stepMs * 3.0 / 1000.0, 0.26f)
            }
        }

        // 结尾淡出
        val fade = (0.30 * sr).toInt()
        for (i in 0 until fade) {
            val idx = totalSamples - fade + i
            if (idx in mix.indices) mix[idx] *= 1f - i.toFloat() / fade
        }
        // 峰值归一化并转 16bit PCM
        var peak = 0f
        for (v in mix) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = if (peak > 0.92f) 0.92f / peak else 1f
        val out = ShortArray(totalSamples)
        for (i in mix.indices) {
            out[i] = (mix[i] * gain * 32000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return out
    }

    // ---------- 瘦脸操 BGM 编曲（野蜂飞舞式半音跑动 + 电子流行鼓组） ----------
    private fun renderFaceTrack(bpm: Int, actions: Int, stage: Int): ShortArray {
        val beatMs = 60000.0 / bpm
        val totalBeats = actions * 2
        val totalMs = leadInMs + totalBeats * beatMs + 480.0
        val totalSamples = (totalMs * sr / 1000.0).toInt()
        val mix = FloatArray(totalSamples)
        val stepMs = beatMs / 4.0
        val totalSteps = totalBeats * 4
        val chords = arrayOf(
            intArrayOf(57, 60, 64, 69),
            intArrayOf(53, 57, 60, 65),
            intArrayOf(60, 64, 67, 72),
            intArrayOf(55, 59, 62, 67)
        )
        val roots = intArrayOf(45, 41, 48, 43)
        val arpPattern = intArrayOf(0, 2, 1, 3, 2, 1, 3, 2, 0, 2, 3, 1, 2, 1, 3, 2)
        // 野蜂飞舞式半音邻音跑动（相对半音偏移）
        val bumble = intArrayOf(0, 1, 2, 1, 0, -1, -2, -1, 0, 1, 2, 3, 4, 3, 2, 1)
        // 转圈：上下起伏的环状音型
        val swirl = intArrayOf(0, 1, 2, 3, 2, 1, 0, -1)

        for (step in 0 until totalSteps) {
            val beat = step / 4
            val sub = step % 4
            val start = ((leadInMs + step * stepMs) * sr / 1000.0).toInt()
            if (start >= totalSamples) break
            val evenBeat = beat % 2 == 0
            val action = beat / 2
            val bar = beat / 4
            val chord = chords[bar % 4]
            val root = roots[bar % 4]
            val lastActionBeat = beat == totalBeats - 2

            when (stage) {
                0 -> {
                    // 鼓腮吸脸：偶数拍 = 鼓腮（饱满重拍），奇数拍 = 吸脸（短促下坠）
                    if (sub == 0) addKick(mix, start, if (evenBeat) 0.94f else 0.48f)
                    if (sub == 0) addSnare(mix, start, if (evenBeat) 0.46f else 0.18f)
                    if (evenBeat && sub == 2) addKick(mix, start, 0.32f)
                    if (sub == 2) addHat(mix, start, 0.20f) else if (sub == 1 || sub == 3) addHat(mix, start, 0.12f)
                    if (sub == 0 && beat % 8 == 0) addCrash(mix, start, 0.22f)
                    if (sub == 0 && lastActionBeat) addCrash(mix, start, 0.24f)
                    if (sub == 0) {
                        val dur = beatMs * (if (evenBeat) 0.86 else 0.42) / 1000.0
                        addBass(mix, start, root, dur, if (evenBeat) 0.52f else 0.40f)
                    }
                    if (sub == 2) addBass(mix, start, root + if (evenBeat) 7 else 5, beatMs * 0.38 / 1000.0, 0.34f)
                    if (evenBeat) {
                        if (sub == 0) {
                            val durSec = beatMs * 0.9 / 1000.0
                            for (m in chord) addStab(mix, start, m, durSec, 0.25f)
                        }
                        // 鼓腮翻腾的琶音
                        val note = chord[arpPattern[step % 16] % 4] + 12
                        addPluck(mix, start, note, stepMs * 1.7 / 1000.0, if (sub == 0) 0.30f else 0.20f)
                        if (sub == 2) addPluck(mix, start, chord[3] + 12, stepMs * 3.0 / 1000.0, 0.24f)
                    } else {
                        // 吸脸：收住的短促下行两音 + 轻 stab，像被吸进去
                        if (sub == 0) {
                            for (m in chord) addStab(mix, start, m - 1, beatMs * 0.35 / 1000.0, 0.16f)
                        }
                        val n = when (sub) {
                            0 -> chord[3] + 12
                            1 -> chord[3] + 10
                            2 -> chord[2] + 12
                            else -> chord[2] + 10
                        }
                        addPluck(mix, start, n, stepMs * 1.5 / 1000.0, 0.17f)
                    }
                }
                1 -> {
                    // 舌头交替：16 分半音跑动 + 四拍底鼓，左顶 / 右顶交替重音
                    val sideLeft = action % 2 == 0
                    if (sub == 0) addKick(mix, start, if (evenBeat) 0.92f else 0.62f)
                    if (sub == 0) addSnare(mix, start, if (evenBeat) 0.40f else 0.18f)
                    if (sub == 0 && beat % 8 == 0) addCrash(mix, start, 0.20f)
                    if (sub == 0 && lastActionBeat) addCrash(mix, start, 0.24f)
                    if (sub == 2) addHat(mix, start, 0.20f) else addHat(mix, start, 0.14f)
                    // 贝斯 8 分推进
                    if (sub == 0) addBass(mix, start, root, beatMs * 0.48 / 1000.0, 0.50f)
                    if (sub == 2) addBass(mix, start, root + 12, beatMs * 0.24 / 1000.0, 0.34f)
                    // 野蜂飞舞式 16 分半音拨弦跑动
                    val runNote = chord[0] + 24 + bumble[step % 16]
                    addPluck(mix, start, runNote, stepMs * 1.15 / 1000.0, if (sub == 0) 0.30f else 0.21f)
                    if (evenBeat && sub == 0) {
                        for (m in chord) addStab(mix, start, m, beatMs * 0.45 / 1000.0, 0.22f)
                        // 左顶偏亮高音、右顶偏厚中音，让左右交替听得出来
                        val accentNote = if (sideLeft) chord[3] + 24 else chord[1] + 12
                        addPluck(mix, start, accentNote, stepMs * 3.0 / 1000.0, 0.27f)
                    }
                }
                else -> {
                    // 舌头转圈：环状起伏的旋涡琶音，每 8 个动作（一圈）一次镲片
                    if (sub == 0) addKick(mix, start, if (evenBeat) 0.90f else 0.56f)
                    if (evenBeat && sub == 0) addSnare(mix, start, 0.40f)
                    if (sub == 2) addHat(mix, start, 0.19f) else if (sub == 1 || sub == 3) addHat(mix, start, 0.12f)
                    if (sub == 0 && action % 8 == 0) addCrash(mix, start, 0.22f)
                    if (sub == 0 && lastActionBeat) addCrash(mix, start, 0.24f)
                    if (sub == 0) addBass(mix, start, root, beatMs * 0.80 / 1000.0, 0.50f)
                    if (sub == 2) addBass(mix, start, root + if (evenBeat) 7 else 5, beatMs * 0.36 / 1000.0, 0.34f)
                    val si = swirl[step % 8]
                    val swirlNote = chord[(si + 4) % 4] + if (si < 0) 0 else 12
                    addPluck(mix, start, swirlNote, stepMs * 1.6 / 1000.0, if (sub == 0) 0.30f else 0.20f)
                    if (evenBeat && sub == 0) {
                        for (m in chord) addStab(mix, start, m, beatMs * 0.9 / 1000.0, 0.24f)
                    }
                }
            }
        }

        // 结尾淡出
        val fade = (0.30 * sr).toInt()
        for (i in 0 until fade) {
            val idx = totalSamples - fade + i
            if (idx in mix.indices) mix[idx] *= 1f - i.toFloat() / fade
        }
        // 峰值归一化并转 16bit PCM
        var peak = 0f
        for (v in mix) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = if (peak > 0.92f) 0.92f / peak else 1f
        val out = ShortArray(totalSamples)
        for (i in mix.indices) {
            out[i] = (mix[i] * gain * 32000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return out
    }

    /**
     * 颈部运动 BGM（抖音神曲风卡点电子舞曲，三关各自适配节奏）：
     * - 第1关 乌龟伸脖（120 BPM）：洗脑轻快电音波普，四拍底鼓 + 拍手 + 上瘾钩子旋律
     * - 第2关 新疆横脖子舞（132 BPM）：新疆异域和声小调旋律 + 手鼓感 + 电音卡点
     * - 第3关 米字拉伸（96 BPM）：舒缓治愈卡点，轻底鼓 + 温暖贝斯 + 循环钩子
     */
    private fun renderNeckTrack(bpm: Int, actions: Int, stage: Int): ShortArray {
        val beatMs = 60000.0 / bpm
        val totalBeats = actions * 2
        val totalMs = leadInMs + totalBeats * beatMs + 480.0
        val totalSamples = (totalMs * sr / 1000.0).toInt()
        val mix = FloatArray(totalSamples)
        val stepMs = beatMs / 4.0
        val totalSteps = totalBeats * 4

        val chords = arrayOf(
            intArrayOf(57, 60, 64, 69),
            intArrayOf(53, 57, 60, 65),
            intArrayOf(60, 64, 67, 72),
            intArrayOf(55, 59, 62, 67)
        )
        val roots = intArrayOf(45, 41, 48, 43)

        // 第1关洗脑钩子（C 大调，16 步循环）
        val hook0 = intArrayOf(76, 76, 79, 76, 81, 79, 76, 74, 76, 76, 79, 81, 79, 76, 74, 72)
        // 第2关新疆风情音阶（D 和声小调 / 弗里吉亚属：D Eb F# G A Bb C）与旋律索引
        val xinScale = intArrayOf(0, 1, 4, 5, 7, 8, 10, 12)
        val xinMelody = intArrayOf(0, 4, 3, 4, 0, 5, 4, 3, 2, 4, 3, 1, 0, 1, 2, 4)
        val xinChords = arrayOf(
            intArrayOf(62, 66, 69, 74),
            intArrayOf(60, 64, 67, 72),
            intArrayOf(58, 62, 65, 70),
            intArrayOf(57, 61, 64, 69)
        )
        val xinRoots = intArrayOf(38, 36, 34, 33)
        // 第3关舒缓钩子（8 步循环，五声音阶）
        val hook2 = intArrayOf(72, 76, 79, 81, 79, 76, 74, 76)

        for (step in 0 until totalSteps) {
            val beat = step / 4
            val sub = step % 4
            val start = ((leadInMs + step * stepMs) * sr / 1000.0).toInt()
            if (start >= totalSamples) break
            val evenBeat = beat % 2 == 0
            val action = beat / 2
            val bar = beat / 4
            val chord = chords[bar % 4]
            val root = roots[bar % 4]
            val lastActionBeat = beat == totalBeats - 2

            when (stage) {
                0 -> {
                    // 抖音轻快卡点：四拍底鼓 + 2/4 拍拍手 + 反拍开镲 + 8 分贝斯 + 洗脑钩子
                    if (sub == 0) addKick(mix, start, if (beat % 4 == 0) 0.95f else 0.88f)
                    if (sub == 0 && !evenBeat) addSnare(mix, start, 0.44f)
                    if (sub == 2) addSnare(mix, start, 0.20f)
                    if (sub == 2) addHat(mix, start, 0.22f)
                    else if (sub == 1 || sub == 3) addHat(mix, start, 0.12f)
                    else addHat(mix, start, 0.15f)
                    if (sub == 0 && beat % 8 == 0) addCrash(mix, start, 0.20f)
                    if (sub == 0 && lastActionBeat) addCrash(mix, start, 0.24f)
                    // 反拍弹跳贝斯
                    if (sub == 0) addBass(mix, start, root, beatMs * 0.42 / 1000.0, 0.46f)
                    if (sub == 2) addBass(mix, start, root + 12, beatMs * 0.26 / 1000.0, 0.42f)
                    // 洗脑钩子主旋律（16 分拨弦）
                    val hn = hook0[step % 16]
                    addPluck(mix, start, hn, stepMs * 1.5 / 1000.0, if (sub == 0) 0.30f else 0.20f)
                    // 偶拍和弦 stab
                    if (evenBeat && sub == 0) {
                        for (m in chord) addStab(mix, start, m, beatMs * 0.42 / 1000.0, 0.22f)
                    }
                    // 每 2 拍一个上扬小 fill
                    if (sub == 3 && beat % 2 == 1) {
                        addPluck(mix, start, chord[3] + 12, stepMs * 1.2 / 1000.0, 0.18f)
                    }
                }
                1 -> {
                    // 新疆横脖子舞：手鼓感 + 四拍卡点 + 异域和声小调旋律
                    val xChord = xinChords[bar % 4]
                    val xRoot = xinRoots[bar % 4]
                    val domOrOff = beat % 4
                    if (sub == 0) addKick(mix, start, if (domOrOff == 0) 0.96f else 0.86f)
                    if (sub == 0 && (domOrOff == 1 || domOrOff == 3)) addSnare(mix, start, 0.40f)
                    // 手鼓 tek：反拍轻军鼓 + 碎镲
                    if (sub == 2) addSnare(mix, start, 0.22f)
                    if (sub == 1 || sub == 3) addSnare(mix, start, 0.13f)
                    if (sub == 1 || sub == 3) addHat(mix, start, 0.18f) else addHat(mix, start, 0.12f)
                    if (sub == 0 && beat % 8 == 0) addCrash(mix, start, 0.20f)
                    if (sub == 0 && lastActionBeat) addCrash(mix, start, 0.24f)
                    // 异域贝斯：主音 + 七度/八度跳进
                    if (sub == 0) addBass(mix, start, xRoot, beatMs * 0.46 / 1000.0, 0.50f)
                    if (sub == 2) addBass(mix, start, xRoot + 7, beatMs * 0.24 / 1000.0, 0.38f)
                    if (sub == 3 && beat % 2 == 1) addBass(mix, start, xRoot + 8, beatMs * 0.20 / 1000.0, 0.34f)
                    // 异域旋律（16 分拨弦，重音带一点颤音感：双拨）
                    val mi = xinMelody[step % 16]
                    val note = 62 + xinScale[mi]
                    addPluck(mix, start, note, stepMs * 1.6 / 1000.0, if (sub == 0) 0.31f else 0.21f)
                    if (sub == 2 && evenBeat) {
                        addPluck(mix, start + (stepMs * 0.5 * sr / 1000.0).toInt(), note, stepMs * 1.2 / 1000.0, 0.16f)
                    }
                    if (evenBeat && sub == 0) {
                        for (m in xChord) addStab(mix, start, m, beatMs * 0.38 / 1000.0, 0.21f)
                    }
                }
                else -> {
                    // 舒缓治愈卡点：轻底鼓 + 2/4 轻拍手 + 8 分踩镲 + 长音贝斯 + 五声音阶循环
                    if (sub == 0) addKick(mix, start, if (beat % 4 == 0) 0.80f else 0.50f)
                    if (sub == 0 && beat % 4 == 2) addSnare(mix, start, 0.30f)
                    if (sub == 2) addHat(mix, start, 0.16f) else if (sub == 0) addHat(mix, start, 0.11f)
                    if (sub == 0 && beat % 8 == 0) addCrash(mix, start, 0.16f)
                    if (sub == 0 && lastActionBeat) addCrash(mix, start, 0.22f)
                    if (sub == 0) addBass(mix, start, root, beatMs * 0.92 / 1000.0, 0.48f)
                    if (sub == 2) addBass(mix, start, root + 7, beatMs * 0.36 / 1000.0, 0.30f)
                    // 每 8 分音符一步的钩子旋律
                    if (sub == 0 || sub == 2) {
                        val idx = (beat * 2 + (if (sub == 2) 1 else 0)) % 8
                        val n = hook2[idx] + (if (bar % 2 == 0) 0 else 0)
                        addPluck(mix, start, n, stepMs * 2.6 / 1000.0, if (sub == 0) 0.26f else 0.20f)
                    }
                    // 每小节起始铺一层柔和和弦
                    if (sub == 0 && beat % 4 == 0) {
                        for (m in chord) addStab(mix, start, m, beatMs * 1.7 / 1000.0, 0.20f)
                    }
                }
            }
        }

        // 结尾淡出
        val fade = (0.30 * sr).toInt()
        for (i in 0 until fade) {
            val idx = totalSamples - fade + i
            if (idx in mix.indices) mix[idx] *= 1f - i.toFloat() / fade
        }
        // 峰值归一化并转 16bit PCM
        var peak = 0f
        for (v in mix) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = if (peak > 0.92f) 0.92f / peak else 1f
        val out = ShortArray(totalSamples)
        for (i in mix.indices) {
            out[i] = (mix[i] * gain * 32000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return out
    }

    /**
     * 瘦肚子 BGM 兜底合成（仅在 assets/belly_bgm.pcm 缺失时使用）：
     * 128 BPM 抖音卡点电子舞曲，结构与内置剪辑版卡点音乐同速同拍。
     * 结构：前奏 4 小节 → 蓄力 4 小节（16 分军鼓滚奏 + 半音上行 riser）→ 高潮 Drop 8 小节 →
     * 间奏 4 小节 → 二次蓄力 4 小节 → 终极 Drop 8 小节（叠高八度旋律 + 16 分踩镲）。
     * 每个动作 2 拍：偶数拍（吸肚子）重音底鼓 + 拍手 + 和弦 stab，奇数拍（放松）轻底鼓 + 反拍开镲。
     */
    private fun renderBellyTrack(bpm: Int, actions: Int): ShortArray {
        val beatMs = 60000.0 / bpm
        val totalBeats = actions * 2
        val totalMs = leadInMs + totalBeats * beatMs + 480.0
        val totalSamples = (totalMs * sr / 1000.0).toInt()
        val mix = FloatArray(totalSamples)
        val stepMs = beatMs / 4.0
        val totalSteps = totalBeats * 4

        val chords = arrayOf(
            intArrayOf(57, 60, 64, 69),
            intArrayOf(53, 57, 60, 65),
            intArrayOf(60, 64, 67, 72),
            intArrayOf(55, 59, 62, 67)
        )
        val roots = intArrayOf(45, 41, 48, 43)
        // 主钩子旋律（A 小调，16 步循环）
        val hook = intArrayOf(76, 76, 74, 76, 79, 76, 74, 72, 69, 72, 74, 76, 79, 81, 79, 76)

        for (step in 0 until totalSteps) {
            val beat = step / 4
            val sub = step % 4
            val start = ((leadInMs + step * stepMs) * sr / 1000.0).toInt()
            if (start >= totalSamples) break
            val evenBeat = beat % 2 == 0
            val bar = beat / 4
            val barBeat = beat % 4
            val chord = chords[bar % 4]
            val root = roots[bar % 4]
            val lastRaise = beat == totalBeats - 2

            val section = when (bar) {
                in 0..3 -> 0
                in 4..7 -> 1
                in 8..15 -> 2
                in 16..19 -> 3
                in 20..23 -> 4
                else -> 5
            }
            val buildProgress = when (section) {
                1 -> (((bar - 4) * 4 + barBeat) + sub / 4f) / 16f
                4 -> (((bar - 20) * 4 + barBeat) + sub / 4f) / 16f
                else -> 0f
            }

            when (section) {
                0 -> {
                    // 前奏：轻底鼓 + 拍手 + 8 分踩镲 + 钩子引入
                    if (sub == 0) addKick(mix, start, if (evenBeat) 0.82f else 0.62f)
                    if (sub == 2) addHat(mix, start, 0.20f) else if (sub == 0) addHat(mix, start, 0.10f)
                    if (evenBeat && sub == 0) addSnare(mix, start, 0.30f)
                    if (sub == 0) addBass(mix, start, root, beatMs * 0.42 / 1000.0, 0.40f)
                    if (sub == 2) addBass(mix, start, root + 12, beatMs * 0.24 / 1000.0, 0.28f)
                    addPluck(mix, start, hook[step % 16], stepMs * 1.4 / 1000.0, if (sub == 0) 0.28f else 0.18f)
                    if (barBeat == 0 && sub == 0) {
                        for (m in chord) addStab(mix, start, m, beatMs * 0.9 / 1000.0, 0.18f)
                    }
                    if (sub == 0 && beat % 8 == 0) addCrash(mix, start, 0.16f)
                }
                1, 4 -> {
                    // 蓄力：底鼓保持 + 16 分军鼓滚奏渐强 + 半音上行 riser
                    if (sub == 0) addKick(mix, start, 0.86f + 0.08f * buildProgress)
                    if (sub == 2) addHat(mix, start, 0.18f) else if (sub == 0) addHat(mix, start, 0.10f)
                    if (sub == 0) addSnare(mix, start, 0.28f + 0.12f * buildProgress)
                    val rollAmp = 0.05f + 0.24f * buildProgress
                    addSnare(mix, start, rollAmp * if (sub == 0 || sub == 2) 1f else 0.62f)
                    if (sub == 0) addBass(mix, start, root, beatMs * 0.40 / 1000.0, 0.42f)
                    if (sub == 2) addBass(mix, start, root + 12, beatMs * 0.22 / 1000.0, 0.32f)
                    if (sub == 0 || sub == 2) {
                        val localBeat = (bar - if (section == 1) 4 else 20) * 4 + barBeat
                        val riseIdx = localBeat * 2 + if (sub == 2) 1 else 0
                        addPluck(mix, start, 60 + riseIdx, stepMs * 1.6 / 1000.0, 0.10f + 0.18f * buildProgress)
                    }
                }
                3 -> {
                    // 间奏：半拍感，轻底鼓 + 长和弦垫 + 长音贝斯，留出呼吸感
                    if (sub == 0 && barBeat % 2 == 0) addKick(mix, start, 0.70f)
                    if (sub == 2) addHat(mix, start, 0.16f) else if (sub == 0) addHat(mix, start, 0.09f)
                    if (evenBeat && sub == 0) addSnare(mix, start, 0.18f)
                    if (sub == 0 && barBeat == 0) {
                        addCrash(mix, start, 0.14f)
                        for (m in chord) addStab(mix, start, m, beatMs * 2.6 / 1000.0, 0.20f)
                        addBass(mix, start, root, beatMs * 2.8 / 1000.0, 0.46f)
                    }
                    if (sub == 0 || sub == 2) {
                        val idx = ((bar - 16) * 8 + barBeat * 2 + if (sub == 2) 1 else 0) % 16
                        addPluck(mix, start, hook[idx], stepMs * 2.2 / 1000.0, 0.24f)
                    }
                }
                else -> {
                    // 高潮 Drop / 终极 Drop：四拍底鼓 + 重拍拍手 + 滚动贝斯 + 洗脑钩子 + 和弦 stab
                    val final = section == 5
                    if (sub == 0) addKick(mix, start, if (evenBeat) 0.97f else 0.86f)
                    if (evenBeat && sub == 0) addSnare(mix, start, 0.46f)
                    if (sub == 2) addSnare(mix, start, 0.16f)
                    if (sub == 2) addHat(mix, start, 0.25f)
                    else if (sub == 0) addHat(mix, start, 0.14f)
                    else addHat(mix, start, 0.11f)
                    if (final && (sub == 1 || sub == 3)) addHat(mix, start, 0.10f)
                    if (barBeat == 0 && sub == 0) addCrash(mix, start, 0.27f)
                    if (sub == 0 && lastRaise) addCrash(mix, start, 0.30f)
                    // 滚动贝斯
                    if (sub == 0) addBass(mix, start, root, beatMs * 0.42 / 1000.0, 0.52f)
                    if (sub == 1) addBass(mix, start, root, beatMs * 0.20 / 1000.0, 0.28f)
                    if (sub == 2) addBass(mix, start, root + 12, beatMs * 0.24 / 1000.0, 0.42f)
                    if (sub == 3) addBass(mix, start, root + 7, beatMs * 0.18 / 1000.0, 0.34f)
                    // 洗脑钩子旋律
                    val hn = hook[step % 16]
                    addPluck(mix, start, hn, stepMs * 1.5 / 1000.0, if (sub == 0) 0.32f else 0.20f)
                    if (final && sub == 0) {
                        addPluck(mix, start, hn + 12, stepMs * 1.2 / 1000.0, 0.14f)
                    }
                    if (evenBeat && sub == 0) {
                        for (m in chord) addStab(mix, start, m, beatMs * 0.5 / 1000.0, 0.25f)
                    }
                    if (evenBeat && sub == 2) {
                        addPluck(mix, start, chord[3] + 12, stepMs * 2.4 / 1000.0, 0.22f)
                    }
                }
            }
        }

        // 结尾淡出
        val fade = (0.30 * sr).toInt()
        for (i in 0 until fade) {
            val idx = totalSamples - fade + i
            if (idx in mix.indices) mix[idx] *= 1f - i.toFloat() / fade
        }
        // 峰值归一化并转 16bit PCM
        var peak = 0f
        for (v in mix) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = if (peak > 0.92f) 0.92f / peak else 1f
        val out = ShortArray(totalSamples)
        for (i in mix.indices) {
            out[i] = (mix[i] * gain * 32000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return out
    }

    private fun midiFreq(m: Int): Double = 440.0 * 2.0.pow((m - 69) / 12.0)

    private fun addKick(dst: FloatArray, start: Int, amp: Float) {
        val len = (0.24 * sr).toInt()
        val sweepK = exp(-26.0 / sr)
        val envK = exp(-15.0 / sr)
        var phase = 0.0
        var sweep = 110.0
        var env = amp.toDouble()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            phase += (42.0 + sweep) / sr
            dst[idx] += (sin(2 * PI * phase) * env).toFloat()
            sweep *= sweepK
            env *= envK
        }
    }

    private fun addSnare(dst: FloatArray, start: Int, amp: Float) {
        val len = (0.19 * sr).toInt()
        val envK = exp(-22.0 / sr)
        val bodyK = exp(-54.0 / sr)
        val bw = 2 * PI * 185.0 / sr
        var env = amp.toDouble()
        var bodyEnv = amp.toDouble()
        var prev = 0.0
        var bp = 0.0
        var ni = start and 0xFFFF
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            val n = noiseTable[ni].toDouble()
            ni = (ni + 1) and 0xFFFF
            val hp = n - prev * 0.6
            prev = n
            bp += bw
            dst[idx] += (hp * 0.75 * env + sin(bp) * 0.5 * bodyEnv).toFloat()
            env *= envK
            bodyEnv *= bodyK
        }
    }

    private fun addHat(dst: FloatArray, start: Int, amp: Float) {
        val len = (0.07 * sr).toInt()
        val envK = exp(-60.0 / sr)
        var env = amp.toDouble()
        var prev = 0.0
        var ni = start and 0xFFFF
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            val n = noiseTable[ni].toDouble()
            ni = (ni + 1) and 0xFFFF
            dst[idx] += ((n - prev) * env).toFloat()
            prev = n
            env *= envK
        }
    }

    private fun addCrash(dst: FloatArray, start: Int, amp: Float) {
        val len = (1.1 * sr).toInt()
        val envK = exp(-5.0 / sr)
        var env = amp.toDouble()
        var prev = 0.0
        var ni = start and 0xFFFF
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            val n = noiseTable[ni].toDouble()
            ni = (ni + 1) and 0xFFFF
            dst[idx] += ((n - prev * 0.8) * env).toFloat()
            prev = n
            env *= envK
        }
    }

    private fun addBass(dst: FloatArray, start: Int, midi: Int, durSec: Double, amp: Float) {
        val f = midiFreq(midi)
        val len = (durSec * sr).toInt()
        val atk = (0.006 * sr).toInt().coerceAtLeast(1)
        val rel = (0.03 * sr).toInt().coerceAtLeast(1)
        val w = 2 * PI * f / sr
        val envK = exp(-5.0 / sr)
        var e = 1.0
        var x = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            var a = 1.0
            if (i < atk) a = i.toDouble() / atk
            val left = len - i
            if (left < rel) a *= left.toDouble() / rel
            x += w
            val s = sin(x) + 0.42 * sin(2 * x) + 0.15 * sin(3 * x)
            dst[idx] += (s * a * (0.55 + 0.45 * e) * amp * 0.55).toFloat()
            e *= envK
        }
    }

    /** 合成器拨弦 / 电子琴：谐波随高次快速衰减，音色清脆带一点金属感 */
    private fun addPluck(dst: FloatArray, start: Int, midi: Int, durSec: Double, amp: Float) {
        val f = midiFreq(midi)
        val len = (durSec * sr).toInt()
        val atk = (0.004 * sr).toInt().coerceAtLeast(1)
        val rel = (0.02 * sr).toInt().coerceAtLeast(1)
        val w = 2 * PI * f / sr
        val d0 = exp(-8.0 / sr)
        val d1 = exp(-18.0 / sr)
        val d2 = exp(-24.0 / sr)
        var e0 = 1.0
        var e1 = 1.0
        var e2 = 1.0
        var x = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            var a = 1.0
            if (i < atk) a = i.toDouble() / atk
            val left = len - i
            if (left < rel) a *= left.toDouble() / rel
            x += w
            val s = sin(x) * e0 + 0.45 * sin(2 * x) * e1 + 0.20 * sin(3 * x) * e2
            dst[idx] += (s * a * amp * 0.5).toFloat()
            e0 *= d0
            e1 *= d1
            e2 *= d2
        }
    }

    /** 和弦 stab：双锯齿轻微失谐叠加正弦，做 Supersaw 质感的短促和弦 */
    private fun addStab(dst: FloatArray, start: Int, midi: Int, durSec: Double, amp: Float) {
        val f = midiFreq(midi)
        val len = (durSec * sr).toInt()
        val atk = (0.012 * sr).toInt().coerceAtLeast(1)
        val rel = (0.04 * sr).toInt().coerceAtLeast(1)
        val d1 = f * 1.003 / sr
        val d2 = f * 0.997 / sr
        val w = 2 * PI * f / sr
        val envK = exp(-4.5 / sr)
        var p1 = 0.0
        var p2 = 0.0
        var x = 0.0
        var env = 1.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= dst.size) break
            var a = 1.0
            if (i < atk) a = i.toDouble() / atk
            val left = len - i
            if (left < rel) a *= left.toDouble() / rel
            val s = (p1 * 2 - 1) + (p2 * 2 - 1) + 0.5 * sin(x)
            dst[idx] += (s * a * env * amp * 0.16).toFloat()
            p1 += d1
            if (p1 >= 1.0) p1 -= 1.0
            p2 += d2
            if (p2 >= 1.0) p2 -= 1.0
            x += w
            env *= envK
        }
    }

    // ---------- 短音反馈采样合成（SoundPool 用） ----------
    private fun synthKick(durMs: Int): ShortArray {
        val fxSr = 22050
        val n = fxSr * durMs / 1000
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / fxSr
            val f = 150.0 * exp(-t * 18.0) + 48.0
            val env = exp(-t * 22.0)
            val s = sin(2.0 * PI * f * t) * env
            out[i] = (s * 0.95 * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthHat(durMs: Int): ShortArray {
        val fxSr = 22050
        val n = fxSr * durMs / 1000
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / fxSr
            val env = exp(-t * 55.0)
            val noise = Random.nextDouble(-1.0, 1.0)
            out[i] = (noise * env * 0.5 * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthLead(durMs: Int, freq: Double): ShortArray {
        val fxSr = 22050
        val n = fxSr * durMs / 1000
        val out = ShortArray(n)
        val attack = (fxSr * 0.008).toInt()
        for (i in 0 until n) {
            val t = i.toDouble() / fxSr
            val a = if (i < attack) i.toFloat() / attack else 1f
            val env = a * exp(-t * 14.0)
            val wave = sin(2.0 * PI * freq * t) + 0.35 * sin(2.0 * PI * freq * 2 * t)
            out[i] = (wave * env * 0.55 * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun toWav(samples: ShortArray): ByteArray {
        val fxSr = 22050
        val count = samples.size
        val data = ByteArray(44 + count * 2)
        fun u32(v: Int, off: Int) {
            data[off] = (v and 0xFF).toByte()
            data[off + 1] = ((v shr 8) and 0xFF).toByte()
            data[off + 2] = ((v shr 16) and 0xFF).toByte()
            data[off + 3] = ((v shr 24) and 0xFF).toByte()
        }
        fun u16(v: Int, off: Int) {
            data[off] = (v and 0xFF).toByte()
            data[off + 1] = ((v shr 8) and 0xFF).toByte()
        }
        "RIFF".toByteArray().copyInto(data, 0)
        u32(36 + count * 2, 4)
        "WAVE".toByteArray().copyInto(data, 8)
        "fmt ".toByteArray().copyInto(data, 12)
        u32(16, 16)
        u16(1, 20)
        u16(1, 22)
        u32(fxSr, 24)
        u32(fxSr * 2, 28)
        u16(2, 32)
        u16(16, 34)
        "data".toByteArray().copyInto(data, 36)
        u32(count * 2, 40)
        for (i in 0 until count) {
            val s = samples[i].toInt()
            data[44 + i * 2] = (s and 0xFF).toByte()
            data[44 + i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return data
    }
}
