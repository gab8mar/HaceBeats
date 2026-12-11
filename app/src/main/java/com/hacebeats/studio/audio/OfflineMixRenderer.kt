package com.hacebeats.studio.audio

import com.hacebeats.studio.data.db.AudioTrackEntity
import com.hacebeats.studio.data.db.ChannelEntity
import com.hacebeats.studio.data.db.MidiNoteEntity
import com.hacebeats.studio.data.db.ProjectEntity
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Renderizador offline completo (fuera de tiempo real) para evitar cortes en gama baja.
 * Mezcla Step Sequencer + Piano Roll + Pistas de Audio WAV (incluyendo tomas REC de piano).
 */
object OfflineMixRenderer {
    const val SAMPLE_RATE = 44100
    private const val TWO_PI = (2.0 * PI).toFloat()

    data class StereoPcm16(
        val left: ShortArray,
        val right: ShortArray,
        val frameCount: Int
    )

    fun renderProject(
        project: ProjectEntity,
        channels: List<ChannelEntity>,
        midiNotes: List<MidiNoteEntity>,
        audioTracks: List<AudioTrackEntity>
    ): StereoPcm16 {
        val bpm = project.bpm.coerceIn(60, 200)
        val stepCount = if (project.stepCount == 32) 32 else 16
        val stepSec = 60.0 / (bpm * 4.0)
        val cycleSec = stepCount * stepSec

        val maxTrackSec = audioTracks
            .filter { !it.muted && File(it.filePath).exists() }
            .maxOfOrNull { it.durationMs / 1000.0 } ?: 0.0

        val targetSec = max(cycleSec * 2.0, maxTrackSec).coerceIn(4.0, 120.0)
        val totalFrames = (targetSec * SAMPLE_RATE).toInt()
        val mixL = FloatArray(totalFrames)
        val mixR = FloatArray(totalFrames)

        // 1. Renderizar canales del Step Sequencer y notas MIDI del Piano Roll en ciclos
        val anySolo = channels.any { it.solo }
        val cycleCount = max(1, (targetSec / cycleSec).toInt() + 1)

        for (cycle in 0 until cycleCount) {
            val cycleOffsetSec = cycle * cycleSec
            if (cycleOffsetSec >= targetSec) break

            for (step in 0 until stepCount) {
                val swingOffset = if (step % 2 == 1) project.swing * 0.45 * stepSec else 0.0
                val eventSec = cycleOffsetSec + step * stepSec + swingOffset
                if (eventSec >= targetSec) break
                val startFrame = (eventSec * SAMPLE_RATE).toInt()

                channels.forEach { ch ->
                    val audible = if (anySolo) ch.solo else !ch.muted
                    val active = step < ch.stepsMask.length && ch.stepsMask[step] == '1'
                    if (audible && active) {
                        if (ch.drumId != null) {
                            mixDrumInto(mixL, mixR, startFrame, ch.drumId, ch.volume)
                        } else if (ch.midiNote != null) {
                            mixNoteInto(mixL, mixR, startFrame, ch.midiNote, ch.volume, program = 1, durSec = stepSec * 0.9)
                        }
                    }
                }

                midiNotes.filter { it.startStep == step }.forEach { note ->
                    val noteDur = (note.durationSteps * stepSec * 0.95).coerceIn(0.12, 1.4)
                    mixNoteInto(mixL, mixR, startFrame, note.midiNote, note.velocity, note.program, noteDur)
                }
            }
        }

        // 2. Mezclar todas las pistas de audio guardadas (tomas de piano REC, voz, remix)
        audioTracks.filter { !it.muted }.forEach { track ->
            val file = File(track.filePath)
            if (file.exists()) {
                mixWavTrackInto(mixL, mixR, file, track.volume)
            }
        }

        // 3. Soft-clipping y conversión PCM 16-bit estéreo
        val outL = ShortArray(totalFrames)
        val outR = ShortArray(totalFrames)
        for (i in 0 until totalFrames) {
            val l = tanh(mixL[i].toDouble()).toFloat().coerceIn(-1f, 1f)
            val r = tanh(mixR[i].toDouble()).toFloat().coerceIn(-1f, 1f)
            outL[i] = (l * 32767f).toInt().toShort()
            outR[i] = (r * 32767f).toInt().toShort()
        }

        return StereoPcm16(outL, outR, totalFrames)
    }

    private fun mixDrumInto(mixL: FloatArray, mixR: FloatArray, startFrame: Int, drumId: Int, volume: Float) {
        val durSec = when (drumId) {
            0 -> 0.42
            1 -> 0.24
            2 -> 0.09
            else -> 0.26
        }
        val len = min((durSec * SAMPLE_RATE).toInt(), mixL.size - startFrame)
        if (len <= 0) return

        var phase = 0f
        var rng = 0x13579BDFu xor (drumId.toUInt() * 7919u)
        var prevNoise = 0f
        val dt = 1f / SAMPLE_RATE

        for (i in 0 until len) {
            val t = i * dt
            val sample = when (drumId) {
                0 -> {
                    val f = 46f + 110f * exp(-t * 28f)
                    phase = (phase + TWO_PI * f * dt) % TWO_PI
                    (sin(phase) * exp(-t * 7.5f) + sin(phase * 3.1f) * exp(-t * 95f) * 0.25f) * 0.85f
                }
                1 -> {
                    rng = xorshift(rng)
                    val noise = ((rng and 0xFFFFu).toFloat() / 32767.5f) - 1f
                    phase = (phase + TWO_PI * (185f + 50f * exp(-t * 45f)) * dt) % TWO_PI
                    (sin(phase) * exp(-t * 18f) * 0.55f + noise * exp(-t * 14f) * 0.60f) * 0.75f
                }
                2 -> {
                    rng = xorshift(rng)
                    val raw = ((rng and 0xFFFFu).toFloat() / 32767.5f) - 1f
                    val hp = raw - prevNoise
                    prevNoise = raw
                    hp * exp(-t * 46f) * 0.48f
                }
                else -> {
                    rng = xorshift(rng)
                    val raw = ((rng and 0xFFFFu).toFloat() / 32767.5f) - 1f
                    val hp = raw - 0.65f * prevNoise
                    prevNoise = raw
                    val env = when {
                        t < 0.010f -> 1f
                        t < 0.021f -> exp(-(t - 0.010f) * 120f) + 0.8f
                        t < 0.034f -> exp(-(t - 0.021f) * 120f) + 0.75f
                        else -> exp(-(t - 0.034f) * 16f) * 0.7f
                    }
                    hp * env * 0.55f
                }
            } * volume

            mixL[startFrame + i] += sample
            mixR[startFrame + i] += sample
        }
    }

