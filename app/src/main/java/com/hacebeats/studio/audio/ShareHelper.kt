package com.hacebeats.studio.audio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.io.File

/**
 * Expone el MP3 exportado vía FileProvider y prioriza compartir directo a WhatsApp
 * con fallback automático al selector estándar de Android (RFD-001 Sección 3.6).
 */
object ShareHelper {

    fun shareMp3(context: Context, mp3File: File, preferWhatsApp: Boolean): String {
        if (!mp3File.exists()) {
            return "El archivo MP3 no existe aún"
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            mp3File
        )

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/mpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Beat creado con HaceBeats")
            putExtra(Intent.EXTRA_TEXT, "Escucha este beat producido en HaceBeats")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (preferWhatsApp) {
            val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
            for (pkg in waPackages) {
                if (isPackageInstalled(context, pkg)) {
                    val waIntent = Intent(baseIntent).setPackage(pkg)
                    try {
                        context.startActivity(waIntent)
                        return "Abriendo WhatsApp para enviar ${mp3File.name}"
                    } catch (_: ActivityNotFoundException) {
                        // Continuar a fallback
                    }
                }
            }
        }

        val chooser = Intent.createChooser(baseIntent, "Compartir beat MP3").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return "Abriendo selector de Android para ${mp3File.name}"
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES)
            true
        } catch (_: Exception) {
            false
        }
    }
}
