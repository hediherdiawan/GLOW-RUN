package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.GameFeedbackListener
import com.example.game.model.ArenaStyle
import com.example.game.model.BossType
import com.example.game.model.ItemType
import com.example.game.model.WeaponType
import com.example.game.model.WorldId
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

class SoundEngine(context: Context) : GameFeedbackListener {
    @Volatile var bgmEnabled = true
    @Volatile var bgmVolume = 0.65f
    @Volatile var sfxVolume = 0.85f
    @Volatile var vibrationEnabled = true
    @Volatile var inCombat = false
    @Volatile var paused = false
    @Volatile var activeWorld = WorldId.NEON_CYBER_CITY

    private val appContext = context.applicationContext
    private var running = false
    private var audioThread: Thread? = null

    private data class Voice(
        var active: Boolean = false,
        var freqStart: Float = 440f,
        var freqEnd: Float = 220f,
        var duration: Float = 0.15f,
        var elapsed: Float = 0f,
        var gain: Float = 0.4f,
        var pan: Float = 0f, // -1 left .. +1 right
        var noiseMix: Float = 0f
    )

    private val voices = Array(16) { Voice() }
    private val voiceLock = Any()
    private var noiseSeed = 1234567

    fun start() {
        if (running) return
        running = true
        audioThread = thread(start = true, isDaemon = true, name = "GlowRunAudio") {
            runMixerLoop()
        }
    }

    fun stop() {
        running = false
        audioThread?.join(300)
        audioThread = null
    }

    private fun triggerVoice(
        freqStart: Float,
        freqEnd: Float,
        duration: Float,
        gain: Float,
        pan: Float = 0f,
        noiseMix: Float = 0f
    ) {
        if (sfxVolume <= 0.01f) return
        synchronized(voiceLock) {
            val v = voices.firstOrNull { !it.active } ?: voices[0]
            v.active = true
            v.freqStart = freqStart
            v.freqEnd = freqEnd
            v.duration = duration
            v.elapsed = 0f
            v.gain = gain
            v.pan = pan.coerceIn(-1f, 1f)
            v.noiseMix = noiseMix
        }
    }

    private fun runMixerLoop() {
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val framesPerChunk = 512
        val pcm = ShortArray(framesPerChunk * 2)
        var bgmTime = 0.0
        val dt = 1.0 / sampleRate
        val bassNotes = floatArrayOf(110f, 110f, 130.81f, 146.83f, 110f, 164.81f, 146.83f, 130.81f)
        val leadNotes = floatArrayOf(440f, 523.25f, 659.25f, 587.33f, 783.99f, 659.25f, 523.25f, 587.33f)

        track.play()
        while (running) {
            if (paused) {
                Thread.sleep(25)
                continue
            }
            for (i in 0 until framesPerChunk) {
                var lSum = 0f
                var rSum = 0f

                // Dynamic Procedural Synth BGM (gated by bgmEnabled toggle)
                if (bgmEnabled && bgmVolume > 0.01f) {
                    val isEthereal = activeWorld.arenaStyle == ArenaStyle.GODDESS_TEMPLE
                    val beatRate = if (inCombat) 4.2 else if (isEthereal) 2.2 else 2.8
                    val step = (bgmTime * beatRate).toInt()
                    val stepFrac = ((bgmTime * beatRate) - step).toFloat()
                    val bFreq = bassNotes[step % bassNotes.size] * (if (isEthereal) 1.122f else 1.0f)
                    val bassEnv = (1f - stepFrac).coerceIn(0f, 1f)
                    val bass = sin(2.0 * PI * bFreq * bgmTime).toFloat() * bassEnv * (if (isEthereal) 0.14f else 0.20f)

                    val lFreq = leadNotes[(step / 2) % leadNotes.size] * (if (inCombat) 1.25f else 1f) * (if (isEthereal) 1.122f else 1f)
                    val lead = sin(2.0 * PI * lFreq * bgmTime).toFloat() * (if (inCombat) 0.11f else 0.07f)

                    val bgmSample = (bass + lead) * bgmVolume
                    lSum += bgmSample
                    rSum += bgmSample
                }
                bgmTime += dt

                // Active 3D SFX Voices
                synchronized(voiceLock) {
                    for (v in voices) {
                        if (!v.active) continue
                        val prog = (v.elapsed / v.duration).coerceIn(0f, 1f)
                        val freq = v.freqStart + (v.freqEnd - v.freqStart) * prog
                        val env = (1f - prog)
                        val tone = sin(2.0 * PI * freq * v.elapsed).toFloat()
                        noiseSeed = noiseSeed * 1664525 + 1013904223
                        val noise = ((noiseSeed ushr 16) and 0xFFFF) / 32768f - 1f
                        val s = (tone * (1f - v.noiseMix) + noise * v.noiseMix) * env * v.gain * sfxVolume
                        val panL = ((1f - v.pan) * 0.5f).coerceIn(0.15f, 1f)
                        val panR = ((1f + v.pan) * 0.5f).coerceIn(0.15f, 1f)
                        lSum += s * panL
                        rSum += s * panR
                        v.elapsed += dt.toFloat()
                        if (v.elapsed >= v.duration) v.active = false
                    }
                }

                pcm[i * 2] = (lSum.coerceIn(-0.95f, 0.95f) * 32767f).toInt().toShort()
                pcm[i * 2 + 1] = (rSum.coerceIn(-0.95f, 0.95f) * 32767f).toInt().toShort()
            }
            track.write(pcm, 0, pcm.size)
        }
        runCatching {
            track.stop()
            track.release()
        }
    }

