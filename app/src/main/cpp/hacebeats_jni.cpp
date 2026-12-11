#include <jni.h>
#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeGetEngineInfo(
        JNIEnv* env,
        jobject /* this */) {
    const std::string info = "C++17 NDK Ready (Oboe en Fase 2)";
    return env->NewStringUTF(info.c_str());
}
