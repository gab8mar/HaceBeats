#include "OboeAudioEngine.h"
#include "RemixProcessor.h"
#include "SynthVoiceProcessor.h"
#include "YinPitchDetector.h"

#include <jni.h>
#include <memory>
#include <string>
#include <vector>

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

JNIEXPORT void JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeSetDspParams(
        JNIEnv* /* env */,
        jobject /* this */,
        jfloat eqLowDb,
        jfloat eqMidDb,
        jfloat eqHighDb,
        jfloat reverbMix,
        jfloat delayMix,
        jfloat compAmount,
        jfloat bitcrushMix,
        jfloat bpm) {
    hacebeats::DspParams p{};
    p.eqLowDb = eqLowDb;
    p.eqMidDb = eqMidDb;
    p.eqHighDb = eqHighDb;
    p.reverbMix = reverbMix;
    p.delayMix = delayMix;
    p.compAmount = compAmount;
    p.bitcrushMix = bitcrushMix;
    p.bpm = bpm;
    getEngine().setDspParams(p);
}

JNIEXPORT jintArray JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeExtractMidiFromWav(
        JNIEnv* env,
        jobject /* this */,
        jstring wavPath,
        jint bpm,
        jint maxSteps) {
    if (wavPath == nullptr) return env->NewIntArray(0);
    const char* raw = env->GetStringUTFChars(wavPath, nullptr);
    if (raw == nullptr) return env->NewIntArray(0);
    const std::string path(raw);
    env->ReleaseStringUTFChars(wavPath, raw);

    const auto notes = hacebeats::YinPitchDetector::extractMidiFromWav(
        path, static_cast<int>(bpm), static_cast<int>(maxSteps));

    std::vector<jint> packed;
    packed.reserve(notes.size() * 3);
    for (const auto& n : notes) {
        packed.push_back(n.midiNote);
        packed.push_back(n.startStep);
        packed.push_back(n.durationSteps);
    }

    jintArray result = env->NewIntArray(static_cast<jsize>(packed.size()));
    if (result != nullptr && !packed.empty()) {
        env->SetIntArrayRegion(result, 0, static_cast<jsize>(packed.size()), packed.data());
    }
    return result;
}

JNIEXPORT jboolean JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeRenderSynthVoice(
        JNIEnv* env,
        jobject /* this */,
        jstring inputWavPath,
        jstring outputWavPath) {
    if (inputWavPath == nullptr || outputWavPath == nullptr) return JNI_FALSE;
    const char* inRaw = env->GetStringUTFChars(inputWavPath, nullptr);
    const char* outRaw = env->GetStringUTFChars(outputWavPath, nullptr);
    if (inRaw == nullptr || outRaw == nullptr) {
        if (inRaw) env->ReleaseStringUTFChars(inputWavPath, inRaw);
        if (outRaw) env->ReleaseStringUTFChars(outputWavPath, outRaw);
        return JNI_FALSE;
    }
    const std::string inPath(inRaw);
    const std::string outPath(outRaw);
    env->ReleaseStringUTFChars(inputWavPath, inRaw);
    env->ReleaseStringUTFChars(outputWavPath, outRaw);

    return hacebeats::SynthVoiceProcessor::renderSynthVoiceFromWav(inPath, outPath)
               ? JNI_TRUE
               : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_hacebeats_studio_audio_NativeAudioBridge_nativeProcessRemixTrack(
        JNIEnv* env,
        jobject /* this */,
        jstring inputWavPath,
        jstring outputWavPath,
        jfloat tempoScale,
        jint pitchSemitones,
        jfloat chopStart,
        jfloat chopEnd,
        jboolean reverse) {
    if (inputWavPath == nullptr || outputWavPath == nullptr) return JNI_FALSE;
    const char* inRaw = env->GetStringUTFChars(inputWavPath, nullptr);
    const char* outRaw = env->GetStringUTFChars(outputWavPath, nullptr);
    if (inRaw == nullptr || outRaw == nullptr) {
        if (inRaw) env->ReleaseStringUTFChars(inputWavPath, inRaw);
        if (outRaw) env->ReleaseStringUTFChars(outputWavPath, outRaw);
        return JNI_FALSE;
    }
    const std::string inPath(inRaw);
    const std::string outPath(outRaw);
    env->ReleaseStringUTFChars(inputWavPath, inRaw);
    env->ReleaseStringUTFChars(outputWavPath, outRaw);

    return hacebeats::RemixProcessor::processTrack(
               inPath,
               outPath,
               static_cast<float>(tempoScale),
               static_cast<int>(pitchSemitones),
               static_cast<float>(chopStart),
               static_cast<float>(chopEnd),
               reverse == JNI_TRUE)
               ? JNI_TRUE
               : JNI_FALSE;
}

}  // extern "C"
