#include "AudioTrackPlayer.h"
#include "WavIo.h"

#include <algorithm>

namespace hacebeats {

bool AudioTrackPlayer::loadOrUpdateTrack(
    int32_t trackId,
    const std::string& filePath,
    float volume,
    bool muted,
    int targetSampleRate) {
    WavStereoData wav{};
    if (!readWavStereo(filePath, wav)) {
        return false;
    }

    const int engineRate = std::max(8000, targetSampleRate);
    std::vector<float> resampled = resampleStereoLinear(wav.interleavedStereo, wav.sampleRate, engineRate);

    std::lock_guard<std::mutex> lock(mutex_);
    auto it = std::find_if(tracks_.begin(), tracks_.end(), [trackId](const AudioTrackData& t) {
        return t.trackId == trackId;
    });
    AudioTrackData data;
    data.trackId = trackId;
    data.filePath = filePath;
    data.stereoSamples = std::move(resampled);
    data.sampleRate = engineRate;
    data.volume = std::clamp(volume, 0.0f, 1.5f);
    data.muted = muted;

    if (it != tracks_.end()) {
        *it = std::move(data);
    } else {
        tracks_.push_back(std::move(data));
    }
    publishSnapshotLocked();
    return true;
}

void AudioTrackPlayer::removeTrack(int32_t trackId) {
    std::lock_guard<std::mutex> lock(mutex_);
    tracks_.erase(
        std::remove_if(tracks_.begin(), tracks_.end(), [trackId](const AudioTrackData& t) {
            return t.trackId == trackId;
        }),
        tracks_.end());
    publishSnapshotLocked();
}

void AudioTrackPlayer::clearAllTracks() {
    std::lock_guard<std::mutex> lock(mutex_);
    tracks_.clear();
    publishSnapshotLocked();
}

void AudioTrackPlayer::publishSnapshotLocked() {
    auto snap = std::make_unique<TrackSnapshot>();
    snap->tracks = tracks_;
    const TrackSnapshot* ptr = snap.get();
    snapshotHistory_.push_back(std::move(snap));
    activeSnapshot_.store(ptr, std::memory_order_release);
}

void AudioTrackPlayer::setPlaying(bool playing, bool resetPosition) noexcept {
    if (resetPosition) {
        resetRequested_.store(true, std::memory_order_release);
    }
    playing_.store(playing, std::memory_order_release);
}

void AudioTrackPlayer::renderMixed(float* outputStereo, int numFrames) noexcept {
    if (resetRequested_.exchange(false, std::memory_order_acq_rel)) {
        playheadFrame_ = 0;
    }
    if (!playing_.load(std::memory_order_acquire)) {
        return;
    }
    const TrackSnapshot* snap = activeSnapshot_.load(std::memory_order_acquire);
    if (snap == nullptr || snap->tracks.empty()) {
        playheadFrame_ += static_cast<uint64_t>(numFrames);
        return;
    }

    for (const auto& track : snap->tracks) {
        if (track.muted || track.stereoSamples.empty()) {
            continue;
        }
        const std::size_t trackFrames = track.stereoSamples.size() / 2;
        if (playheadFrame_ >= trackFrames) {
            continue;
        }
        const int framesToCopy = static_cast<int>(
            std::min<uint64_t>(static_cast<uint64_t>(numFrames), trackFrames - playheadFrame_));
        const float* src = track.stereoSamples.data() + (playheadFrame_ * 2);
        const float vol = track.volume;
        for (int f = 0; f < framesToCopy; ++f) {
            outputStereo[f * 2] += src[f * 2] * vol;
            outputStereo[f * 2 + 1] += src[f * 2 + 1] * vol;
        }
    }

    playheadFrame_ += static_cast<uint64_t>(numFrames);
}

}  // namespace hacebeats
