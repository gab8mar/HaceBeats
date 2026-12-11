package com.hacebeats.studio.audio

/**
 * Puente JNI hacia el motor de audio en tiempo real C++17 / Google Oboe.
 */
object NativeAudioBridge {
    private val libraryLoaded: Boolean = try {
        System.loadLibrary("hacebeats_audio")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    private external fun nativeStartEngine(): Boolean
    private external fun nativeStopEngine()
    private external fun nativeIsRunning(): Boolean
    private external fun nativeTriggerDrum(drumId: Int, velocity: Float)
    private external fun nativeNoteOn(midiNote: Int, velocity: Float, program: Int)
    private external fun nativeNoteOff(midiNote: Int)
    private external fun nativeAllNotesOff()
    private external fun nativeLoadSoundFont(filePath: String): Boolean
    private external fun nativeSetMasterGain(gain: Float)
    private external fun nativeSetMaxPolyphony(maxVoices: Int)
    private external fun nativeGetActiveVoices(): Int
    private external fun nativeGetEngineInfo(): String
    private external fun nativeStartOutputRecording(filePath: String): Boolean
    private external fun nativeStopOutputRecording(): Long
    private external fun nativeLoadAudioTrack(trackId: Int, filePath: String, volume: Float, muted: Boolean): Boolean
    private external fun nativeRemoveAudioTrack(trackId: Int)
    private external fun nativeClearAudioTracks()
    private external fun nativeSetTracksPlaying(playing: Boolean, resetPosition: Boolean)

    fun startEngine(): Boolean = if (libraryLoaded) nativeStartEngine() else false

    fun stopEngine() {
        if (libraryLoaded) nativeStopEngine()
    }

    fun isRunning(): Boolean = if (libraryLoaded) nativeIsRunning() else false

    fun triggerDrum(drumId: Int, velocity: Float = 1.0f) {
        if (libraryLoaded) nativeTriggerDrum(drumId, velocity)
    }

    fun noteOn(midiNote: Int, velocity: Float = 0.85f, program: Int = 0) {
        if (libraryLoaded) nativeNoteOn(midiNote, velocity, program)
    }

    fun noteOff(midiNote: Int) {
        if (libraryLoaded) nativeNoteOff(midiNote)
    }

    fun allNotesOff() {
        if (libraryLoaded) nativeAllNotesOff()
    }

    fun loadSoundFont(filePath: String): Boolean {
        return if (libraryLoaded) nativeLoadSoundFont(filePath) else false
    }

    fun setMasterVolume(volume: Float) {
        if (libraryLoaded) nativeSetMasterGain(volume)
    }

    fun setMaxPolyphony(maxVoices: Int) {
        if (libraryLoaded) nativeSetMaxPolyphony(maxVoices)
    }

    fun getActiveVoices(): Int = if (libraryLoaded) nativeGetActiveVoices() else 0

    fun getEngineInfo(): String {
        return if (libraryLoaded) {
            nativeGetEngineInfo()
        } else {
            "C++17 NDK no disponible"
        }
    }

    fun startOutputRecording(filePath: String): Boolean {
        return if (libraryLoaded) nativeStartOutputRecording(filePath) else false
    }

    fun stopOutputRecording(): Long {
        return if (libraryLoaded) nativeStopOutputRecording() else 0L
    }

    fun loadAudioTrack(trackId: Int, filePath: String, volume: Float = 1.0f, muted: Boolean = false): Boolean {
        return if (libraryLoaded) nativeLoadAudioTrack(trackId, filePath, volume, muted) else false
    }

    fun removeAudioTrack(trackId: Int) {
        if (libraryLoaded) nativeRemoveAudioTrack(trackId)
    }

    fun clearAudioTracks() {
        if (libraryLoaded) nativeClearAudioTracks()
    }

    fun setTracksPlaying(playing: Boolean, resetPosition: Boolean = false) {
        if (libraryLoaded) nativeSetTracksPlaying(playing, resetPosition)
    }
}
