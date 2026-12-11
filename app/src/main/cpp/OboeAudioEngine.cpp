#include "OboeAudioEngine.h"
#include "WavIo.h"

#include <android/log.h>
#include <algorithm>
#include <chrono>
#include <cmath>
#include <fstream>
#include <sstream>

namespace hacebeats {

namespace {
constexpr const char* kTag = "HaceBeatsOboe";
}

OboeAudioEngine::~OboeAudioEngine() {
    stopOutputRecording();
    stop();
}

bool OboeAudioEngine::start() {
    std::lock_guard<std::mutex> lock(streamMutex_);
    if (running_.load(std::memory_order_acquire) && stream_) {
        return true;
    }

    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Shared)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Stereo)
        ->setUsage(oboe::Usage::Media)
        ->setContentType(oboe::ContentType::Music)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(stream_);
    if (result != oboe::Result::OK || !stream_) {
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Error abriendo stream Oboe: %s",
                            oboe::convertToText(result));
        running_.store(false, std::memory_order_release);
        return false;
    }

    const int32_t burst = stream_->getFramesPerBurst();
    if (burst > 0) {
        stream_->setBufferSizeInFrames(burst * 2);
        framesPerBurst_.store(burst, std::memory_order_relaxed);
    }
    sampleRate_.store(stream_->getSampleRate(), std::memory_order_relaxed);
    isAAudio_.store(stream_->getAudioApi() == oboe::AudioApi::AAudio, std::memory_order_relaxed);

    result = stream_->requestStart();
    if (result != oboe::Result::OK) {
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Error iniciando stream Oboe: %s",
                            oboe::convertToText(result));
        stream_->close();
        stream_.reset();
        running_.store(false, std::memory_order_release);
        return false;
    }

    running_.store(true, std::memory_order_release);
    __android_log_print(ANDROID_LOG_INFO, kTag, "Oboe iniciado (%s, %d Hz, burst %d)",
                        isAAudio_.load() ? "AAudio" : "OpenSL ES",
                        sampleRate_.load(),
                        framesPerBurst_.load());
    return true;
}

void OboeAudioEngine::stop() {
    stopOutputRecording();
    std::lock_guard<std::mutex> lock(streamMutex_);
    running_.store(false, std::memory_order_release);
    trackPlayer_.setPlaying(false, true);
    if (stream_) {
        stream_->stop();
        stream_->close();
        stream_.reset();
    }
    voicePool_.allNotesOff();
    commandQueue_.clear();
}

bool OboeAudioEngine::isRunning() const noexcept {
    return running_.load(std::memory_order_acquire);
}

void OboeAudioEngine::triggerDrum(int drumId, float velocity) noexcept {
    AudioCommand cmd{};
    cmd.type = CommandType::DrumTrigger;
    cmd.noteOrDrumId = drumId;
    cmd.velocity = velocity;
    commandQueue_.push(cmd);
}

void OboeAudioEngine::noteOn(int midiNote, float velocity, int program) noexcept {
    AudioCommand cmd{};
    cmd.type = CommandType::NoteOn;
    cmd.noteOrDrumId = midiNote;
    cmd.program = program;
    cmd.velocity = velocity;
    commandQueue_.push(cmd);
}

void OboeAudioEngine::noteOff(int midiNote) noexcept {
    AudioCommand cmd{};
    cmd.type = CommandType::NoteOff;
    cmd.noteOrDrumId = midiNote;
    commandQueue_.push(cmd);
}

void OboeAudioEngine::allNotesOff() noexcept {
    AudioCommand cmd{};
    cmd.type = CommandType::AllNotesOff;
    commandQueue_.push(cmd);
}

void OboeAudioEngine::setMasterGain(float gain) noexcept {
    AudioCommand cmd{};
    cmd.type = CommandType::SetMasterGain;
    cmd.value = gain;
    commandQueue_.push(cmd);
}

void OboeAudioEngine::setMaxPolyphony(int maxVoices) noexcept {
    AudioCommand cmd{};
    cmd.type = CommandType::SetMaxPolyphony;
    cmd.noteOrDrumId = maxVoices;
    commandQueue_.push(cmd);
}

void OboeAudioEngine::setDspParams(const DspParams& params) noexcept {
    dspChain_.updateParams(params);
}

