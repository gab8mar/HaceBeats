package com.hacebeats.studio.audio

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import de.sciss.jump3r.Main
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class Mp3ExportResult(
    val shareFile: File,
    val publicDisplayPath: String,
    val bitrateKbps: Int,
    val durationSec: Double
)

/**
 * Codifica mezcla PCM16 estéreo a MP3 real (128 / 192 / 320 kbps) usando LAME (jump3r)
 * y guarda en carpeta pública Music/HaceBeats + copia en cacheDir/exports para FileProvider.
 */
object LameMp3Encoder {

    fun encodeAndSave(
        context: Context,
        pcm: OfflineMixRenderer.StereoPcm16,
        bitrateKbps: Int,
        projectName: String
    ): Result<Mp3ExportResult> = runCatching {
        val validBitrate = when (bitrateKbps) {
            128, 192, 320 -> bitrateKbps
            else -> 192
        }

        val exportCacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = projectName
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "hacebeats_mix" }
        val timestamp = System.currentTimeMillis() / 1000L
        val fileName = "${safeName}_${validBitrate}k_$timestamp.mp3"

        val tempWav = File(exportCacheDir, "${safeName}_tmp_$timestamp.wav")
        val shareMp3 = File(exportCacheDir, fileName)

        writeStereoWav(tempWav, pcm)

        val exitCode = Main().run(
            arrayOf(
                "-b", validBitrate.toString(),
                "--silent",
                tempWav.absolutePath,
                shareMp3.absolutePath
            )
        )
        tempWav.delete()

        if (exitCode != 0 || !shareMp3.exists() || shareMp3.length() < 128L) {
            throw IllegalStateException("LAME finalizó con código $exitCode")
        }

        val publicPath = saveToPublicMusicFolder(context, shareMp3, fileName)
        val durationSec = pcm.frameCount.toDouble() / OfflineMixRenderer.SAMPLE_RATE.toDouble()

        Mp3ExportResult(
            shareFile = shareMp3,
            publicDisplayPath = publicPath,
            bitrateKbps = validBitrate,
            durationSec = durationSec
        )
    }

    private fun writeStereoWav(wavFile: File, pcm: OfflineMixRenderer.StereoPcm16) {
        val frames = pcm.frameCount
        val dataBytes = frames * 4
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataBytes)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1.toShort())
            putShort(2.toShort())
            putInt(OfflineMixRenderer.SAMPLE_RATE)
            putInt(OfflineMixRenderer.SAMPLE_RATE * 4)
            putShort(4.toShort())
            putShort(16.toShort())
            put("data".toByteArray())
            putInt(dataBytes)
        }.array()

        FileOutputStream(wavFile).use { fos ->
            fos.write(header)
            val chunkFrames = 4096
            val buf = ByteBuffer.allocate(chunkFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
            var idx = 0
            while (idx < frames) {
                val count = minOf(chunkFrames, frames - idx)
                buf.clear()
                for (i in 0 until count) {
                    buf.putShort(pcm.left[idx + i])
                    buf.putShort(pcm.right[idx + i])
                }
                fos.write(buf.array(), 0, count * 4)
                idx += count
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun saveToPublicMusicFolder(context: Context, sourceMp3: File, fileName: String): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/HaceBeats")
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceMp3.inputStream().use { inp -> inp.copyTo(out) }
                }
                "Music/HaceBeats/$fileName"
            } else {
                sourceMp3.absolutePath
            }
        } else {
            val musicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "HaceBeats"
            )
            runCatching {
                musicDir.mkdirs()
                val dest = File(musicDir, fileName)
                sourceMp3.copyTo(dest, overwrite = true)
                "Music/HaceBeats/$fileName"
            }.getOrElse { sourceMp3.absolutePath }
        }
    }
}
