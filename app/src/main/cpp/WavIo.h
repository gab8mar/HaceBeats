#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <string>
#include <vector>

namespace hacebeats {

struct WavStereoData {
    int sampleRate = 44100;
    std::vector<float> interleavedStereo;
};

namespace detail {

inline uint16_t readLe16(const uint8_t* p) noexcept {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

inline uint32_t readLe32(const uint8_t* p) noexcept {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

inline void writeLe16(uint8_t* p, uint16_t v) noexcept {
    p[0] = static_cast<uint8_t>(v & 0xFFu);
    p[1] = static_cast<uint8_t>((v >> 8) & 0xFFu);
}

inline void writeLe32(uint8_t* p, uint32_t v) noexcept {
    p[0] = static_cast<uint8_t>(v & 0xFFu);
    p[1] = static_cast<uint8_t>((v >> 8) & 0xFFu);
    p[2] = static_cast<uint8_t>((v >> 16) & 0xFFu);
    p[3] = static_cast<uint8_t>((v >> 24) & 0xFFu);
}

}  // namespace detail

inline std::vector<float> resampleStereoLinear(
    const std::vector<float>& src,
    int srcSampleRate,
    int dstSampleRate) {
    if (src.empty() || srcSampleRate <= 0 || dstSampleRate <= 0 || srcSampleRate == dstSampleRate) {
        return src;
    }
    const std::size_t srcFrames = src.size() / 2;
    if (srcFrames < 2) {
        return src;
    }
    const double ratio = static_cast<double>(srcSampleRate) / static_cast<double>(dstSampleRate);
    const std::size_t dstFrames = static_cast<std::size_t>(
        std::max(1.0, static_cast<double>(srcFrames) / ratio));
    std::vector<float> dst(dstFrames * 2, 0.0f);

    for (std::size_t i = 0; i < dstFrames; ++i) {
        const double srcPos = static_cast<double>(i) * ratio;
        const std::size_t idx0 = std::min(static_cast<std::size_t>(srcPos), srcFrames - 1);
        const std::size_t idx1 = std::min(idx0 + 1, srcFrames - 1);
        const float frac = static_cast<float>(srcPos - static_cast<double>(idx0));
        dst[i * 2] = src[idx0 * 2] * (1.0f - frac) + src[idx1 * 2] * frac;
        dst[i * 2 + 1] = src[idx0 * 2 + 1] * (1.0f - frac) + src[idx1 * 2 + 1] * frac;
    }
    return dst;
}

inline bool readWavStereo(const std::string& path, WavStereoData& out) {
    std::ifstream file(path, std::ios::binary | std::ios::ate);
    if (!file.is_open()) {
        return false;
    }
    const std::streamsize size = file.tellg();
    if (size < 44 || size > 128 * 1024 * 1024) {
        return false;
    }
    file.seekg(0, std::ios::beg);
    std::vector<uint8_t> buf(static_cast<std::size_t>(size));
    if (!file.read(reinterpret_cast<char*>(buf.data()), size)) {
        return false;
    }
    if (std::memcmp(buf.data(), "RIFF", 4) != 0 || std::memcmp(buf.data() + 8, "WAVE", 4) != 0) {
        return false;
    }

    uint16_t audioFormat = 1;
    uint16_t numChannels = 0;
    uint32_t sampleRate = 0;
    uint16_t bitsPerSample = 0;
    std::size_t dataOffset = 0;
    std::size_t dataSize = 0;

    std::size_t pos = 12;
    while (pos + 8 <= buf.size()) {
        const uint8_t* hdr = buf.data() + pos;
        const uint32_t chunkSize = detail::readLe32(hdr + 4);
        const std::size_t chunkData = pos + 8;
        const std::size_t nextPos = chunkData + chunkSize + (chunkSize & 1u);
        if (chunkData + chunkSize > buf.size()) {
            break;
        }
        if (std::memcmp(hdr, "fmt ", 4) == 0 && chunkSize >= 16) {
            audioFormat = detail::readLe16(buf.data() + chunkData);
            numChannels = detail::readLe16(buf.data() + chunkData + 2);
            sampleRate = detail::readLe32(buf.data() + chunkData + 4);
            bitsPerSample = detail::readLe16(buf.data() + chunkData + 14);
        } else if (std::memcmp(hdr, "data", 4) == 0) {
            dataOffset = chunkData;
            dataSize = chunkSize;
        }
        pos = nextPos;
    }

    if (audioFormat != 1 || (numChannels != 1 && numChannels != 2) ||
        bitsPerSample != 16 || sampleRate == 0 || dataSize < 2) {
        return false;
    }

    const std::size_t bytesPerFrame = static_cast<std::size_t>(numChannels) * 2u;
    const std::size_t frameCount = dataSize / bytesPerFrame;
    out.sampleRate = static_cast<int>(sampleRate);
    out.interleavedStereo.resize(frameCount * 2u);

    constexpr float kInv32768 = 1.0f / 32768.0f;
    const uint8_t* pcm = buf.data() + dataOffset;
    for (std::size_t i = 0; i < frameCount; ++i) {
        const int16_t l = static_cast<int16_t>(detail::readLe16(pcm + i * bytesPerFrame));
        const float lf = static_cast<float>(l) * kInv32768;
        const float rf = (numChannels == 2)
                             ? static_cast<float>(static_cast<int16_t>(detail::readLe16(pcm + i * bytesPerFrame + 2))) * kInv32768
                             : lf;
        out.interleavedStereo[i * 2] = lf;
        out.interleavedStereo[i * 2 + 1] = rf;
    }
    return true;
}

inline void buildWavHeader(uint8_t* hdr44, uint32_t dataBytes, int channels, int sampleRate) noexcept {
    const uint16_t bits = 16;
    const uint16_t blockAlign = static_cast<uint16_t>(channels * 2);
    const uint32_t byteRate = static_cast<uint32_t>(sampleRate) * blockAlign;
    std::memcpy(hdr44 + 0, "RIFF", 4);
    detail::writeLe32(hdr44 + 4, 36u + dataBytes);
    std::memcpy(hdr44 + 8, "WAVE", 4);
    std::memcpy(hdr44 + 12, "fmt ", 4);
    detail::writeLe32(hdr44 + 16, 16u);
    detail::writeLe16(hdr44 + 20, 1u);
    detail::writeLe16(hdr44 + 22, static_cast<uint16_t>(channels));
    detail::writeLe32(hdr44 + 24, static_cast<uint32_t>(sampleRate));
    detail::writeLe32(hdr44 + 28, byteRate);
    detail::writeLe16(hdr44 + 32, blockAlign);
    detail::writeLe16(hdr44 + 34, bits);
    std::memcpy(hdr44 + 36, "data", 4);
    detail::writeLe32(hdr44 + 40, dataBytes);
}

inline bool writeWavPcm16(
    const std::string& path,
    const float* samples,
    std::size_t frameCount,
    int channels,
    int sampleRate) {
    std::ofstream out(path, std::ios::binary | std::ios::trunc);
    if (!out.is_open()) {
        return false;
    }
    const std::size_t totalSamples = frameCount * static_cast<std::size_t>(channels);
    const uint32_t dataBytes = static_cast<uint32_t>(totalSamples * sizeof(int16_t));
    uint8_t header[44]{};
    buildWavHeader(header, dataBytes, channels, sampleRate);
    out.write(reinterpret_cast<const char*>(header), 44);

    std::vector<int16_t> pcm(totalSamples);
    for (std::size_t i = 0; i < totalSamples; ++i) {
        const float clamped = std::clamp(samples[i], -1.0f, 1.0f);
        pcm[i] = static_cast<int16_t>(clamped * 32767.0f);
    }
    out.write(reinterpret_cast<const char*>(pcm.data()), static_cast<std::streamsize>(dataBytes));
    return out.good();
}

}  // namespace hacebeats
