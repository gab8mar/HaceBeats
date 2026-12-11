#include "DspEffects.h"

#include <algorithm>
#include <cmath>

namespace hacebeats {

namespace {

constexpr float kPi = 3.14159265358979f;

void makeLowShelf(
    int sampleRate,
    float freq,
    float gainDb,
    float& b0,
    float& b1,
    float& b2,
    float& a1,
    float& a2) noexcept {
    const float a = std::pow(10.0f, gainDb / 40.0f);
    const float w0 = 2.0f * kPi * freq / static_cast<float>(sampleRate);
    const float cosW = std::cos(w0);
    const float sinW = std::sin(w0);
    const float alpha = sinW * 0.7071f;
    const float twoSqrtAAlpha = 2.0f * std::sqrt(a) * alpha;

    const float a0 = (a + 1.0f) + (a - 1.0f) * cosW + twoSqrtAAlpha;
    b0 = (a * ((a + 1.0f) - (a - 1.0f) * cosW + twoSqrtAAlpha)) / a0;
    b1 = (2.0f * a * ((a - 1.0f) - (a + 1.0f) * cosW)) / a0;
    b2 = (a * ((a + 1.0f) - (a - 1.0f) * cosW - twoSqrtAAlpha)) / a0;
    a1 = (-2.0f * ((a - 1.0f) + (a + 1.0f) * cosW)) / a0;
    a2 = ((a + 1.0f) + (a - 1.0f) * cosW - twoSqrtAAlpha) / a0;
}

void makeHighShelf(
    int sampleRate,
    float freq,
    float gainDb,
    float& b0,
    float& b1,
    float& b2,
    float& a1,
    float& a2) noexcept {
    const float a = std::pow(10.0f, gainDb / 40.0f);
    const float w0 = 2.0f * kPi * freq / static_cast<float>(sampleRate);
    const float cosW = std::cos(w0);
    const float sinW = std::sin(w0);
    const float alpha = sinW * 0.7071f;
    const float twoSqrtAAlpha = 2.0f * std::sqrt(a) * alpha;

    const float a0 = (a + 1.0f) - (a - 1.0f) * cosW + twoSqrtAAlpha;
    b0 = (a * ((a + 1.0f) + (a - 1.0f) * cosW + twoSqrtAAlpha)) / a0;
    b1 = (-2.0f * a * ((a - 1.0f) + (a + 1.0f) * cosW)) / a0;
    b2 = (a * ((a + 1.0f) + (a - 1.0f) * cosW - twoSqrtAAlpha)) / a0;
    a1 = (2.0f * ((a - 1.0f) - (a + 1.0f) * cosW)) / a0;
    a2 = ((a + 1.0f) - (a - 1.0f) * cosW - twoSqrtAAlpha) / a0;
}

void makePeaking(
    int sampleRate,
    float freq,
    float q,
    float gainDb,
    float& b0,
    float& b1,
    float& b2,
    float& a1,
    float& a2) noexcept {
    const float a = std::pow(10.0f, gainDb / 40.0f);
    const float w0 = 2.0f * kPi * freq / static_cast<float>(sampleRate);
    const float cosW = std::cos(w0);
    const float alpha = std::sin(w0) / (2.0f * q);

    const float a0 = 1.0f + alpha / a;
    b0 = (1.0f + alpha * a) / a0;
    b1 = (-2.0f * cosW) / a0;
    b2 = (1.0f - alpha * a) / a0;
    a1 = (-2.0f * cosW) / a0;
    a2 = (1.0f - alpha / a) / a0;
}

}  // namespace

void DspEffectsChain::updateParams(const DspParams& params) noexcept {
    eqLowDb_.store(std::clamp(params.eqLowDb, -12.0f, 12.0f), std::memory_order_relaxed);
    eqMidDb_.store(std::clamp(params.eqMidDb, -12.0f, 12.0f), std::memory_order_relaxed);
    eqHighDb_.store(std::clamp(params.eqHighDb, -12.0f, 12.0f), std::memory_order_relaxed);
    reverbMix_.store(std::clamp(params.reverbMix, 0.0f, 0.85f), std::memory_order_relaxed);
    delayMix_.store(std::clamp(params.delayMix, 0.0f, 0.8f), std::memory_order_relaxed);
    compAmount_.store(std::clamp(params.compAmount, 0.0f, 1.0f), std::memory_order_relaxed);
    bitcrushMix_.store(std::clamp(params.bitcrushMix, 0.0f, 1.0f), std::memory_order_relaxed);
    bpm_.store(std::clamp(params.bpm, 60.0f, 200.0f), std::memory_order_relaxed);
}

void DspEffectsChain::updateEqCoefficients(int sampleRate, float lowDb, float midDb, float highDb) noexcept {
    makeLowShelf(sampleRate, 120.0f, lowDb, eqLow_.b0, eqLow_.b1, eqLow_.b2, eqLow_.a1, eqLow_.a2);
    makePeaking(sampleRate, 1000.0f, 0.9f, midDb, eqMid_.b0, eqMid_.b1, eqMid_.b2, eqMid_.a1, eqMid_.a2);
    makeHighShelf(sampleRate, 6000.0f, highDb, eqHigh_.b0, eqHigh_.b1, eqHigh_.b2, eqHigh_.a1, eqHigh_.a2);
    cachedSampleRate_ = sampleRate;
    cachedLow_ = lowDb;
    cachedMid_ = midDb;
    cachedHigh_ = highDb;
}

void DspEffectsChain::processStereo(float* stereoBuffer, int numFrames, int sampleRate) noexcept {
    const int sr = std::max(8000, sampleRate);
    const float lowDb = eqLowDb_.load(std::memory_order_relaxed);
    const float midDb = eqMidDb_.load(std::memory_order_relaxed);
    const float highDb = eqHighDb_.load(std::memory_order_relaxed);
    const float reverbMix = reverbMix_.load(std::memory_order_relaxed);
    const float delayMix = delayMix_.load(std::memory_order_relaxed);
    const float compAmount = compAmount_.load(std::memory_order_relaxed);
    const float crushMix = bitcrushMix_.load(std::memory_order_relaxed);
    const float bpm = bpm_.load(std::memory_order_relaxed);

    if (sr != cachedSampleRate_ || lowDb != cachedLow_ || midDb != cachedMid_ || highDb != cachedHigh_) {
        updateEqCoefficients(sr, lowDb, midDb, highDb);
    }

    // Delay sincronizado a corchea con puntillo (3/4 de pulso)
    const int delaySamples = std::clamp(
        static_cast<int>((60.0f / bpm) * 0.75f * static_cast<float>(sr)),
        256,
        kDelayBufSize - 1);

    const float compThreshold = 0.35f;
    const float compSlope = compAmount * 0.65f;

    for (int f = 0; f < numFrames; ++f) {
        float l = stereoBuffer[f * 2];
        float r = stereoBuffer[f * 2 + 1];

        // 1. EQ Paramétrico 3 bandas
        if (lowDb != 0.0f) eqLow_.process(l, r);
        if (midDb != 0.0f) eqMid_.process(l, r);
        if (highDb != 0.0f) eqHigh_.process(l, r);

        // 2. Bitcrusher / Distorsión ligera
        if (crushMix > 0.01f) {
            if ((crushCounter_++ & 3) == 0) {
                crushHoldL_ = std::round(l * 12.0f) / 12.0f;
                crushHoldR_ = std::round(r * 12.0f) / 12.0f;
            }
            l = l * (1.0f - crushMix) + crushHoldL_ * crushMix;
            r = r * (1.0f - crushMix) + crushHoldR_ * crushMix;
        }

        // 3. Delay estéreo sincronizado al BPM
        const int readPos = (delayPos_ - delaySamples + kDelayBufSize) % kDelayBufSize;
        const float dL = delayL_[readPos];
        const float dR = delayR_[readPos];
        delayL_[delayPos_] = l + dR * 0.38f;
        delayR_[delayPos_] = r + dL * 0.38f;
        delayPos_ = (delayPos_ + 1) % kDelayBufSize;
        if (delayMix > 0.005f) {
            l += dL * delayMix;
            r += dR * delayMix;
        }

        // 4. Reverb algorítmica ligera (Schroeder 4-comb + 2-allpass)
        if (reverbMix > 0.005f) {
            const float mono = 0.5f * (l + r);
            const float fb = 0.76f;
            float rev = 0.0f;

            const float o1 = comb1_[c1Idx_];
            comb1_[c1Idx_] = mono + o1 * fb;
            c1Idx_ = (c1Idx_ + 1) % static_cast<int>(comb1_.size());

            const float o2 = comb2_[c2Idx_];
            comb2_[c2Idx_] = mono + o2 * fb;
            c2Idx_ = (c2Idx_ + 1) % static_cast<int>(comb2_.size());

            const float o3 = comb3_[c3Idx_];
            comb3_[c3Idx_] = mono + o3 * fb;
            c3Idx_ = (c3Idx_ + 1) % static_cast<int>(comb3_.size());

            const float o4 = comb4_[c4Idx_];
            comb4_[c4Idx_] = mono + o4 * fb;
            c4Idx_ = (c4Idx_ + 1) % static_cast<int>(comb4_.size());

            rev = (o1 + o2 + o3 + o4) * 0.25f;

            const float ap1Out = ap1_[ap1Idx_] - 0.5f * rev;
            ap1_[ap1Idx_] = rev + 0.5f * ap1Out;
            ap1Idx_ = (ap1Idx_ + 1) % static_cast<int>(ap1_.size());

            const float ap2Out = ap2_[ap2Idx_] - 0.5f * ap1Out;
            ap2_[ap2Idx_] = ap1Out + 0.5f * ap2Out;
            ap2Idx_ = (ap2Idx_ + 1) % static_cast<int>(ap2_.size());

            l = l * (1.0f - reverbMix * 0.4f) + ap2Out * reverbMix;
            r = r * (1.0f - reverbMix * 0.4f) + (ap2Out * 0.92f) * reverbMix;
        }

        // 5. Compresor dinámico suave
        if (compAmount > 0.01f) {
            const float peak = std::max(std::fabs(l), std::fabs(r));
            const float coeff = (peak > compEnv_) ? 0.04f : 0.002f;
            compEnv_ += coeff * (peak - compEnv_);
            float gain = 1.0f;
            if (compEnv_ > compThreshold) {
                const float excess = compEnv_ - compThreshold;
                gain = (compThreshold + excess * (1.0f - compSlope)) / compEnv_;
            }
            const float makeup = 1.0f + compAmount * 0.22f;
            l *= gain * makeup;
            r *= gain * makeup;
        }

        stereoBuffer[f * 2] = l;
        stereoBuffer[f * 2 + 1] = r;
    }
}

}  // namespace hacebeats
