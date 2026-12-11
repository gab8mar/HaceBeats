#include "RemixProcessor.h"
#include "WavIo.h"

#include <algorithm>
#include <cmath>
#include <vector>

namespace hacebeats {

namespace {

std::vector<float> wsolaTimeStretchStereo(const std::vector<float>& srcStereo, double stretchRatio, int sampleRate) {
    const std::size_t srcFrames = srcStereo.size() / 2;
    if (srcFrames < 2048 || std::fabs(stretchRatio - 1.0) < 0.01) {
        return srcStereo;
    }

    const int winSize = std::clamp(sampleRate / 22, 512, 2048);  // ~45ms ventana Hann
    const int synHop = winSize / 2;
    const int searchRadius = synHop / 2;
    const double anaHop = static_cast<double>(synHop) / stretchRatio;

    const std::size_t outFrames = static_cast<std::size_t>(static_cast<double>(srcFrames) * stretchRatio) + winSize;
    std::vector<float> out(outFrames * 2, 0.0f);
    std::vector<float> norm(outFrames, 0.0f);

    std::vector<float> hann(winSize);
    constexpr float kTwoPi = 6.28318530718f;
    for (int i = 0; i < winSize; ++i) {
        hann[i] = 0.5f * (1.0f - std::cos(kTwoPi * static_cast<float>(i) / static_cast<float>(winSize - 1)));
    }

    double nominalAnaPos = 0.0;
    std::size_t synPos = 0;

    while (synPos + winSize < outFrames && static_cast<std::size_t>(nominalAnaPos) + winSize < srcFrames) {
        const int basePos = static_cast<int>(nominalAnaPos);
        int bestOffset = 0;

        if (synPos > 0) {
            double bestCorr = -1e18;
            const int minOff = -std::min(searchRadius, basePos);
            const int maxOff = std::min(searchRadius, static_cast<int>(srcFrames) - basePos - winSize - 1);
            for (int off = minOff; off <= maxOff; off += 4) {
                double corr = 0.0;
                const int cand = basePos + off;
                for (int i = 0; i < synHop; i += 4) {
                    const float s = srcStereo[(cand + i) * 2] + srcStereo[(cand + i) * 2 + 1];
                    const float o = out[(synPos + i) * 2] + out[(synPos + i) * 2 + 1];
                    corr += static_cast<double>(s) * static_cast<double>(o);
                }
                if (corr > bestCorr) {
                    bestCorr = corr;
                    bestOffset = off;
                }
            }
        }

        const int anaStart = std::clamp(basePos + bestOffset, 0, static_cast<int>(srcFrames) - winSize);
        for (int i = 0; i < winSize; ++i) {
            const float w = hann[i];
            out[(synPos + i) * 2] += srcStereo[(anaStart + i) * 2] * w;
            out[(synPos + i) * 2 + 1] += srcStereo[(anaStart + i) * 2 + 1] * w;
            norm[synPos + i] += w;
        }

        nominalAnaPos += anaHop;
        synPos += synHop;
    }

    const std::size_t validFrames = std::min(synPos + synHop, outFrames);
    out.resize(validFrames * 2);
    for (std::size_t f = 0; f < validFrames; ++f) {
        const float n = (norm[f] > 1e-4f) ? norm[f] : 1.0f;
        out[f * 2] = std::clamp(out[f * 2] / n, -1.0f, 1.0f);
        out[f * 2 + 1] = std::clamp(out[f * 2 + 1] / n, -1.0f, 1.0f);
    }
    return out;
}

std::vector<float> resampleByPitchFactor(const std::vector<float>& srcStereo, double pitchFactor) {
    const std::size_t srcFrames = srcStereo.size() / 2;
    if (srcFrames < 2 || std::fabs(pitchFactor - 1.0) < 0.005) {
        return srcStereo;
    }
    const std::size_t dstFrames = static_cast<std::size_t>(
        std::max(1.0, static_cast<double>(srcFrames) / pitchFactor));
    std::vector<float> dst(dstFrames * 2);
    for (std::size_t i = 0; i < dstFrames; ++i) {
        const double pos = static_cast<double>(i) * pitchFactor;
        const std::size_t i0 = std::min(static_cast<std::size_t>(pos), srcFrames - 1);
        const std::size_t i1 = std::min(i0 + 1, srcFrames - 1);
        const float frac = static_cast<float>(pos - static_cast<double>(i0));
        dst[i * 2] = srcStereo[i0 * 2] * (1.0f - frac) + srcStereo[i1 * 2] * frac;
        dst[i * 2 + 1] = srcStereo[i0 * 2 + 1] * (1.0f - frac) + srcStereo[i1 * 2 + 1] * frac;
    }
    return dst;
}

}  // namespace

bool RemixProcessor::processTrack(
    const std::string& inputWavPath,
    const std::string& outputWavPath,
    float tempoScale,
    int pitchSemitones,
    float chopStart,
    float chopEnd,
    bool reverse) {
    WavStereoData wav{};
    if (!readWavStereo(inputWavPath, wav) || wav.interleavedStereo.empty()) {
        return false;
    }

    const std::size_t totalFrames = wav.interleavedStereo.size() / 2;
    const float cStart = std::clamp(chopStart, 0.0f, 0.9f);
    const float cEnd = std::clamp(chopEnd, cStart + 0.05f, 1.0f);
    const std::size_t startFrame = static_cast<std::size_t>(cStart * static_cast<float>(totalFrames));
    const std::size_t endFrame = std::clamp<std::size_t>(
        static_cast<std::size_t>(cEnd * static_cast<float>(totalFrames)),
        startFrame + 1,
        totalFrames);

    std::vector<float> chopped(
        wav.interleavedStereo.begin() + static_cast<std::ptrdiff_t>(startFrame * 2),
        wav.interleavedStereo.begin() + static_cast<std::ptrdiff_t>(endFrame * 2));

    if (reverse) {
        const std::size_t chopFrames = chopped.size() / 2;
        for (std::size_t i = 0; i < chopFrames / 2; ++i) {
            const std::size_t j = chopFrames - 1 - i;
            std::swap(chopped[i * 2], chopped[j * 2]);
            std::swap(chopped[i * 2 + 1], chopped[j * 2 + 1]);
        }
    }

    const double clampedTempo = std::clamp(static_cast<double>(tempoScale), 0.5, 1.75);
    const int clampedPitch = std::clamp(pitchSemitones, -12, 12);
    const double pitchFactor = std::pow(2.0, static_cast<double>(clampedPitch) / 12.0);

    // WSOLA compensa cambio de pitch y tempo de manera independiente
    const double wsolaRatio = pitchFactor / clampedTempo;
    std::vector<float> stretched = wsolaTimeStretchStereo(chopped, wsolaRatio, wav.sampleRate);
    std::vector<float> pitched = resampleByPitchFactor(stretched, pitchFactor);

    const std::size_t outFrames = pitched.size() / 2;
    return writeWavPcm16(outputWavPath, pitched.data(), outFrames, 2, wav.sampleRate);
}

}  // namespace hacebeats
