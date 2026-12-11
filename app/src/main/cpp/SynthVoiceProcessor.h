#pragma once

#include <string>

namespace hacebeats {

/**
 * Modo Voz Sintética / No Humana:
 * Transforma un tarareo o toma vocal WAV en timbre electrónico guiado por f0 (YIN)
 * y envolvente RMS usando osciladores diente de sierra/cuadrada, filtro paso-bajo
 * y modulación en anillo robótica.
 */
class SynthVoiceProcessor {
public:
    static bool renderSynthVoiceFromWav(const std::string& inputWavPath, const std::string& outputWavPath);
};

}  // namespace hacebeats
