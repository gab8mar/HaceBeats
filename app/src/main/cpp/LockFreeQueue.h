#pragma once

#include <array>
#include <atomic>
#include <cstdint>

namespace hacebeats {

enum class CommandType : uint8_t {
    NoteOn = 0,
    NoteOff = 1,
    DrumTrigger = 2,
    AllNotesOff = 3,
    SetMasterGain = 4,
    SetMaxPolyphony = 5
};

struct AudioCommand {
    CommandType type = CommandType::AllNotesOff;
    int32_t noteOrDrumId = 0;
    int32_t program = 0;
    float velocity = 1.0f;
    float value = 1.0f;
};

/**
 * Cola circular SPSC lock-free de tamaño fijo para enviar eventos desde Kotlin/UI
 * hacia el callback en tiempo real de Oboe sin bloqueos ni asignaciones.
 */
template <typename T, std::size_t Capacity>
class LockFreeQueue {
    static_assert((Capacity & (Capacity - 1)) == 0, "Capacity must be power of 2");

public:
    bool push(const T& item) noexcept {
        const std::size_t write = writeIndex_.load(std::memory_order_relaxed);
        const std::size_t nextWrite = (write + 1) & (Capacity - 1);
        if (nextWrite == readIndex_.load(std::memory_order_acquire)) {
            return false;
        }
        buffer_[write] = item;
        writeIndex_.store(nextWrite, std::memory_order_release);
        return true;
    }

    bool pop(T& item) noexcept {
        const std::size_t read = readIndex_.load(std::memory_order_relaxed);
        if (read == writeIndex_.load(std::memory_order_acquire)) {
            return false;
        }
        item = buffer_[read];
        readIndex_.store((read + 1) & (Capacity - 1), std::memory_order_release);
        return true;
    }

    void clear() noexcept {
        readIndex_.store(writeIndex_.load(std::memory_order_acquire), std::memory_order_release);
    }

private:
    std::array<T, Capacity> buffer_{};
    std::atomic<std::size_t> writeIndex_{0};
    std::atomic<std::size_t> readIndex_{0};
};

}  // namespace hacebeats
