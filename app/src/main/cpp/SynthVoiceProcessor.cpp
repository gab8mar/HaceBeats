#include "SynthVoiceProcessor.h"
#include "WavIo.h"
#include "YinPitchDetector.h"

#include <algorithm>
#include <cmath>
#include <vector>

namespace hacebeats {

bool SynthVoiceProcessor::renderSynthVoiceFromWav(
    const std::string& inputWavPath,
    const std::string& outputWavPath) {
    WavStereoData wav{};
    if (!readWavStereo(inputWavPath, wav) || wav.interleavedStereo.empty()) {
        return false;
    }

    const int sr = std::max(8000, wav.sampleRate);
    const std::size_t totalFrames = wav.interleavedStereo.size() / 2;
    std::vector<float> mono(totalFrames);
    for (std::size_t i = 0; i < totalFrames; ++i) {
        mono[i] = 0.5f * (wav.interleavedStereo[i * 2] + wav.interleavedStereo[i * 2 + 1]);
    }

    std::vector<float> outStereo(totalFrames * 2, 0.0f);
    const int hop = 512;
    const int win = 2048;

    float currentFreq = 180.0f;
    float currentEnv = 0.0f;
    float phaseSaw = 0.0f;
    float phaseSq = 0.0f;
    float phaseRing = 0.0f;
    float lpState = 0.0f;
    constexpr float kTwoPi = 6.28318530718f;

    for (std::size_t frame = 0; frame < totalFrames; frame += hop) {
        const int avail = static_cast<int>(std::min<std::size_t>(win, totalFrames - frame));
        const float hz = (avail >= 512)
                             ? YinPitchDetector::estimatePitchHz(mono.data() + frame, avail, sr)
                             : 0.0f;

        double sumSq = 0.0;
        const int blockFrames = static_cast<int>(std::min<std::size_t>(hop, totalFrames - frame));
        for (int i = 0; i < blockFrames; ++i) {
            const float s = mono[frame + i];
            sumSq += static_cast<double>(s) * s;
        }
        const float rms = static_cast<float>(std::sqrt(sumSq / std::max(1, blockFrames)));
        const float targetFreq = (hz > 50.0f) ? hz : currentFreq;
        const float targetEnv = (rms > 0.015f) ? std::clamp(rms * 3.2f, 0.0f, 0.95f) : 0.0f;

        for (int i = 0; i < blockFrames; ++i) {
            currentFreq += 0.02f * (targetFreq - currentFreq);
            currentEnv += 0.015f * (targetEnv - currentEnv);

            const float dt = 1.0f / static_cast<float>(sr);
            phaseSaw += currentFreq * dt;
            if (phaseSaw >= 1.0f) phaseSaw -= 1.0f;

            phaseSq += (currentFreq * 0.5f) * dt;  // sub-octava cuadrada robótica
            if (phaseSq >= 1.0f) phaseSq -= 1.0f;

            phaseRing += 55.0f * dt;  // modulador en anillo metálico
            if (phaseRing >= 1.0f) phaseRing -= 1.0f;

            const float saw = phaseSaw * 2.0f - 1.0f;
            const float square = (phaseSq < 0.5f) ? 1.0f : -1.0f;
            const float ringMod = 0.7f + 0.3f * std::sin(kTwoPi * phaseRing);

            const float rawSynth = (saw * 0.65f + square * 0.35f) * ringMod;

            // Filtro paso-bajo controlado por envolvente (vocoder synth timbre)
            const float cutoffNorm = std::clamp(0.08f + currentEnv * 0.35f, 0.05f, 0.55f);
            lpState += cutoffNorm * (rawSynth - lpState);

            const float finalSample = std::tanh(lpState * 1.4f) * currentEnv;
            const std::size_t outIdx = (frame + i) * 2;
            outStereo[outIdx] = finalSample;
            outStereo[outIdx + 1] = finalSample * 0.96f;
        }
    }

    return writeWavPcm16(outputWavPath, outStereo.data(), totalFrames, 2, sr);
}

}  // namespace hacebeats
