#pragma once

#include <cstdint>
#include <memory>
#include <string>
#include <vector>

namespace hacebeats {

struct Sf2SampleHeader {
    char name[21]{};
    uint32_t start = 0;
    uint32_t end = 0;
    uint32_t startLoop = 0;
    uint32_t endLoop = 0;
    uint32_t sampleRate = 44100;
    uint8_t originalPitch = 60;
    int8_t pitchCorrection = 0;
    uint16_t sampleType = 1;
};

struct Sf2Bank {
    std::string fileName;
    std::vector<float> samples;
    std::vector<Sf2SampleHeader> headers;

    const Sf2SampleHeader* findBestSample(int midiNote) const noexcept;
};

/**
 * Cargador ligero de archivos SoundFont 2 (.sf2) en hilo no-RT.
 * Produce un Sf2Bank inmutable para lectura lock-free desde onAudioReady.
 */
class Sf2Loader {
public:
    static std::unique_ptr<Sf2Bank> loadFromFile(const std::string& filePath);
};

}  // namespace hacebeats
