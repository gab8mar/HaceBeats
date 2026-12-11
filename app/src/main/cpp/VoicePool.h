#pragma once

#include <array>
#include <atomic>
#include <cstdint>

namespace hacebeats {

struct Sf2Bank;
struct Sf2SampleHeader;

/**
 * Pool estático pre-asignado de voces MIDI y batería sintetizada.
 * Diseñado para ejecutarse 100% dentro de onAudioReady sin malloc/new ni locks.
 */
class VoicePool {
public:
    static constexpr int kMaxHardVoices = 64;

    VoicePool();

    void triggerDrum(int drumId, float velocity) noexcept;
    void noteOn(int midiNote, float velocity, int program, const Sf2Bank* sf2Bank, int sampleRate) noexcept;
    void noteOff(int midiNote) noexcept;
    void allNotesOff() noexcept;

    void setMasterGain(float gain) noexcept;
    void setMaxPolyphony(int maxVoices) noexcept;

    void renderStereo(
        float* output,
        int numFrames,
        int sampleRate,
        const Sf2Bank* sf2Bank,
        float* instrumentTap = nullptr) noexcept;
    int getActiveVoices() const noexcept;

private:
    enum class VoiceKind : uint8_t {
        Inactive = 0,
        Drum = 1,
        Instrument = 2
    };

    enum class EnvStage : uint8_t {
        Idle = 0,
        Attack = 1,
        Decay = 2,
        Sustain = 3,
        Release = 4
    };

    struct Voice {
        VoiceKind kind = VoiceKind::Inactive;
        EnvStage stage = EnvStage::Idle;
        int32_t id = 0;       // drumId o midiNote
        int32_t program = 0;  // 0: Piano, 1: SubBass, 2: MatrixLead, 3: SF2
        uint64_t age = 0;

        float velocity = 0.0f;
        float envLevel = 0.0f;
        float phase = 0.0f;
        float phase2 = 0.0f;
        float freq = 440.0f;
        float pan = 0.5f;
        float elapsedSec = 0.0f;
        float prevNoise = 0.0f;
        uint32_t rngState = 0x12345678u;

        // Estado para reproducción de muestra SF2
        double samplePos = 0.0;
        double sampleInc = 1.0;
        const Sf2SampleHeader* sf2Header = nullptr;
    };

    Voice* allocateVoice() noexcept;
    float nextNoise(Voice& v) noexcept;
    float renderDrumSample(Voice& v, float dt) noexcept;
    float renderInstrumentSample(Voice& v, float dt, const Sf2Bank* sf2Bank) noexcept;

    std::array<Voice, kMaxHardVoices> voices_{};
    uint64_t ageCounter_ = 1;
    int maxPolyphony_ = 32;
    float masterGain_ = 0.85f;
    std::atomic<int> activeVoices_{0};
};

}  // namespace hacebeats