    private fun vibrate(ms: Long) {
        if (!vibrationEnabled) return
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        }
    }

    override fun onFootstep() = triggerVoice(150f, 70f, 0.045f, 0.14f, 0f, 0.45f)
    override fun onJump(isDouble: Boolean) =
        triggerVoice(if (isDouble) 420f else 280f, if (isDouble) 880f else 560f, 0.14f, 0.35f)
    override fun onSlide() = triggerVoice(260f, 95f, 0.18f, 0.25f, 0f, 0.7f)
    override fun onDash() {
        triggerVoice(620f, 180f, 0.20f, 0.42f, 0f, 0.35f)
        vibrate(25)
    }

    override fun onShoot(weapon: WeaponType) {
        when (weapon) {
            WeaponType.LASER_RIFLE, WeaponType.RAINBOW_CANNON -> triggerVoice(1280f, 340f, 0.11f, 0.32f)
            WeaponType.MINI_ROCKET, WeaponType.PHOTON_CANNON -> triggerVoice(260f, 75f, 0.22f, 0.44f, 0f, 0.4f)
            WeaponType.ELECTRIC_CHAIN -> triggerVoice(960f, 520f, 0.08f, 0.28f, 0f, 0.5f)
            WeaponType.FREEZE_BLASTER -> triggerVoice(1100f, 760f, 0.13f, 0.30f)
            else -> triggerVoice(760f, 240f, 0.10f, 0.30f)
        }
    }

    override fun onExplosion(x: Float, z: Float, intensity: Float) {
        val pan = (x / 4f).coerceIn(-1f, 1f)
        triggerVoice(140f, 36f, 0.35f * intensity.coerceIn(0.6f, 1.4f), 0.58f, pan, 0.78f)
        vibrate((35 * intensity).toLong().coerceIn(20L, 70L))
    }

    override fun onPickup(item: ItemType) {
        val base = if (item.isRecovery) 660f else 540f
        triggerVoice(base, base * 1.6f, 0.13f, 0.36f)
    }

    override fun onHit() {
        triggerVoice(180f, 55f, 0.25f, 0.55f, 0f, 0.55f)
        vibrate(55)
    }

    override fun onBossSpawn(boss: BossType) {
        triggerVoice(110f, 48f, 0.55f, 0.60f, 0f, 0.35f)
        vibrate(80)
    }

    override fun onBossDefeat() {
        triggerVoice(240f, 42f, 0.75f, 0.70f, 0f, 0.65f)
        vibrate(100)
    }

    override fun onVictory() {
        triggerVoice(523f, 1046f, 0.45f, 0.50f)
    }

    override fun onInCombatChanged(inCombat: Boolean) {
        this.inCombat = inCombat
    }

    override fun onWorldChanged(world: WorldId) {
        this.activeWorld = world
    }
}
