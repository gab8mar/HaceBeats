# Keep JNI bridge methods for HaceBeats native audio engine
-keepclasseswithmembers class com.hacebeats.studio.audio.NativeAudioBridge {
    native <methods>;
}
