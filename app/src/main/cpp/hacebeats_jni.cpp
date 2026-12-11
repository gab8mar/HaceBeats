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

JNIEXPORT jboolean JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeStartOutputRecording(
        JNIEnv* env,
        jobject /* this */,
        jstring filePath) {
    if (filePath == nullptr) return JNI_FALSE;
    const char* raw = env->GetStringUTFChars(filePath, nullptr);
    if (raw == nullptr) return JNI_FALSE;
    const std::string path(raw);
    env->ReleaseStringUTFChars(filePath, raw);
    return getEngine().startOutputRecording(path) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlong JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeStopOutputRecording(
        JNIEnv* /* env */,
        jobject /* this */) {
    return static_cast<jlong>(getEngine().stopOutputRecording());
}

JNIEXPORT jboolean JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeLoadAudioTrack(
        JNIEnv* env,
        jobject /* this */,
        jint trackId,
        jstring filePath,
        jfloat volume,
        jboolean muted) {
    if (filePath == nullptr) return JNI_FALSE;
    const char* raw = env->GetStringUTFChars(filePath, nullptr);
    if (raw == nullptr) return JNI_FALSE;
    const std::string path(raw);
    env->ReleaseStringUTFChars(filePath, raw);
    return getEngine().loadAudioTrack(
        static_cast<int32_t>(trackId),
        path,
        static_cast<float>(volume),
        muted == JNI_TRUE) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeRemoveAudioTrack(
        JNIEnv* /* env */,
        jobject /* this */,
        jint trackId) {
    getEngine().removeAudioTrack(static_cast<int32_t>(trackId));
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeClearAudioTracks(
        JNIEnv* /* env */,
        jobject /* this */) {
    getEngine().clearAudioTracks();
}

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeSetTracksPlaying(
        JNIEnv* /* env */,
        jobject /* this */,
        jboolean playing,
        jboolean resetPosition) {
    getEngine().setTracksPlaying(playing == JNI_TRUE, resetPosition == JNI_TRUE);
}

}  // extern "C"
