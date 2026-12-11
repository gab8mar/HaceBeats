#pragma once

#include <string>

namespace hacebeats {

/**
 * Procesador WSOLA (Waveform Similarity Overlap-Add) para deformación de pistas Remix:
 * - Ajuste independiente de Tempo (BPM) y Tono (Pitch en semitonos)
 * - Cortes (Chops inicio/fin) y modo Reversa
 */
class RemixProcessor {
public:
    static bool processTrack(
        const std::string& inputWavPath,
        const std::string& outputWavPath,
        float tempoScale,
        int pitchSemitones,
        float chopStart,
        float chopEnd,
        bool reverse);
};

}  // namespace hacebeats
