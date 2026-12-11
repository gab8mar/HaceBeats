package com.hacebeats.studio.audio

import android.app.ActivityManager
import android.content.Context

data class DevicePerformanceProfile(
    val totalRamMb: Long,
    val isLowRamDevice: Boolean,
    val maxPolyphony: Int,
    val tierLabel: String
)

/**
 * Ajusta dinámicamente la polifonía máxima (16 a 64 voces) según la RAM del dispositivo
 * para garantizar audio sin cortes en teléfonos Android modestos (RFD-001 Sección 4).
 */
object DevicePerformanceOptimizer {

    fun detectAndApply(context: Context): DevicePerformanceProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        val isLowRam = am?.isLowRamDevice == true || totalMb <= 2200L

        val (polyphony, tier) = when {
            isLowRam -> 16 to "Gama Baja (Eco 16 voces)"
            totalMb <= 4200L -> 32 to "Gama Media (32 voces)"
            else -> 64 to "Gama Alta (64 voces)"
        }

        NativeAudioBridge.setMaxPolyphony(polyphony)
        return DevicePerformanceProfile(
            totalRamMb = totalMb,
            isLowRamDevice = isLowRam,
            maxPolyphony = polyphony,
            tierLabel = tier
        )
    }
}
