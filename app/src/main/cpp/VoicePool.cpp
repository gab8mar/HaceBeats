#include "VoicePool.h"
#include "Sf2Loader.h"

#include <algorithm>
#include <cmath>
#include <cstring>

namespace hacebeats {

namespace {

constexpr float kTwoPi = 6.28318530718f;

float midiToFreq(int midiNote) noexcept {
    return 440.0f * std::pow(2.0f, static_cast<float>(midiNote - 69) / 12.0f);
}

float softClip(float x) noexcept {
    return x / (1.0f + 0.18f * std::fabs(x));
}

}  // namespace

VoicePool::VoicePool() {
    for (int i = 0; i < kMaxHardVoices; ++i) {
        voices_[i].rngState = 0x9E3779B9u ^ static_cast<uint32_t>((i + 1) * 7919);
    }
}

void VoicePool::setMasterGain(float gain) noexcept {
    masterGain_ = std::clamp(gain, 0.0f, 1.5f);
}

void VoicePool::setMaxPolyphony(int maxVoices) noexcept {
    maxPolyphony_ = std::clamp(maxVoices, 16, kMaxHardVoices);
}

int VoicePool::getActiveVoices() const noexcept {
    return activeVoices_.load(std::memory_order_relaxed);
}

VoicePool::Voice* VoicePool::allocateVoice() noexcept {
    Voice* oldest = &voices_[0];
    for (int i = 0; i < maxPolyphony_; ++i) {
        if (voices_[i].kind == VoiceKind::Inactive) {
            return &voices_[i];
        }
        if (voices_[i].age < oldest->age) {
            oldest = &voices_[i];
        }
    }
    return oldest;
}

float VoicePool::nextNoise(Voice& v) noexcept {
    uint32_t x = v.rngState;
    x ^= x << 13;
    x ^= x >> 17;
    x ^= x << 5;
    v.rngState = (x == 0u) ? 0x12345678u : x;
    return (static_cast<float>(v.rngState & 0xFFFFu) / 32767.5f) - 1.0f;
}

void VoicePool::triggerDrum(int drumId, float velocity) noexcept {
    Voice* v = allocateVoice();
    v->kind = VoiceKind::Drum;
    v->stage = EnvStage::Attack;
    v->id = drumId;
    v->program = 0;
    v->age = ageCounter_++;
    v->velocity = std::clamp(velocity, 0.05f, 1.0f);
    v->envLevel = 1.0f;
    v->phase = 0.0f;
    v->phase2 = 0.0f;
    v->elapsedSec = 0.0f;
    v->prevNoise = 0.0f;
    v->sf2Header = nullptr;
    v->pan = (drumId == 2) ? 0.56f : (drumId == 3 ? 0.44f : 0.5f);
}

void VoicePool::noteOn(int midiNote, float velocity, int program, const Sf2Bank* sf2Bank, int sampleRate) noexcept {
    // Reutilizar voz si la misma nota está activa para evitar acumulación innecesaria
    Voice* target = nullptr;
    for (int i = 0; i < maxPolyphony_; ++i) {
        if (voices_[i].kind == VoiceKind::Instrument && voices_[i].id == midiNote) {
            target = &voices_[i];
            break;
        }
    }
    if (target == nullptr) {
        target = allocateVoice();
    }

    target->kind = VoiceKind::Instrument;
    target->stage = EnvStage::Attack;
    target->id = midiNote;
    target->program = program;
    target->age = ageCounter_++;
    target->velocity = std::clamp(velocity, 0.05f, 1.0f);
    target->envLevel = 0.0f;
    target->phase = 0.0f;
    target->phase2 = 0.0f;
    target->freq = midiToFreq(midiNote);
    target->elapsedSec = 0.0f;
    target->pan = 0.5f + std::clamp(static_cast<float>(midiNote - 64) * 0.008f, -0.18f, 0.18f);
    target->sf2Header = nullptr;
    target->samplePos = 0.0;
    target->sampleInc = 1.0;

    if (program == 3 && sf2Bank != nullptr) {
        const Sf2SampleHeader* hdr = sf2Bank->findBestSample(midiNote);
        if (hdr != nullptr) {
            target->sf2Header = hdr;
            target->samplePos = static_cast<double>(hdr->start);
            const double pitchRatio = std::pow(2.0, static_cast<double>(midiNote - hdr->originalPitch) / 12.0);
            const double srRatio = static_cast<double>(hdr->sampleRate) / static_cast<double>(std::max(8000, sampleRate));
            target->sampleInc = pitchRatio * srRatio;
        }
    }
}

void VoicePool::noteOff(int midiNote) noexcept {
    for (int i = 0; i < maxPolyphony_; ++i) {
        if (voices_[i].kind == VoiceKind::Instrument &&
            voices_[i].id == midiNote &&
            voices_[i].stage != EnvStage::Release &&
            voices_[i].stage != EnvStage::Idle) {
            voices_[i].stage = EnvStage::Release;
        }
    }
}

void VoicePool::allNotesOff() noexcept {
    for (int i = 0; i < kMaxHardVoices; ++i) {
        voices_[i].kind = VoiceKind::Inactive;
        voices_[i].stage = EnvStage::Idle;
        voices_[i].envLevel = 0.0f;
    }
    activeVoices_.store(0, std::memory_order_relaxed);
}

float VoicePool::renderDrumSample(Voice& v, float dt) noexcept {
    v.elapsedSec += dt;
    const float t = v.elapsedSec;

    switch (v.id) {
        case 0: {
            // Kick 808: barrido rápido de 155 Hz a 46 Hz + click inicial
            if (t > 0.42f) {
                v.kind = VoiceKind::Inactive;
                return 0.0f;
            }
            const float instFreq = 46.0f + 110.0f * std::exp(-t * 28.0f);
            v.phase += kTwoPi * instFreq * dt;
            if (v.phase > kTwoPi) v.phase -= kTwoPi;
            const float body = std::sin(v.phase) * std::exp(-t * 7.5f);
            const float click = std::sin(v.phase * 3.1f) * std::exp(-t * 95.0f) * 0.25f;
            return softClip((body + click) * 1.15f) * v.velocity * 0.85f;
        }
        case 1: {
            // Snare: tono 185 Hz + ruido filtrado
            if (t > 0.24f) {
                v.kind = VoiceKind::Inactive;
                return 0.0f;
            }
            const float bodyFreq = 185.0f + 50.0f * std::exp(-t * 45.0f);
            v.phase += kTwoPi * bodyFreq * dt;
            if (v.phase > kTwoPi) v.phase -= kTwoPi;
            const float tone = std::sin(v.phase) * std::exp(-t * 18.0f) * 0.55f;
            const float noise = nextNoise(v) * std::exp(-t * 14.0f) * 0.60f;
            return (tone + noise) * v.velocity * 0.75f;
        }
        case 2: {
            // Hi-Hat cerrado: ruido paso-alto metálico
            if (t > 0.09f) {
                v.kind = VoiceKind::Inactive;
                return 0.0f;
            }
            const float raw = nextNoise(v);
            const float hp = raw - v.prevNoise;
            v.prevNoise = raw;
            return hp * std::exp(-t * 46.0f) * v.velocity * 0.48f;
        }
        default: {
            // Clap: triple pulso inicial + cola de ruido
            if (t > 0.26f) {
                v.kind = VoiceKind::Inactive;
                return 0.0f;
            }
            const float raw = nextNoise(v);
            const float hp = raw - 0.65f * v.prevNoise;
            v.prevNoise = raw;
            float env = 0.0f;
            if (t < 0.010f) env = 1.0f;
            else if (t < 0.021f) env = std::exp(-(t - 0.010f) * 120.0f) + 0.8f;
            else if (t < 0.034f) env = std::exp(-(t - 0.021f) * 120.0f) + 0.75f;
            else env = std::exp(-(t - 0.034f) * 16.0f) * 0.7f;
            return hp * env * v.velocity * 0.55f;
        }
    }
}

float VoicePool::renderInstrumentSample(Voice& v, float dt, const Sf2Bank* sf2Bank) noexcept {
    v.elapsedSec += dt;

    // Envolvente ADSR ligera sin asignaciones
    const float attackRate = (v.program == 1) ? (dt / 0.012f) : (dt / 0.006f);
    const float decayRate = (v.program == 0) ? (dt / 0.45f) : (dt / 0.22f);
    const float sustainLevel = (v.program == 0) ? 0.35f : 0.72f;
    const float releaseRate = (v.program == 0) ? (dt / 0.18f) : (dt / 0.14f);

    switch (v.stage) {
        case EnvStage::Attack:
            v.envLevel += attackRate;
            if (v.envLevel >= 1.0f) {
                v.envLevel = 1.0f;
                v.stage = EnvStage::Decay;
            }
            break;
        case EnvStage::Decay:
            v.envLevel -= decayRate;
            if (v.envLevel <= sustainLevel) {
                v.envLevel = sustainLevel;
                v.stage = EnvStage::Sustain;
            }
            break;
        case EnvStage::Sustain:
            if (v.program == 0) {
                // Piano decae gradualmente incluso sostenido
                v.envLevel = std::max(0.0f, v.envLevel - dt * 0.22f);
                if (v.envLevel <= 0.001f) {
                    v.kind = VoiceKind::Inactive;
                    return 0.0f;
                }
            }
            break;
        case EnvStage::Release:
            v.envLevel -= releaseRate;
            if (v.envLevel <= 0.001f) {
                v.kind = VoiceKind::Inactive;
                return 0.0f;
            }
            break;
        case EnvStage::Idle:
            v.kind = VoiceKind::Inactive;
            return 0.0f;
    }

    // Programa 3 con SoundFont SF2 cargado
    if (v.program == 3 && v.sf2Header != nullptr && sf2Bank != nullptr) {
        const auto* hdr = v.sf2Header;
        const auto& pcm = sf2Bank->samples;
        const uint32_t idx0 = static_cast<uint32_t>(v.samplePos);
        if (idx0 + 1 < hdr->end && idx0 + 1 < pcm.size()) {
            const float frac = static_cast<float>(v.samplePos - static_cast<double>(idx0));
            const float sample = pcm[idx0] * (1.0f - frac) + pcm[idx0 + 1] * frac;
            v.samplePos += v.sampleInc;

            if (hdr->endLoop > hdr->startLoop && v.samplePos >= static_cast<double>(hdr->endLoop)) {
                const double loopLen = static_cast<double>(hdr->endLoop - hdr->startLoop);
                v.samplePos -= loopLen;
            } else if (v.samplePos >= static_cast<double>(hdr->end - 1)) {
                v.kind = VoiceKind::Inactive;
            }
            return sample * v.envLevel * v.velocity * 0.75f;
        }
    }

    v.phase += kTwoPi * v.freq * dt;
    if (v.phase > kTwoPi) v.phase -= kTwoPi;

    float osc = 0.0f;
    switch (v.program) {
        case 1: {
            // Sub Bass: fundamental pura + 2do armónico cálido
            const float sub = std::sin(v.phase);
            const float warm = std::sin(v.phase * 2.0f) * 0.22f;
            osc = softClip((sub + warm) * 0.9f);
            break;
        }
        case 2: {
            // Matrix Lead: doble diente de sierra ligeramente desafinada
            v.phase2 += kTwoPi * (v.freq * 1.006f) * dt;
            if (v.phase2 > kTwoPi) v.phase2 -= kTwoPi;
            const float saw1 = (v.phase / kTwoPi) * 2.0f - 1.0f;
            const float saw2 = (v.phase2 / kTwoPi) * 2.0f - 1.0f;
            osc = (saw1 + saw2) * 0.28f;
            break;
        }
        default: {
            // Grand Piano (también fallback si no hay SF2 cargado): síntesis armónica
            const float brightness = std::exp(-v.elapsedSec * 4.5f);
            const float h1 = std::sin(v.phase);
            const float h2 = std::sin(v.phase * 2.0f) * 0.42f * (0.35f + 0.65f * brightness);
            const float h3 = std::sin(v.phase * 3.0f) * 0.20f * brightness;
            const float h4 = std::sin(v.phase * 4.0f) * 0.10f * brightness;
            osc = (h1 + h2 + h3 + h4) * 0.48f;
            break;
        }
    }

    return osc * v.envLevel * v.velocity;
}

void VoicePool::renderStereo(
    float* output,
    int numFrames,
    int sampleRate,
    const Sf2Bank* sf2Bank,
    float* instrumentTap) noexcept {
    std::memset(output, 0, static_cast<std::size_t>(numFrames) * 2u * sizeof(float));
    if (instrumentTap != nullptr) {
        std::memset(instrumentTap, 0, static_cast<std::size_t>(numFrames) * 2u * sizeof(float));
    }
    const float dt = 1.0f / static_cast<float>(std::max(8000, sampleRate));

    int activeCount = 0;
    for (int i = 0; i < kMaxHardVoices; ++i) {
        Voice& v = voices_[i];
        if (v.kind == VoiceKind::Inactive) {
            continue;
        }
        ++activeCount;

        const bool isInstrument = (v.kind == VoiceKind::Instrument);
        const float gainL = (1.0f - v.pan) * 1.414f * masterGain_;
        const float gainR = v.pan * 1.414f * masterGain_;

        for (int f = 0; f < numFrames; ++f) {
            if (v.kind == VoiceKind::Inactive) {
                break;
            }
            const float sample = isInstrument
                                     ? renderInstrumentSample(v, dt, sf2Bank)
                                     : renderDrumSample(v, dt);

            const float sL = sample * gainL;
            const float sR = sample * gainR;
            output[f * 2] += sL;
            output[f * 2 + 1] += sR;
            if (isInstrument && instrumentTap != nullptr) {
                instrumentTap[f * 2] += sL;
                instrumentTap[f * 2 + 1] += sR;
            }
        }
    }

    activeVoices_.store(activeCount, std::memory_order_relaxed);
}

}  // namespace hacebeats
