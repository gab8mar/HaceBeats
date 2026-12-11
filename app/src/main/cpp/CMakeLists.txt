cmake_minimum_required(VERSION 3.22.1)
project("hacebeats_audio" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(oboe REQUIRED CONFIG)

add_library(
    hacebeats_audio
    SHARED
    hacebeats_jni.cpp
    OboeAudioEngine.cpp
    VoicePool.cpp
    Sf2Loader.cpp
    AudioTrackPlayer.cpp
    DspEffects.cpp
    YinPitchDetector.cpp
    SynthVoiceProcessor.cpp
    RemixProcessor.cpp
)

find_library(log-lib log)
find_library(android-lib android)

target_link_libraries(
    hacebeats_audio
    oboe::oboe
    ${log-lib}
    ${android-lib}
)
