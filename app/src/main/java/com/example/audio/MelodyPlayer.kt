package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.R
import com.example.model.AlertKind
import com.example.model.MelodyStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

class MelodyPlayer(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    @Volatile
    private var activeEnhancer: LoudnessEnhancer? = null

    private data class Note(
        val freqHz: Double,
        val durationMs: Int,
        val pauseAfterMs: Int = 45,
        val gain: Double = 1.0,
    )

    fun play(
        style: MelodyStyle,
        kind: AlertKind,
        volume: Float = 1.0f,
        repeatCount: Int = 1,
        vibrate: Boolean = false,
        customUri: String? = null,
        maxDurationMs: Long = 12_000L,
        loopUntilStopped: Boolean = false,
        onComplete: (() -> Unit)? = null,
    ) {
        stop()
        val safeVolume = volume.coerceIn(0.05f, 1.0f)
        val safeRepeats = if (loopUntilStopped) 200 else repeatCount.coerceIn(1, 4)
        val effectiveMaxMs = if (loopUntilStopped) 3 * 60 * 1000L else maxDurationMs

        playJob = scope.launch {
            if (vibrate) triggerVibration(kind)
            try {
                // 1. Play real raw bundled audio file if available (VDM FX 1..4)
                val rawRes = rawResourceFor(style)
                if (rawRes != null) {
                    val played = playRawResourceWithAlarmStream(
                        rawResId = rawRes,
                        volume = safeVolume,
                        repeatCount = safeRepeats,
                        vibrate = vibrate,
                        kind = kind,
                        maxDurationMs = effectiveMaxMs,
                        boostGainMb = if (style.isLoud) LOUD_BOOST_MB else 0,
                    )
                    if (played) return@launch
                }

                // 2. Play custom user audio selected from phone
                val uriToPlay = resolveExternalUri(style, customUri)
                if (uriToPlay != null) {
                    val played = playUriWithAlarmStream(
                        uri = uriToPlay,
                        volume = safeVolume,
                        repeatCount = safeRepeats,
                        vibrate = vibrate,
                        kind = kind,
                        maxDurationMs = effectiveMaxMs,
                        boostGainMb = if (style.isLoud) LOUD_BOOST_MB else 0,
                    )
                    if (played) return@launch
                }

                // 3. Synthesized alarm fallback (for Seiko / Siren / Triple Beep / synthesized FX)
                val synthStyle = if (isExternalStyle(style)) MelodyStyle.SEIKO else style
                playSynthesized(
                    style = synthStyle,
                    kind = kind,
                    volume = safeVolume,
                    repeatCount = safeRepeats,
                    vibrate = vibrate,
                    maxDurationMs = effectiveMaxMs,
                )
            } catch (_: Exception) {
                // Gracefully swallow audio device unavailability
            } finally {
                releaseAllAudio()
                onComplete?.invoke()
            }
        }
    }

    /** Short subtle warning played X minutes before a phase change using the selected style. */
    fun playPreAlert(
        volume: Float = 0.8f,
        vibrate: Boolean = true,
        style: MelodyStyle = MelodyStyle.TRIPLE_BEEP,
        onComplete: (() -> Unit)? = null,
    ) {
        if (style != MelodyStyle.TRIPLE_BEEP && style != MelodyStyle.CUSTOM) {
            play(
                style = style,
                kind = AlertKind.PRE_ALERT,
                volume = volume.coerceIn(0.1f, 1.0f),
                repeatCount = 1,
                vibrate = vibrate,
                maxDurationMs = 3_500L,
                onComplete = onComplete,
            )
            return
        }
        stop()
        val safeVolume = volume.coerceIn(0.1f, 1.0f)
        playJob = scope.launch {
            if (vibrate) triggerVibration(AlertKind.PRE_ALERT)
            try {
                val notes = listOf(
                    Note(1174.66, 95, 55, 1.05),
                    Note(1567.98, 120, 40, 1.05),
                )
                val pcm = synthesizeSequence(notes, MelodyStyle.VDM_FX_1, safeVolume)
                val track = createAudioTrack(pcm.size)
                activeTrack = track
                track.play()
                var offset = 0
                while (offset < pcm.size && isActive) {
                    val chunk = minOf(2048, pcm.size - offset)
                    val written = track.write(pcm, offset, chunk)
                    if (written <= 0) break
                    offset += written
                }
                delay(160)
            } catch (_: Exception) {
            } finally {
                releaseAllAudio()
                onComplete?.invoke()
            }
        }
    }

    /** Short, gentle, tasteful melody for shift start (درود بر شما) and shift end (خداقوت). */
    fun playShiftGreeting(
        isStart: Boolean,
        volume: Float = 0.72f,
        onComplete: (() -> Unit)? = null,
    ) {
        stop()
        val safeVolume = (volume * 0.72f).coerceIn(0.18f, 0.78f)
        playJob = scope.launch {
            try {
                // Start: warm ascending major-7th sunrise chime (C5 -> E5 -> G5 -> B5 -> C6)
                // End: gentle appreciative descending cadence (G5 -> E5 -> D5 -> C5)
                val notes = if (isStart) {
                    listOf(
                        Note(523.25, 210, 45, 0.85),
                        Note(659.25, 210, 45, 0.90),
                        Note(783.99, 230, 50, 0.95),
                        Note(987.77, 250, 55, 0.92),
                        Note(1046.50, 620, 80, 0.96),
                    )
                } else {
                    listOf(
                        Note(783.99, 280, 60, 0.88),
                        Note(659.25, 290, 65, 0.86),
                        Note(587.33, 300, 70, 0.84),
                        Note(523.25, 720, 90, 0.90),
                    )
                }
                val pcm = synthesizeSequence(notes, MelodyStyle.VDM_FX_1, safeVolume)
                val track = createAudioTrack(pcm.size)
                activeTrack = track
                track.play()
                var offset = 0
                while (offset < pcm.size && isActive) {
                    val chunk = minOf(2048, pcm.size - offset)
                    val written = track.write(pcm, offset, chunk)
                    if (written <= 0) break
                    offset += written
                }
                delay(240)
            } catch (_: Exception) {
            } finally {
                releaseAllAudio()
                onComplete?.invoke()
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        releaseAllAudio()
    }

    private fun rawResourceFor(style: MelodyStyle): Int? = when (style) {
        MelodyStyle.VDM_FX_1 -> R.raw.vdm_fx_1
        MelodyStyle.VDM_FX_2 -> R.raw.vdm_fx_2
        MelodyStyle.VDM_FX_3 -> R.raw.vdm_fx_3
        MelodyStyle.VDM_FX_4 -> R.raw.vdm_fx_4
        else -> null
    }

    private fun isExternalStyle(style: MelodyStyle): Boolean =
        style == MelodyStyle.CUSTOM

    private fun resolveExternalUri(style: MelodyStyle, customUri: String?): Uri? = when (style) {
        MelodyStyle.CUSTOM -> {
            val parsed = customUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
            parsed ?: fallbackSystemUri(RingtoneManager.TYPE_ALARM)
        }
        else -> null
    }

    private fun fallbackSystemUri(preferredType: Int): Uri? {
        val candidates = listOf(
            preferredType,
            RingtoneManager.TYPE_ALARM,
            RingtoneManager.TYPE_RINGTONE,
            RingtoneManager.TYPE_NOTIFICATION,
        ).distinct()
        for (type in candidates) {
            val uri = runCatching { RingtoneManager.getDefaultUri(type) }.getOrNull()
            if (uri != null) return uri
        }
        return null
    }

    private suspend fun playRawResourceWithAlarmStream(
        rawResId: Int,
        volume: Float,
        repeatCount: Int,
        vibrate: Boolean,
        kind: AlertKind,
        maxDurationMs: Long,
        boostGainMb: Int,
    ): Boolean {
        val startMillis = System.currentTimeMillis()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        var anySuccess = false
        for (rep in 0 until repeatCount) {
            if (!scope.isActive) break
            if (System.currentTimeMillis() - startMillis >= maxDurationMs) break

            val mp = runCatching {
                val afd = context.resources.openRawResourceFd(rawResId)
                MediaPlayer().apply {
                    setAudioAttributes(attributes)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    isLooping = false
                    setVolume(volume, volume)
                    prepare()
                }
            }.getOrNull() ?: return anySuccess

            activeMediaPlayer = mp
            attachLoudnessEnhancer(mp.audioSessionId, boostGainMb)

            val started = runCatching {
                mp.start()
                true
            }.getOrDefault(false)

            if (!started) {
                releaseMediaPlayer()
                return anySuccess
            }
            anySuccess = true

            val remainingBudget = (maxDurationMs - (System.currentTimeMillis() - startMillis)).coerceAtLeast(300L)
            val clipDuration = mp.duration.takeIf { it > 0 }?.toLong() ?: remainingBudget
            val waitUntil = System.currentTimeMillis() + minOf(clipDuration + 150L, remainingBudget)

            while (System.currentTimeMillis() < waitUntil) {
                val stillPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!stillPlaying) break
                delay(120L)
            }
            releaseMediaPlayer()

            if (rep < repeatCount - 1 && System.currentTimeMillis() - startMillis < maxDurationMs) {
                delay(280L)
                if (vibrate) triggerVibration(kind)
            }
        }
        return anySuccess
    }

    private suspend fun playUriWithAlarmStream(
        uri: Uri,
        volume: Float,
        repeatCount: Int,
        vibrate: Boolean,
        kind: AlertKind,
        maxDurationMs: Long,
        boostGainMb: Int,
    ): Boolean {
        val startMillis = System.currentTimeMillis()
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        var anySuccess = false
        for (rep in 0 until repeatCount) {
            if (!scope.isActive) break
            if (System.currentTimeMillis() - startMillis >= maxDurationMs) break

            val mp = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(attributes)
                    setDataSource(context, uri)
                    isLooping = false
                    setVolume(volume, volume)
                    prepare()
                }
            }.getOrNull() ?: return anySuccess

            activeMediaPlayer = mp
            attachLoudnessEnhancer(mp.audioSessionId, boostGainMb)

            val started = runCatching {
                mp.start()
                true
            }.getOrDefault(false)

            if (!started) {
                releaseMediaPlayer()
                return anySuccess
            }
            anySuccess = true

            val remainingBudget = (maxDurationMs - (System.currentTimeMillis() - startMillis)).coerceAtLeast(300L)
            val clipDuration = mp.duration.takeIf { it > 0 }?.toLong() ?: remainingBudget
            val waitUntil = System.currentTimeMillis() + minOf(clipDuration + 150L, remainingBudget)

            while (System.currentTimeMillis() < waitUntil) {
                val stillPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!stillPlaying) break
                delay(120L)
            }
            releaseMediaPlayer()

            if (rep < repeatCount - 1 && System.currentTimeMillis() - startMillis < maxDurationMs) {
                delay(280L)
                if (vibrate) triggerVibration(kind)
            }
        }
        return anySuccess
    }

    private suspend fun playSynthesized(
        style: MelodyStyle,
        kind: AlertKind,
        volume: Float,
        repeatCount: Int,
        vibrate: Boolean,
        maxDurationMs: Long,
    ) {
        val startMillis = System.currentTimeMillis()
        val notes = melodyNotes(style, kind)
        val pcm = synthesizeSequence(notes, style, volume)
        val track = createAudioTrack(pcm.size)
        activeTrack = track
        if (style.isLoud) {
            attachLoudnessEnhancer(track.audioSessionId, LOUD_BOOST_MB)
        }
        track.play()

        for (rep in 0 until repeatCount) {
            if (System.currentTimeMillis() - startMillis >= maxDurationMs) break
            var offset = 0
            while (offset < pcm.size && System.currentTimeMillis() - startMillis < maxDurationMs) {
                val chunk = minOf(2048, pcm.size - offset)
                val written = track.write(pcm, offset, chunk)
                if (written <= 0) break
                offset += written
            }
            if (rep < repeatCount - 1 && System.currentTimeMillis() - startMillis < maxDurationMs) {
                delay(if (style == MelodyStyle.SEIKO) 260 else 320)
                if (vibrate) triggerVibration(kind)
            }
        }
        delay(180)
    }

    private fun attachLoudnessEnhancer(audioSessionId: Int, gainMb: Int) {
        if (gainMb <= 0 || audioSessionId <= 0) return
        runCatching {
            activeEnhancer?.release()
            activeEnhancer = LoudnessEnhancer(audioSessionId).apply {
                setTargetGain(gainMb)
                enabled = true
            }
        }
    }

    private fun releaseAllAudio() {
        releaseMediaPlayer()
        releaseTrack()
    }

    private fun releaseMediaPlayer() {
        val enhancer = activeEnhancer
        activeEnhancer = null
        runCatching { enhancer?.release() }

        val mp = activeMediaPlayer
        activeMediaPlayer = null
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
    }

    private fun releaseTrack() {
        val enhancer = activeEnhancer
        if (activeMediaPlayer == null && enhancer != null) {
            activeEnhancer = null
            runCatching { enhancer.release() }
        }

        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        }
    }

    private fun melodyNotes(style: MelodyStyle, kind: AlertKind): List<Note> = when (style) {
        // Authentic Seiko / digital watch high-pitch double-beep alarm cadence
        MelodyStyle.SEIKO -> when (kind) {
            AlertKind.WORK_START -> listOf(
                Note(4000.0, 60, 48, 1.25), Note(4000.0, 60, 190, 1.25),
                Note(4000.0, 60, 48, 1.25), Note(4000.0, 60, 190, 1.25),
                Note(4000.0, 60, 48, 1.25), Note(4000.0, 60, 190, 1.25),
                Note(4000.0, 60, 48, 1.25), Note(4000.0, 60, 70, 1.25),
            )
            AlertKind.REST_START -> listOf(
                Note(3950.0, 66, 56, 1.25), Note(3950.0, 66, 220, 1.25),
                Note(3950.0, 66, 56, 1.25), Note(3950.0, 66, 220, 1.25),
                Note(3300.0, 100, 70, 1.22),
            )
            AlertKind.SHIFT_END -> listOf(
                Note(4000.0, 58, 44, 1.28), Note(4000.0, 58, 44, 1.28), Note(4000.0, 58, 150, 1.28),
                Note(4000.0, 58, 44, 1.28), Note(4000.0, 58, 44, 1.28), Note(4000.0, 58, 150, 1.28),
                Note(4000.0, 100, 55, 1.28), Note(4000.0, 140, 70, 1.28),
            )
            AlertKind.PRE_ALERT -> listOf(
                Note(4000.0, 55, 50, 1.05), Note(4000.0, 55, 60, 1.05),
            )
        }

        // Penetrating alternating workshop siren
        MelodyStyle.SIREN -> when (kind) {
            AlertKind.REST_START -> listOf(
                Note(1320.0, 180, 26, 1.3), Note(880.0, 180, 26, 1.3),
                Note(1320.0, 180, 26, 1.3), Note(880.0, 240, 55, 1.3),
            )
            else -> listOf(
                Note(880.0, 170, 22, 1.3), Note(1320.0, 170, 22, 1.3),
                Note(880.0, 170, 22, 1.3), Note(1320.0, 170, 22, 1.3),
                Note(1480.0, 280, 55, 1.3),
            )
        }

        // Sharp triple high-SPL digital beep for noisy halls
        MelodyStyle.TRIPLE_BEEP -> listOf(
            Note(2400.0, 120, 50, 1.32),
            Note(2400.0, 120, 50, 1.32),
            Note(2400.0, 165, 150, 1.32),
            Note(2400.0, 120, 50, 1.32),
            Note(2400.0, 120, 50, 1.32),
            Note(2400.0, 185, 70, 1.32),
        )

        else -> when (kind) {
            AlertKind.WORK_START -> when (style) {
                MelodyStyle.VDM_FX_1 -> listOf(
                    Note(1046.50, 90, 30, 1.25), Note(1318.51, 90, 30, 1.25),
                    Note(1567.98, 120, 30, 1.25), Note(2093.00, 300, 70, 1.30)
                )
                MelodyStyle.VDM_FX_2 -> listOf(
                    Note(587.33, 140, 30, 1.20), Note(783.99, 140, 30, 1.25),
                    Note(880.00, 140, 30, 1.25), Note(1174.66, 380, 70, 1.30)
                )
                MelodyStyle.VDM_FX_3 -> listOf(
                    Note(880.00, 90, 25, 1.28), Note(1174.66, 90, 25, 1.30),
                    Note(1480.00, 110, 30, 1.30), Note(1760.00, 320, 70, 1.35)
                )
                MelodyStyle.VDM_FX_4 -> listOf(
                    Note(523.25, 130, 25, 1.28), Note(659.25, 130, 25, 1.30),
                    Note(783.99, 140, 30, 1.32), Note(1046.50, 360, 70, 1.35)
                )
                else -> listOf(
                    Note(740.00, 190, 38, 1.25), Note(740.00, 190, 90, 1.25),
                    Note(987.77, 360, 60, 1.28)
                )
            }

            AlertKind.REST_START -> when (style) {
                MelodyStyle.VDM_FX_1 -> listOf(
                    Note(1567.98, 100, 35, 1.25), Note(1318.51, 100, 35, 1.25),
                    Note(1046.50, 260, 60, 1.30), Note(783.99, 400, 80, 1.25)
                )
                MelodyStyle.VDM_FX_2 -> listOf(
                    Note(1174.66, 160, 40, 1.25), Note(880.00, 160, 40, 1.25),
                    Note(659.25, 180, 45, 1.25), Note(523.25, 480, 80, 1.30)
                )
                MelodyStyle.VDM_FX_3 -> listOf(
                    Note(1760.00, 100, 30, 1.30), Note(1320.00, 100, 30, 1.30),
                    Note(987.77, 130, 40, 1.30), Note(659.25, 420, 80, 1.35)
                )
                MelodyStyle.VDM_FX_4 -> listOf(
                    Note(1046.50, 150, 35, 1.30), Note(783.99, 150, 35, 1.30),
                    Note(659.25, 170, 40, 1.30), Note(440.00, 460, 80, 1.35)
                )
                else -> listOf(
                    Note(880.00, 230, 55, 1.25), Note(659.25, 230, 55, 1.25),
                    Note(523.25, 440, 80, 1.28)
                )
            }

            AlertKind.SHIFT_END -> when (style) {
                MelodyStyle.VDM_FX_1 -> listOf(
                    Note(783.99, 110, 30, 1.25), Note(1046.50, 110, 30, 1.25),
                    Note(1318.51, 110, 30, 1.25), Note(1567.98, 180, 40, 1.30),
                    Note(2093.00, 520, 90, 1.35)
                )
                MelodyStyle.VDM_FX_2 -> listOf(
                    Note(587.33, 150, 35, 1.25), Note(783.99, 150, 35, 1.25),
                    Note(987.77, 180, 40, 1.30), Note(1174.66, 560, 90, 1.35)
                )
                MelodyStyle.VDM_FX_3 -> listOf(
                    Note(880.00, 100, 30, 1.30), Note(1174.66, 100, 30, 1.30),
                    Note(1480.00, 130, 35, 1.32), Note(1760.00, 240, 45, 1.35),
                    Note(2200.00, 500, 85, 1.38)
                )
                MelodyStyle.VDM_FX_4 -> listOf(
                    Note(523.25, 140, 30, 1.30), Note(659.25, 140, 30, 1.30),
                    Note(783.99, 160, 35, 1.32), Note(1046.50, 220, 45, 1.35),
                    Note(1318.51, 600, 90, 1.40)
                )
                else -> listOf(
                    Note(523.25, 200, 40), Note(659.25, 200, 40),
                    Note(783.99, 200, 40), Note(987.77, 240, 45), Note(1046.50, 600, 80)
                )
            }

            AlertKind.PRE_ALERT -> listOf(
                Note(1174.66, 95, 55, 1.05), Note(1567.98, 120, 40, 1.05)
            )
        }
    }

    private fun synthesizeSequence(
        notes: List<Note>,
        style: MelodyStyle,
        volume: Float,
    ): ShortArray {
        val sampleRate = SAMPLE_RATE
        val totalMs = notes.sumOf { it.durationMs + it.pauseAfterMs } + 100
        val totalSamples = (totalMs * sampleRate) / 1000
        val buffer = ShortArray(totalSamples)
        var cursor = 0

        val isLoudStyle = style.isLoud
        val masterGain = if (isLoudStyle) 0.99 else 0.84

        for (note in notes) {
            val noteSamples = (note.durationMs * sampleRate) / 1000
            val pauseSamples = (note.pauseAfterMs * sampleRate) / 1000
            for (i in 0 until noteSamples) {
                if (cursor >= totalSamples) break
                val t = i.toDouble() / sampleRate
                val progress = i.toDouble() / noteSamples.coerceAtLeast(1)

                val attack = if (t < 0.003) t / 0.003 else 1.0
                val decay = when (style) {
                    MelodyStyle.SEIKO,
                    MelodyStyle.TRIPLE_BEEP,
                    MelodyStyle.SIREN -> if (progress > 0.92) (1.0 - progress) / 0.08 else 1.0
                    MelodyStyle.VDM_FX_1 -> exp(-3.2 * progress)
                    MelodyStyle.VDM_FX_2 -> exp(-4.2 * progress)
                    MelodyStyle.VDM_FX_3 -> if (progress > 0.90) (1.0 - progress) / 0.10 else 1.0
                    MelodyStyle.VDM_FX_4 -> (1.0 - progress * 0.40) * (if (progress > 0.88) (1.0 - progress) / 0.12 else 1.0)
                    else -> if (progress > 0.88) (1.0 - progress) / 0.12 else 1.0
                }

                val wave = when (style) {
                    MelodyStyle.SEIKO -> {
                        val s1 = sin(2 * PI * note.freqHz * t)
                        val s3 = sin(2 * PI * note.freqHz * 3.0 * t)
                        val s5 = sin(2 * PI * note.freqHz * 5.0 * t)
                        0.76 * s1 + 0.28 * s3 + 0.14 * s5
                    }
                    MelodyStyle.SIREN ->
                        0.72 * sin(2 * PI * note.freqHz * t) +
                            0.36 * sin(2 * PI * note.freqHz * 2.0 * t) +
                            0.24 * sin(2 * PI * note.freqHz * 3.0 * t)
                    MelodyStyle.TRIPLE_BEEP ->
                        0.74 * sin(2 * PI * note.freqHz * t) +
                            0.36 * sin(2 * PI * note.freqHz * 2.0 * t) +
                            0.22 * sin(2 * PI * note.freqHz * 3.0 * t)
                    MelodyStyle.VDM_FX_1 ->
                        0.68 * sin(2 * PI * note.freqHz * t) +
                            0.24 * sin(2 * PI * note.freqHz * 2.0 * t) * exp(-4.0 * progress) +
                            0.14 * sin(2 * PI * note.freqHz * 3.0 * t) * exp(-6.5 * progress)
                    MelodyStyle.VDM_FX_2 ->
                        0.74 * sin(2 * PI * note.freqHz * t) +
                            0.22 * sin(2 * PI * note.freqHz * 3.0 * t) * exp(-7.0 * progress) +
                            0.12 * sin(2 * PI * note.freqHz * 4.0 * t) * exp(-9.0 * progress)
                    MelodyStyle.VDM_FX_3 ->
                        0.70 * sin(2 * PI * note.freqHz * t) +
                            0.35 * sin(2 * PI * note.freqHz * 2.0 * t) +
                            0.20 * sin(2 * PI * note.freqHz * 3.0 * t)
                    MelodyStyle.VDM_FX_4 ->
                        0.58 * sin(2 * PI * note.freqHz * t) +
                            0.34 * sin(2 * PI * note.freqHz * 1.5 * t) +
                            0.24 * sin(2 * PI * note.freqHz * 2.0 * t) +
                            0.16 * sin(2 * PI * note.freqHz * 3.0 * t)
                    else ->
                        0.66 * sin(2 * PI * note.freqHz * t) +
                            0.34 * sin(2 * PI * note.freqHz * 2.0 * t) +
                            0.22 * sin(2 * PI * note.freqHz * 3.0 * t)
                }

                // Soft tanh limiter gives loud alarms maximum perceived SPL without harsh digital clipping
                val driven = wave * attack * decay * note.gain * volume * (if (isLoudStyle) 1.85 else 1.15)
                val limited = tanh(driven) * masterGain
                val sampleVal = (limited * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                buffer[cursor++] = sampleVal.toShort()
            }
            cursor += pauseSamples
        }
        return buffer
    }

    private fun createAudioTrack(bufferSamples: Int): AudioTrack {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBuf, minOf(bufferSamples * 2, 16384)))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun triggerVibration(kind: AlertKind) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() != true) return

        val pattern = when (kind) {
            AlertKind.WORK_START -> longArrayOf(0, 260, 90, 260)
            AlertKind.REST_START -> longArrayOf(0, 380, 110, 280)
            AlertKind.SHIFT_END -> longArrayOf(0, 260, 90, 260, 90, 420)
            AlertKind.PRE_ALERT -> longArrayOf(0, 110, 70, 110)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44100
        const val LOUD_BOOST_MB = 1000 // +10 dB via Android LoudnessEnhancer
    }
}
