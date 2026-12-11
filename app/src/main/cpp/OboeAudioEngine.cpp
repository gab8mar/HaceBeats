#include "OboeAudioEngine.h"

#include <android/log.h>
#include <sstream>

namespace hacebeats {

namespace {
constexpr const char* kTag = "HaceBeatsOboe";
}

OboeAudioEngine::~OboeAudioEngine() {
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
    std::lock_guard<std::mutex> lock(streamMutex_);
    running_.store(false, std::memory_order_release);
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
    voicePool_.renderStereo(out, numFrames, sr, sf2);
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
