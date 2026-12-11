#pragma once

#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

namespace hacebeats {

struct AudioTrackData {
    int32_t trackId = 0;
    std::string filePath;
    std::vector<float> stereoSamples;  // Remuestreado al sampleRate del motor
    int sampleRate = 48000;
    float volume = 1.0f;
    bool muted = false;
};

struct TrackSnapshot {
    std::vector<AudioTrackData> tracks;
};

/**
 * Reproductor multipista de archivos WAV en tiempo real (sin malloc/locks en render).
 */
class AudioTrackPlayer {
public:
    bool loadOrUpdateTrack(
        int32_t trackId,
        const std::string& filePath,
        float volume,
        bool muted,
        int targetSampleRate);
    void removeTrack(int32_t trackId);
    void clearAllTracks();

    void setPlaying(bool playing, bool resetPosition) noexcept;
    void renderMixed(float* outputStereo, int numFrames) noexcept;

private:
    void publishSnapshotLocked();

    std::mutex mutex_;
    std::vector<AudioTrackData> tracks_;
    std::vector<std::unique_ptr<TrackSnapshot>> snapshotHistory_;
    std::atomic<const TrackSnapshot*> activeSnapshot_{nullptr};

    std::atomic<bool> playing_{false};
    std::atomic<bool> resetRequested_{false};
    uint64_t playheadFrame_ = 0;
};

}  // namespace hacebeats
