#include "Sf2Loader.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <fstream>

namespace hacebeats {

namespace {

uint32_t readU32(const uint8_t* data) noexcept {
    return static_cast<uint32_t>(data[0]) |
           (static_cast<uint32_t>(data[1]) << 8) |
           (static_cast<uint32_t>(data[2]) << 16) |
           (static_cast<uint32_t>(data[3]) << 24);
}

uint16_t readU16(const uint8_t* data) noexcept {
    return static_cast<uint16_t>(data[0]) |
           (static_cast<uint16_t>(data[1]) << 8);
}

int16_t readI16(const uint8_t* data) noexcept {
    return static_cast<int16_t>(readU16(data));
}

bool matchFourCC(const uint8_t* data, const char* fourcc) noexcept {
    return std::memcmp(data, fourcc, 4) == 0;
}

}  // namespace

const Sf2SampleHeader* Sf2Bank::findBestSample(int midiNote) const noexcept {
    if (headers.empty() || samples.empty()) {
        return nullptr;
    }

    const Sf2SampleHeader* best = nullptr;
    int bestDistance = 999;

    for (const auto& h : headers) {
        if (h.end <= h.start || h.end > samples.size() || h.sampleRate == 0) {
            continue;
        }
        // Ignorar registros ROM o enlaces derechos puros si hay muestras válidas mono/izquierda
        if ((h.sampleType & 0x8000u) != 0) {
            continue;
        }
        const int dist = std::abs(static_cast<int>(h.originalPitch) - midiNote);
        if (dist < bestDistance) {
            bestDistance = dist;
            best = &h;
        }
    }
    return best;
}

std::unique_ptr<Sf2Bank> Sf2Loader::loadFromFile(const std::string& filePath) {
    std::ifstream file(filePath, std::ios::binary | std::ios::ate);
    if (!file.is_open()) {
        return nullptr;
    }

    const std::streamsize fileSize = file.tellg();
    if (fileSize < 12 || fileSize > 128 * 1024 * 1024) {
        return nullptr;
    }
    file.seekg(0, std::ios::beg);

    std::vector<uint8_t> bytes(static_cast<std::size_t>(fileSize));
    if (!file.read(reinterpret_cast<char*>(bytes.data()), fileSize)) {
        return nullptr;
    }

    if (!matchFourCC(bytes.data(), "RIFF") || !matchFourCC(bytes.data() + 8, "sfbk")) {
        return nullptr;
    }

    auto bank = std::make_unique<Sf2Bank>();
    const auto slashPos = filePath.find_last_of("/\\");
    bank->fileName = (slashPos == std::string::npos) ? filePath : filePath.substr(slashPos + 1);

    std::size_t pos = 12;
    while (pos + 8 <= bytes.size()) {
        const uint8_t* chunkHeader = bytes.data() + pos;
        const uint32_t chunkSize = readU32(chunkHeader + 4);
        const std::size_t dataStart = pos + 8;
        const std::size_t nextPos = dataStart + chunkSize + (chunkSize & 1u);
        if (nextPos > bytes.size()) {
            break;
        }

        if (matchFourCC(chunkHeader, "LIST") && chunkSize >= 4) {
            const uint8_t* listType = bytes.data() + dataStart;
            std::size_t subPos = dataStart + 4;
            const std::size_t listEnd = dataStart + chunkSize;

            const bool isSdta = matchFourCC(listType, "sdta");
            const bool isPdta = matchFourCC(listType, "pdta");

            while (subPos + 8 <= listEnd) {
                const uint8_t* subHeader = bytes.data() + subPos;
                const uint32_t subSize = readU32(subHeader + 4);
                const std::size_t subData = subPos + 8;
                const std::size_t subNext = subData + subSize + (subSize & 1u);
                if (subNext > listEnd) {
                    break;
                }

                if (isSdta && matchFourCC(subHeader, "smpl") && subSize >= 2) {
                    const std::size_t sampleCount = subSize / 2;
                    bank->samples.resize(sampleCount);
                    const uint8_t* pcm = bytes.data() + subData;
                    constexpr float kInv32768 = 1.0f / 32768.0f;
                    for (std::size_t i = 0; i < sampleCount; ++i) {
                        bank->samples[i] = static_cast<float>(readI16(pcm + i * 2)) * kInv32768;
                    }
                } else if (isPdta && matchFourCC(subHeader, "shdr") && subSize >= 46) {
                    const std::size_t recordCount = subSize / 46;
                    bank->headers.reserve(recordCount);
                    for (std::size_t i = 0; i < recordCount; ++i) {
                        const uint8_t* rec = bytes.data() + subData + i * 46;
                        Sf2SampleHeader h{};
                        std::memcpy(h.name, rec, 20);
                        h.name[20] = '\0';
                        if (std::strcmp(h.name, "EOS") == 0) {
                            break;
                        }
                        h.start = readU32(rec + 20);
                        h.end = readU32(rec + 24);
                        h.startLoop = readU32(rec + 28);
                        h.endLoop = readU32(rec + 32);
                        h.sampleRate = readU32(rec + 36);
                        h.originalPitch = rec[40];
                        h.pitchCorrection = static_cast<int8_t>(rec[41]);
                        h.sampleType = readU16(rec + 44);
                        bank->headers.push_back(h);
                    }
                }

                subPos = subNext;
            }
        }

        pos = nextPos;
    }

    if (bank->samples.empty() || bank->headers.empty()) {
        return nullptr;
    }
    return bank;
}

}  // namespace hacebeats
