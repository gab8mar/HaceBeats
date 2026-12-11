#pragma once

#include "AudioTrackPlayer.h"
#include "DspEffects.h"
#include "LockFreeQueue.h"
#include "Sf2Loader.h"
#include "VoicePool.h"

#include <oboe/Oboe.h>
#include <array>
#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

namespace hacebeats {

/**
 * Motor de audio en tiempo real basado en Google Oboe (AAudio / OpenSL ES).
 * Toda comunicación UI -> Audio ocurre vía LockFreeQueue SPSC y snapshots atómicos.
 */
class OboeAudioEngine final : public oboe::AudioStreamDataCallback,
                              public oboe::AudioStreamErrorCallback {
public:
    OboeAudioEngine() = default;
    ~OboeAudioEngine() override;

    bool start();
    void stop();
    bool isRunning() const noexcept;

    void triggerDrum(int drumId, float velocity) noexcept;
    void noteOn(int midiNote, float velocity, int program) noexcept;
    void noteOff(int midiNote) noexcept;
    void allNotesOff() noexcept;

    void setMasterGain(float gain) noexcept;
    void setMaxPolyphony(int maxVoices) noexcept;
    void setDspParams(const DspParams& params) noexcept;
    bool loadSoundFont(const std::string& filePath);

    // Grabación en tiempo real de notas de piano hacia archivo WAV
    bool startOutputRecording(const std::string& wavFilePath);
    int64_t stopOutputRecording();

    // Pistas de audio WAV cargadas en el proyecto
    bool loadAudioTrack(int32_t trackId, const std::string& filePath, float volume, bool muted);
    void removeAudioTrack(int32_t trackId);
    void clearAudioTracks();
    void setTracksPlaying(bool playing, bool resetPosition) noexcept;

    int getActiveVoices() const noexcept;
    std::string getEngineStatusString() const;

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* audioStream,
        void* audioData,
        int32_t numFrames) override;

    void onErrorAfterClose(
        oboe::AudioStream* audioStream,
        oboe::Result error) override;

private:
    static constexpr std::size_t kRecRingSize = 131072;  // potencia de 2 (65536 frames estéreo)
    static constexpr int kMaxTapFrames = 2048;

    void drainCommands() noexcept;
    void pushRecordingSamples(const float* stereoSamples, int numFrames) noexcept;
    void recordingWriterLoop(std::string filePath, int sampleRate);

    std::mutex streamMutex_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<bool> running_{false};
    std::atomic<int> sampleRate_{48000};
    std::atomic<int> framesPerBurst_{192};
    std::atomic<bool> isAAudio_{false};

    LockFreeQueue<AudioCommand, 256> commandQueue_;
    VoicePool voicePool_;
    AudioTrackPlayer trackPlayer_;
    DspEffectsChain dspChain_;

    std::atomic<const Sf2Bank*> activeSf2_{nullptr};
    std::vector<std::unique_ptr<Sf2Bank>> loadedSf2History_;
    std::string loadedSf2Name_;

    // Estado lock-free para captura en tiempo real de piano a WAV
    std::array<float, kMaxTapFrames * 2> pianoTapBuffer_{};
    std::array<float, kRecRingSize> recRingBuffer_{};
    std::atomic<std::size_t> recWriteIdx_{0};
    std::atomic<std::size_t> recReadIdx_{0};
    std::atomic<bool> isRecordingOutput_{false};
    std::atomic<int64_t> recordedFrames_{0};
    std::mutex recMutex_;
    std::thread recThread_;
};

}  // namespace hacebeats
