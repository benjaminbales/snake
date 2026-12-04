package com.benbales.snake

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

/**
 * A tiny retro synth: square-wave music plus blip sound effects, all generated in code
 * and mixed on one background thread into a streaming AudioTrack. No audio files.
 */
class Chiptune {
    @Volatile var musicOn = true
    @Volatile var sfxOn = true
    /** Music only plays while a game is actually running. */
    @Volatile var playing = false

    private val rate = 22050
    @Volatile private var running = false
    private var thread: Thread? = null

    // Current sound effect (replaced by newer ones).
    @Volatile private var sfx: FloatArray? = null
    private var sfxPos = 0

    // Original 4-bar loop in A minor, eighth notes. MIDI note numbers, 0 = rest.
    private val lead = intArrayOf(
        69, 0, 72, 69, 76, 0, 74, 72,
        71, 0, 67, 71, 74, 0, 72, 71,
        69, 72, 76, 81, 79, 76, 74, 72,
        71, 74, 71, 67, 69, 0, 0, 0,
    )
    private val bass = intArrayOf(45, 57, 43, 55, 41, 53, 40, 52) // one per quarter-bar pair
    private val eighth = (rate * 0.18).toInt() // ~167 BPM

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "chiptune").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        thread?.join(500)
        thread = null
    }

    fun eat() = play(tones(listOf(880.0 to 0.05, 1318.5 to 0.07), duty = 0.5, vol = 0.35f))
    fun gameOver() = play(tones(listOf(440.0 to 0.13, 370.0 to 0.13, 311.1 to 0.13, 261.6 to 0.3), duty = 0.5, vol = 0.35f))
    fun begin() = play(tones(listOf(659.3 to 0.06, 987.8 to 0.08), duty = 0.25, vol = 0.3f))

    private fun play(buf: FloatArray) {
        if (!sfxOn) return
        sfxPos = 0
        sfx = buf
    }

    private fun tones(notes: List<Pair<Double, Double>>, duty: Double, vol: Float): FloatArray {
        val out = ArrayList<Float>()
        for ((freq, secs) in notes) {
            val n = (secs * rate).toInt()
            for (i in 0 until n) {
                val phase = (i * freq / rate) % 1.0
                val env = 1f - i.toFloat() / n * 0.6f
                out.add((if (phase < duty) vol else -vol) * env)
            }
        }
        return out.toFloatArray()
    }

    private fun midiToHz(note: Int) = 440.0 * 2.0.pow((note - 69) / 12.0)

    private fun loop() {
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(max(minBuf, 4096))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track.play()

        val chunk = ShortArray(512)
        var t = 0L // music sample clock
        while (running) {
            for (i in chunk.indices) {
                var s = 0f
                if (musicOn && playing) {
                    val step = ((t / eighth) % lead.size).toInt()
                    val inNote = (t % eighth).toFloat() / eighth
                    val note = lead[step]
                    if (note != 0 && inNote < 0.85f) {
                        val ph = (t * midiToHz(note) / rate) % 1.0
                        s += (if (ph < 0.25) 0.12f else -0.12f) * (1f - inNote * 0.5f)
                    }
                    val b = bass[(step / 4) % bass.size]
                    val bph = (t * midiToHz(b) / rate) % 1.0
                    s += ((4 * abs(bph - 0.5) - 1) * 0.18).toFloat() // triangle bass
                    t++
                }
                val fx = sfx
                if (fx != null) {
                    if (sfxPos < fx.size) s += fx[sfxPos++] else sfx = null
                }
                chunk[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
            }
            track.write(chunk, 0, chunk.size)
        }
        track.stop()
        track.release()
    }

}
