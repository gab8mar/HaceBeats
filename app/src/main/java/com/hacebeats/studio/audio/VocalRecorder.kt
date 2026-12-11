package com.hacebeats.studio.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Grabador de micrófono en PCM 16-bit mono 44.1kHz a archivo WAV local.
 */
class VocalRecorder {
    private val recording = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private var outputFile: File? = null
    private var recordedSamples: Long = 0L

    val isRecording: Boolean
        get() = recording.get()

    @SuppressLint("MissingPermission")
    fun start(targetWavFile: File): Boolean {
        if (recording.get()) return false
        val sampleRate = 44100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            return false
        }

        targetWavFile.parentFile?.mkdirs()
        outputFile = targetWavFile
        recordedSamples = 0L
        recording.set(true)

        workerThread = Thread {
            val raf = RandomAccessFile(targetWavFile, "rw")
            raf.setLength(0L)
            raf.write(ByteArray(44)) // placeholder header WAV

            val shortBuf = ShortArray(minBuf / 2)
            val byteBuf = ByteBuffer.allocate(shortBuf.size * 2).order(ByteOrder.LITTLE_ENDIAN)

            try {
                audioRecord.startRecording()
                while (recording.get()) {
                    val read = audioRecord.read(shortBuf, 0, shortBuf.size)
                    if (read > 0) {
                        byteBuf.clear()
                        for (i in 0 until read) {
                            byteBuf.putShort(shortBuf[i])
                        }
                        raf.write(byteBuf.array(), 0, read * 2)
                        recordedSamples += read
                    }
                }
            } finally {
                runCatching { audioRecord.stop() }
                audioRecord.release()
                val dataBytes = (recordedSamples * 2L).toInt()
                raf.seek(0L)
                raf.write(buildMonoWavHeader(dataBytes, sampleRate))
                raf.close()
            }
        }.apply { start() }

        return true
    }

    fun stop(): Pair<File?, Long> {
        if (!recording.get()) return Pair(null, 0L)
        recording.set(false)
        workerThread?.join(1500L)
        workerThread = null
        val durationMs = (recordedSamples * 1000L) / 44100L
        return Pair(outputFile, durationMs)
    }

    private fun buildMonoWavHeader(dataBytes: Int, sampleRate: Int): ByteArray {
        val buf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray())
        buf.putInt(36 + dataBytes)
        buf.put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray())
        buf.putInt(16)
        buf.putShort(1.toShort())
        buf.putShort(1.toShort()) // mono
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2)
        buf.putShort(2.toShort())
        buf.putShort(16.toShort())
        buf.put("data".toByteArray())
        buf.putInt(dataBytes)
        return buf.array()
    }
}
