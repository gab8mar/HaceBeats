#include "OboeAudioEngine.h"

#include <jni.h>
#include <memory>
#include <string>

namespace {

hacebeats::OboeAudioEngine& getEngine() {
    static hacebeats::OboeAudioEngine engine;
    return engine;
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeStartEngine(
        JNIEnv* /* env */,
        jobject /* this */) {
    return getEngine().start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeStopEngine(
        JNIEnv* /* env */,
        jobject /* this */) {
    getEngine().stop();
}

JNIEXPORT jboolean JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeIsRunning(
        JNIEnv* /* env */,
        jobject /* this */) {
    return getEngine().isRunning() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeTriggerDrum(
        JNIEnv* /* env */,
        jobject /* this */,
        jint drumId,
        jfloat velocity) {
    getEngine().triggerDrum(static_cast<int>(drumId), static_cast<float>(velocity));
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeNoteOn(
        JNIEnv* /* env */,
        jobject /* this */,
        jint midiNote,
        jfloat velocity,
        jint program) {
    getEngine().noteOn(static_cast<int>(midiNote), static_cast<float>(velocity), static_cast<int>(program));
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeNoteOff(
        JNIEnv* /* env */,
        jobject /* this */,
        jint midiNote) {
    getEngine().noteOff(static_cast<int>(midiNote));
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeAllNotesOff(
        JNIEnv* /* env */,
        jobject /* this */) {
    getEngine().allNotesOff();
}

JNIEXPORT jboolean JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeLoadSoundFont(
        JNIEnv* env,
        jobject /* this */,
        jstring filePath) {
    if (filePath == nullptr) {
        return JNI_FALSE;
    }
    const char* rawPath = env->GetStringUTFChars(filePath, nullptr);
    if (rawPath == nullptr) {
        return JNI_FALSE;
    }
    const std::string path(rawPath);
    env->ReleaseStringUTFChars(filePath, rawPath);
    return getEngine().loadSoundFont(path) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeSetMasterGain(
        JNIEnv* /* env */,
        jobject /* this */,
        jfloat gain) {
    getEngine().setMasterGain(static_cast<float>(gain));
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeSetMaxPolyphony(
        JNIEnv* /* env */,
        jobject /* this */,
        jint maxVoices) {
    getEngine().setMaxPolyphony(static_cast<int>(maxVoices));
}

JNIEXPORT jint JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeGetActiveVoices(
        JNIEnv* /* env */,
        jobject /* this */) {
    return static_cast<jint>(getEngine().getActiveVoices());
}

JNIEXPORT jstring JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeGetEngineInfo(
        JNIEnv* env,
        jobject /* this */) {
    const std::string status = getEngine().getEngineStatusString();
    return env->NewStringUTF(status.c_str());
}

}  // extern "C"