bool OboeAudioEngine::loadSoundFont(const std::string& filePath) {
    auto bank = Sf2Loader::loadFromFile(filePath);
    if (!bank) {
        return false;
    }

    std::lock_guard<std::mutex> lock(streamMutex_);
    loadedSf2Name_ = bank->fileName;
    const Sf2Bank* rawPtr = bank.get();
    loadedSf2History_.push_back(std::move(bank));
    activeSf2_.store(rawPtr, std::memory_order_release);
    return true;
}

bool OboeAudioEngine::loadAudioTrack(
    int32_t trackId,
    const std::string& filePath,
    float volume,
    bool muted) {
    const int sr = sampleRate_.load(std::memory_order_relaxed);
    return trackPlayer_.loadOrUpdateTrack(trackId, filePath, volume, muted, sr);
}

void OboeAudioEngine::removeAudioTrack(int32_t trackId) {
    trackPlayer_.removeTrack(trackId);
}

void OboeAudioEngine::clearAudioTracks() {
    trackPlayer_.clearAllTracks();
}

void OboeAudioEngine::setTracksPlaying(bool playing, bool resetPosition) noexcept {
    trackPlayer_.setPlaying(playing, resetPosition);
}

bool OboeAudioEngine::startOutputRecording(const std::string& wavFilePath) {
    stopOutputRecording();
    std::lock_guard<std::mutex> lock(recMutex_);

    recWriteIdx_.store(0, std::memory_order_relaxed);
    recReadIdx_.store(0, std::memory_order_relaxed);
    recordedFrames_.store(0, std::memory_order_relaxed);
    isRecordingOutput_.store(true, std::memory_order_release);

    const int sr = std::max(8000, sampleRate_.load(std::memory_order_relaxed));
    recThread_ = std::thread(&OboeAudioEngine::recordingWriterLoop, this, wavFilePath, sr);
    return true;
}

int64_t OboeAudioEngine::stopOutputRecording() {
    std::lock_guard<std::mutex> lock(recMutex_);
    isRecordingOutput_.store(false, std::memory_order_release);
    if (recThread_.joinable()) {
        recThread_.join();
    }
    const int64_t sr = std::max(8000, sampleRate_.load(std::memory_order_relaxed));
    const int64_t frames = recordedFrames_.load(std::memory_order_relaxed);
    return (frames * 1000LL) / sr;
}

void OboeAudioEngine::pushRecordingSamples(const float* stereoSamples, int numFrames) noexcept {
    const std::size_t sampleCount = static_cast<std::size_t>(numFrames) * 2u;
    std::size_t w = recWriteIdx_.load(std::memory_order_relaxed);
    const std::size_t r = recReadIdx_.load(std::memory_order_acquire);

    for (std::size_t i = 0; i < sampleCount; ++i) {
        const std::size_t nextW = (w + 1) & (kRecRingSize - 1);
        if (nextW == r) {
            break;
        }
        recRingBuffer_[w] = stereoSamples[i];
        w = nextW;
    }
    recWriteIdx_.store(w, std::memory_order_release);
}

void OboeAudioEngine::recordingWriterLoop(std::string filePath, int sampleRate) {
    std::ofstream out(filePath, std::ios::binary | std::ios::trunc);
    if (!out.is_open()) {
        isRecordingOutput_.store(false, std::memory_order_release);
        return;
    }

    uint8_t header[44]{};
    buildWavHeader(header, 0u, 2, sampleRate);
    out.write(reinterpret_cast<const char*>(header), 44);

    std::vector<int16_t> chunk;
    chunk.reserve(4096);
    int64_t totalFrames = 0;

    auto drainRing = [&]() {
        chunk.clear();
        std::size_t r = recReadIdx_.load(std::memory_order_relaxed);
        const std::size_t w = recWriteIdx_.load(std::memory_order_acquire);
        while (r != w && chunk.size() < 4096) {
            const float s = std::clamp(recRingBuffer_[r], -1.0f, 1.0f);
            chunk.push_back(static_cast<int16_t>(s * 32767.0f));
            r = (r + 1) & (kRecRingSize - 1);
        }
        recReadIdx_.store(r, std::memory_order_release);

        if (!chunk.empty()) {
            // Alinear siempre a frames estéreo completos
            if ((chunk.size() & 1u) != 0u) {
                chunk.pop_back();
            }
            out.write(reinterpret_cast<const char*>(chunk.data()),
                      static_cast<std::streamsize>(chunk.size() * sizeof(int16_t)));
            totalFrames += static_cast<int64_t>(chunk.size() / 2u);
        }
    };

    while (isRecordingOutput_.load(std::memory_order_acquire)) {
        drainRing();
        std::this_thread::sleep_for(std::chrono::milliseconds(8));
    }
    drainRing();

    const uint32_t dataBytes = static_cast<uint32_t>(totalFrames * 2LL * sizeof(int16_t));
    buildWavHeader(header, dataBytes, 2, sampleRate);
    out.seekp(0, std::ios::beg);
    out.write(reinterpret_cast<const char*>(header), 44);
    out.flush();
    out.close();

    recordedFrames_.store(totalFrames, std::memory_order_relaxed);
}

