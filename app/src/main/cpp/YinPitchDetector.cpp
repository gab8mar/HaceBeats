#include "YinPitchDetector.h"
#include "WavIo.h"

#include <algorithm>
#include <array>
#include <cmath>

namespace hacebeats {

float YinPitchDetector::estimatePitchHz(const float* monoFrame, int frameSize, int sampleRate) noexcept {
    if (frameSize < 256 || sampleRate < 8000) {
        return 0.0f;
    }

    // Verificar energía mínima (evitar ruido de fondo)
    double energy = 0.0;
    for (int i = 0; i < frameSize; ++i) {
        energy += static_cast<double>(monoFrame[i]) * monoFrame[i];
    }
    const double rms = std::sqrt(energy / static_cast<double>(frameSize));
    if (rms < 0.015) {
        return 0.0f;
    }

    const int half = frameSize / 2;
    const int minTau = std::max(8, sampleRate / 900);   // ~900 Hz max
    const int maxTau = std::min(half - 2, sampleRate / 65);  // ~65 Hz min
    if (maxTau <= minTau + 2) {
        return 0.0f;
    }

    std::vector<float> diff(static_cast<std::size_t>(maxTau + 1), 0.0f);
    for (int tau = 1; tau <= maxTau; ++tau) {
        double sum = 0.0;
        for (int j = 0; j < half; ++j) {
            const double d = monoFrame[j] - monoFrame[j + tau];
            sum += d * d;
        }
        diff[tau] = static_cast<float>(sum);
    }

    // CMNDF (Cumulative Mean Normalized Difference Function)
    std::vector<float> cmndf(static_cast<std::size_t>(maxTau + 1), 1.0f);
    float runningSum = 0.0f;
    for (int tau = 1; tau <= maxTau; ++tau) {
        runningSum += diff[tau];
        cmndf[tau] = (runningSum > 1e-8f) ? (diff[tau] * static_cast<float>(tau) / runningSum) : 1.0f;
    }

    constexpr float kThreshold = 0.18f;
    int foundTau = -1;
    for (int tau = minTau; tau < maxTau; ++tau) {
        if (cmndf[tau] < kThreshold) {
            while (tau + 1 < maxTau && cmndf[tau + 1] < cmndf[tau]) {
                ++tau;
            }
            foundTau = tau;
            break;
        }
    }

    if (foundTau < 0) {
        return 0.0f;
    }

    // Interpolación parabólica para precisión sub-muestra
    float betterTau = static_cast<float>(foundTau);
    if (foundTau > 1 && foundTau + 1 <= maxTau) {
        const float s0 = cmndf[foundTau - 1];
        const float s1 = cmndf[foundTau];
        const float s2 = cmndf[foundTau + 1];
        const float denom = 2.0f * (2.0f * s1 - s2 - s0);
        if (std::fabs(denom) > 1e-6f) {
            betterTau += (s2 - s0) / denom;
        }
    }

    return static_cast<float>(sampleRate) / std::max(1.0f, betterTau);
}

int YinPitchDetector::hzToQuantizedMidi(float hz, bool cMinorOnly) noexcept {
    if (hz <= 40.0f) return -1;
    const float rawMidi = 69.0f + 12.0f * std::log2(hz / 440.0f);
    int midi = std::clamp(static_cast<int>(std::round(rawMidi)), 48, 84);

    if (cMinorOnly) {
        // Grados de Do Menor Natural: C, D, D#, F, G, G#, A# (0, 2, 3, 5, 7, 8, 10)
        static constexpr std::array<int, 7> kCMinor = {0, 2, 3, 5, 7, 8, 10};
        const int octave = midi / 12;
        const int pc = midi % 12;
        int bestPc = kCMinor[0];
        int bestDist = 99;
        for (int degree : kCMinor) {
            const int dist = std::abs(pc - degree);
            if (dist < bestDist) {
                bestDist = dist;
                bestPc = degree;
            }
        }
        midi = octave * 12 + bestPc;
    }

    // Ajustar al rango visible del Piano Roll (C4=60 .. C5=72)
    while (midi < 60) midi += 12;
    while (midi > 72) midi -= 12;
    return midi;
}

std::vector<DetectedMidiNote> YinPitchDetector::extractMidiFromWav(
    const std::string& wavPath,
    int bpm,
    int maxSteps) {
    WavStereoData wav{};
    if (!readWavStereo(wavPath, wav) || wav.interleavedStereo.empty()) {
        return {};
    }

    const std::size_t totalFrames = wav.interleavedStereo.size() / 2;
    std::vector<float> mono(totalFrames);
    for (std::size_t i = 0; i < totalFrames; ++i) {
        mono[i] = 0.5f * (wav.interleavedStereo[i * 2] + wav.interleavedStereo[i * 2 + 1]);
    }

    const double stepSec = 60.0 / (std::clamp(bpm, 60, 200) * 4.0);
    const std::size_t framesPerStep = static_cast<std::size_t>(std::max(256.0, stepSec * wav.sampleRate));
    const int windowSize = std::min<int>(2048, static_cast<int>(framesPerStep));

    std::vector<DetectedMidiNote> notes;
    const int stepsAvailable = std::min(maxSteps, static_cast<int>(totalFrames / framesPerStep) + 1);

    int lastMidi = -1;
    for (int step = 0; step < stepsAvailable; ++step) {
        const std::size_t offset = static_cast<std::size_t>(step) * framesPerStep;
        if (offset + static_cast<std::size_t>(windowSize) > mono.size()) {
            break;
        }
        const float hz = estimatePitchHz(mono.data() + offset, windowSize, wav.sampleRate);
        const int midi = hzToQuantizedMidi(hz, true);
        if (midi >= 60 && midi <= 72 && midi != lastMidi) {
            notes.push_back(DetectedMidiNote{midi, step, 1});
            lastMidi = midi;
        } else if (midi < 0) {
            lastMidi = -1;
        }
    }
    return notes;
}

}  // namespace hacebeats
