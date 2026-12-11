#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace hacebeats {

struct DetectedMidiNote {
    int32_t midiNote = 60;
    int32_t startStep = 0;
    int32_t durationSteps = 1;
};

/**
 * Detector de tono monofónico YIN (f0 -> MIDI cuantizado al BPM y escala).
 */
class YinPitchDetector {
public:
    static float estimatePitchHz(const float* monoFrame, int frameSize, int sampleRate) noexcept;
    static int hzToQuantizedMidi(float hz, bool cMinorOnly = true) noexcept;
    static std::vector<DetectedMidiNote> extractMidiFromWav(
        const std::string& wavPath,
        int bpm,
        int maxSteps = 16);
};

}  // namespace hacebeats
