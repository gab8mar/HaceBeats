#pragma once

#include <array>
#include <atomic>

namespace hacebeats {

struct DspParams {
    float eqLowDb = 0.0f;       // -12 .. +12 dB
    float eqMidDb = 0.0f;       // -12 .. +12 dB
    float eqHighDb = 0.0f;      // -12 .. +12 dB
    float reverbMix = 0.08f;    // 0 .. 1
    float delayMix = 0.0f;      // 0 .. 1
    float compAmount = 0.25f;   // 0 .. 1
    float bitcrushMix = 0.0f;   // 0 .. 1
    float bpm = 128.0f;         // 60 .. 200
};

/**
 * Cadena de efectos DSP gratuitos en tiempo real (cero malloc/locks en process).
 * Incluye EQ 3 bandas, Reverb algorítmica ligera, Delay BPM, Compresor y Bitcrusher.
 */
class DspEffectsChain {
public:
    DspEffectsChain() = default;

    void updateParams(const DspParams& params) noexcept;
    void processStereo(float* stereoBuffer, int numFrames, int sampleRate) noexcept;

private:
    struct Biquad {
        float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
        float a1 = 0.0f, a2 = 0.0f;
        float z1L = 0.0f, z2L = 0.0f;
        float z1R = 0.0f, z2R = 0.0f;

        void process(float& l, float& r) noexcept {
            const float outL = b0 * l + z1L;
            z1L = b1 * l - a1 * outL + z2L;
            z2L = b2 * l - a2 * outL;
            l = outL;

            const float outR = b0 * r + z1R;
            z1R = b1 * r - a1 * outR + z2R;
            z2R = b2 * r - a2 * outR;
            r = outR;
        }
    };

    void updateEqCoefficients(int sampleRate, float lowDb, float midDb, float highDb) noexcept;

    std::atomic<float> eqLowDb_{0.0f};
    std::atomic<float> eqMidDb_{0.0f};
    std::atomic<float> eqHighDb_{0.0f};
    std::atomic<float> reverbMix_{0.08f};
    std::atomic<float> delayMix_{0.0f};
    std::atomic<float> compAmount_{0.25f};
    std::atomic<float> bitcrushMix_{0.0f};
    std::atomic<float> bpm_{128.0f};

    int cachedSampleRate_ = 0;
    float cachedLow_ = 999.0f;
    float cachedMid_ = 999.0f;
    float cachedHigh_ = 999.0f;

    Biquad eqLow_{};
    Biquad eqMid_{};
    Biquad eqHigh_{};

    // Delay estéreo sincronizado al BPM (hasta 2s a 48kHz)
    static constexpr int kDelayBufSize = 96000;
    std::array<float, kDelayBufSize> delayL_{};
    std::array<float, kDelayBufSize> delayR_{};
    int delayPos_ = 0;

    // Reverb algorítmica ligera (4 comb + 2 allpass pre-asignados)
    std::array<float, 1557> comb1_{};
    std::array<float, 1617> comb2_{};
    std::array<float, 1491> comb3_{};
    std::array<float, 1422> comb4_{};
    std::array<float, 225> ap1_{};
    std::array<float, 556> ap2_{};
    int c1Idx_ = 0, c2Idx_ = 0, c3Idx_ = 0, c4Idx_ = 0, ap1Idx_ = 0, ap2Idx_ = 0;

    // Compresor y Bitcrusher
    float compEnv_ = 0.0f;
    float crushHoldL_ = 0.0f;
    float crushHoldR_ = 0.0f;
    int crushCounter_ = 0;
};

}  // namespace hacebeats
