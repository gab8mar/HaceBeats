package com.hacebeats.studio.audio

/**
 * Puente JNI inicial hacia el motor de audio nativo C++17.
 * En Fase 2 se enlazara Google Oboe y el sintetizador SoundFont.
 */
object NativeAudioBridge {
    private val libraryLoaded: Boolean = try {
        System.loadLibrary("hacebeats_audio")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    private external fun nativeGetEngineInfo(): String

    fun getEngineInfo(): String {
        return if (libraryLoaded) {
            nativeGetEngineInfo()
        } else {
            "C++17 NDK pendiente"
        }
    }
}