int OboeAudioEngine::getActiveVoices() const noexcept {
    return voicePool_.getActiveVoices();
}

std::string OboeAudioEngine::getEngineStatusString() const {
    if (!running_.load(std::memory_order_acquire)) {
        return "Oboe listo (en pausa)";
    }
    std::ostringstream oss;
    oss << (isAAudio_.load(std::memory_order_relaxed) ? "AAudio" : "OpenSL ES")
        << " • " << (sampleRate_.load(std::memory_order_relaxed) / 1000) << "kHz"
        << " • burst " << framesPerBurst_.load(std::memory_order_relaxed);
    return oss.str();
}

void OboeAudioEngine::drainCommands() noexcept {
    const Sf2Bank* sf2 = activeSf2_.load(std::memory_order_acquire);
    const int sr = sampleRate_.load(std::memory_order_relaxed);
    AudioCommand cmd{};
    while (commandQueue_.pop(cmd)) {
        switch (cmd.type) {
            case CommandType::DrumTrigger:
                voicePool_.triggerDrum(cmd.noteOrDrumId, cmd.velocity);
                break;
            case CommandType::NoteOn:
                voicePool_.noteOn(cmd.noteOrDrumId, cmd.velocity, cmd.program, sf2, sr);
                break;
            case CommandType::NoteOff:
                voicePool_.noteOff(cmd.noteOrDrumId);
                break;
            case CommandType::AllNotesOff:
                voicePool_.allNotesOff();
                break;
            case CommandType::SetMasterGain:
                voicePool_.setMasterGain(cmd.value);
                break;
            case CommandType::SetMaxPolyphony:
                voicePool_.setMaxPolyphony(cmd.noteOrDrumId);
                break;
        }
    }
}

oboe::DataCallbackResult OboeAudioEngine::onAudioReady(
    oboe::AudioStream* /*audioStream*/,
    void* audioData,
    int32_t numFrames) {
    drainCommands();
    auto* out = static_cast<float*>(audioData);
    const int sr = sampleRate_.load(std::memory_order_relaxed);
    const Sf2Bank* sf2 = activeSf2_.load(std::memory_order_acquire);

    const bool recording = isRecordingOutput_.load(std::memory_order_acquire);
    float* tapPtr = (recording && numFrames <= kMaxTapFrames) ? pianoTapBuffer_.data() : nullptr;

    voicePool_.renderStereo(out, numFrames, sr, sf2, tapPtr);
    if (tapPtr != nullptr) {
        pushRecordingSamples(tapPtr, numFrames);
    }

    trackPlayer_.renderMixed(out, numFrames);
    dspChain_.processStereo(out, numFrames, sr);

    // Soft-clipping estéreo maestro
    const int totalSamples = numFrames * 2;
    for (int s = 0; s < totalSamples; ++s) {
        out[s] = std::tanh(out[s]);
    }

    return oboe::DataCallbackResult::Continue;
}

void OboeAudioEngine::onErrorAfterClose(
    oboe::AudioStream* /*audioStream*/,
    oboe::Result error) {
    running_.store(false, std::memory_order_release);
    if (error == oboe::Result::ErrorDisconnected) {
        __android_log_print(ANDROID_LOG_WARN, kTag, "Dispositivo de audio desconectado, reiniciando Oboe...");
        start();
    }
}

}  // namespace hacebeats
