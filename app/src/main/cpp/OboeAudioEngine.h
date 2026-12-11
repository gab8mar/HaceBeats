#pragma once

#include "LockFreeQueue.h"
#include "Sf2Loader.h"
#include "VoicePool.h"

#include <oboe/Oboe.h>
#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

namespace hacebeats {

/**
 * Motor de audio en tiempo real basado en Google Oboe (AAudio / OpenSL ES).
 * Toda comunicación UI -> Audio ocurre vía LockFreeQueue SPSC.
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
    bool loadSoundFont(const std::string& filePath);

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
    void drainCommands() noexcept;

    std::mutex streamMutex_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<bool> running_{false};
    std::atomic<int> sampleRate_{48000};
    std::atomic<int> framesPerBurst_{192};
    std::atomic<bool> isAAudio_{false};

    LockFreeQueue<AudioCommand, 256> commandQueue_;
    VoicePool voicePool_;

    std::atomic<const Sf2Bank*> activeSf2_{nullptr};
    std::vector<std::unique_ptr<Sf2Bank>> loadedSf2History_;
    std::string loadedSf2Name_;
};

}  // namespace hacebeats