    private fun mixNoteInto(
        mixL: FloatArray,
        mixR: FloatArray,
        startFrame: Int,
        midiNote: Int,
        velocity: Float,
        program: Int,
        durSec: Double
    ) {
        val totalSec = durSec + 0.18
        val len = min((totalSec * SAMPLE_RATE).toInt(), mixL.size - startFrame)
        if (len <= 0) return

        val freq = (440.0 * 2.0.pow((midiNote - 69) / 12.0)).toFloat()
        val dt = 1f / SAMPLE_RATE
        var phase = 0f
        var phase2 = 0f
        val relStart = (durSec * SAMPLE_RATE).toInt()
        val pan = (0.5f + ((midiNote - 64) * 0.008f).coerceIn(-0.18f, 0.18f))
        val gainL = (1f - pan) * 1.414f * velocity
        val gainR = pan * 1.414f * velocity

        for (i in 0 until len) {
            val t = i * dt
            val env = when {
                t < 0.006f -> t / 0.006f
                i < relStart -> exp(-t * if (program == 0) 2.5f else 0.8f)
                else -> {
                    val relT = (i - relStart) * dt
                    (exp(-(relStart * dt) * 2.0f) * (1f - (relT / 0.18f))).coerceAtLeast(0f)
                }
            }
            phase = (phase + TWO_PI * freq * dt) % TWO_PI
            val osc = when (program) {
                1 -> sin(phase) + sin(phase * 2f) * 0.22f
                2 -> {
                    phase2 = (phase2 + TWO_PI * (freq * 1.006f) * dt) % TWO_PI
                    val s1 = (phase / TWO_PI) * 2f - 1f
                    val s2 = (phase2 / TWO_PI) * 2f - 1f
                    (s1 + s2) * 0.28f
                }
                else -> {
                    val b = exp(-t * 4.5f)
                    (sin(phase) + sin(phase * 2f) * 0.42f * (0.35f + 0.65f * b) + sin(phase * 3f) * 0.20f * b) * 0.48f
                }
            }
            val s = osc * env
            mixL[startFrame + i] += s * gainL
            mixR[startFrame + i] += s * gainR
        }
    }

    private fun mixWavTrackInto(mixL: FloatArray, mixR: FloatArray, wavFile: File, volume: Float) {
        runCatching {
            val bytes = RandomAccessFile(wavFile, "r").use { raf ->
                val len = raf.length().toInt().coerceAtMost(64 * 1024 * 1024)
                ByteArray(len).also { raf.readFully(it) }
            }
            if (bytes.size < 44) return

            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            if (String(bytes, 0, 4) != "RIFF" || String(bytes, 8, 4) != "WAVE") return

            var pos = 12
            var channels = 2
            var sampleRate = SAMPLE_RATE
            var dataStart = 0
            var dataSize = 0
            while (pos + 8 <= bytes.size) {
                val id = String(bytes, pos, 4)
                val size = bb.getInt(pos + 4)
                val chunkStart = pos + 8
                if (chunkStart + size > bytes.size) break
                if (id == "fmt " && size >= 16) {
                    channels = bb.getShort(chunkStart + 2).toInt()
                    sampleRate = bb.getInt(chunkStart + 4)
                } else if (id == "data") {
                    dataStart = chunkStart
                    dataSize = size
                }
                pos = chunkStart + size + (size and 1)
            }

            if (dataSize <= 0 || channels !in 1..2 || sampleRate <= 0) return
            val bytesPerFrame = channels * 2
            val srcFrames = dataSize / bytesPerFrame
            if (srcFrames <= 1) return

            val ratio = sampleRate.toDouble() / SAMPLE_RATE.toDouble()
            val maxDst = min(mixL.size, (srcFrames / ratio).toInt())
            val inv32768 = 1f / 32768f

            for (i in 0 until maxDst) {
                val srcPos = i * ratio
                val idx = min(srcPos.toInt(), srcFrames - 1)
                val byteOff = dataStart + idx * bytesPerFrame
                val l = bb.getShort(byteOff).toFloat() * inv32768
                val r = if (channels == 2) bb.getShort(byteOff + 2).toFloat() * inv32768 else l
                mixL[i] += l * volume
                mixR[i] += r * volume
            }
        }
    }

    private fun xorshift(state: UInt): UInt {
        var x = if (state == 0u) 0x12345678u else state
        x = x xor (x shl 13)
        x = x xor (x shr 17)
        x = x xor (x shl 5)
        return x
    }
}
