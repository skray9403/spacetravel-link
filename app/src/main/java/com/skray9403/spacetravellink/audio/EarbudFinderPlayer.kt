package com.skray9403.spacetravellink.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

enum class FinderChannel(val label: String) {
    LEFT("Left"),
    BOTH("Both"),
    RIGHT("Right"),
}

/**
 * Zero-idle-overhead stereo locator chirp generator (Find My Earbuds).
 * Uses caller's CoroutineScope and allocates AudioTrack only while actively ringing.
 */
class EarbudFinderPlayer {
    private var playJob: Job? = null

    private val _isRinging = MutableStateFlow(false)
    val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

    private val _activeChannel = MutableStateFlow(FinderChannel.BOTH)
    val activeChannel: StateFlow<FinderChannel> = _activeChannel.asStateFlow()

    fun start(scope: CoroutineScope, channel: FinderChannel, maxDurationSeconds: Int = 30) {
        stop()
        _activeChannel.value = channel
        _isRinging.value = true

        playJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 44_100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(sampleRate / 5 * 4)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val leftGain = if (channel == FinderChannel.RIGHT) 0f else 1f
            val rightGain = if (channel == FinderChannel.LEFT) 0f else 1f
            val framesPerChunk = sampleRate / 10
            val pcm = ShortArray(framesPerChunk * 2)
            var globalSample = 0L
            val maxSamples = maxDurationSeconds.toLong() * sampleRate

            try {
                track.play()
                while (isActive && globalSample < maxSamples) {
                    for (i in 0 until framesPerChunk) {
                        val t = (globalSample + i).toDouble() / sampleRate
                        val ramp = min(1.0, 0.35 + (t / 6.0) * 0.65)
                        val cyclePos = t % 0.80
                        val env = when {
                            cyclePos < 0.11 -> sin(PI * (cyclePos / 0.11))
                            cyclePos in 0.16..0.27 -> sin(PI * ((cyclePos - 0.16) / 0.11))
                            else -> 0.0
                        }
                        val sample = if (env > 0.0) {
                            val freq = if (cyclePos < 0.14) 2480.0 else 3120.0
                            val tone = sin(2.0 * PI * freq * t) * 0.72 + sin(2.0 * PI * (freq * 1.5) * t) * 0.28
                            (tone * env * ramp * 28_000.0).toInt().coerceIn(-32_767, 32_767)
                        } else {
                            0
                        }
                        pcm[i * 2] = (sample * leftGain).toInt().toShort()
                        pcm[i * 2 + 1] = (sample * rightGain).toInt().toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                    globalSample += framesPerChunk
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track.pause()
                    track.flush()
                    track.release()
                } catch (_: Throwable) {}
                _isRinging.value = false
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        _isRinging.value = false
    }
}
