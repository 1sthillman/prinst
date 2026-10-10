cmake_minimum_required(VERSION 3.22.1)
project(voicemorph VERSION 1.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Oboe — Gradle prefab
find_package(oboe REQUIRED CONFIG)

# SoundTouch kaynak dosyaları
set(SOUNDTOUCH_SOURCES
    soundtouch/AAFilter.cpp
    soundtouch/FIRFilter.cpp
    soundtouch/FIFOSampleBuffer.cpp
    soundtouch/RateTransposer.cpp
    soundtouch/SoundTouch.cpp
    soundtouch/TDStretch.cpp
    soundtouch/InterpolateCubic.cpp
    soundtouch/InterpolateLinear.cpp
    soundtouch/InterpolateShannon.cpp
    soundtouch/cpu_detect_x86.cpp
    soundtouch/PeakFinder.cpp
)

add_library(voicemorph_engine SHARED
    VoiceMorph_Engine_v2.cpp
    SoundTouchWrapper.cpp
    ${SOUNDTOUCH_SOURCES}
)

target_include_directories(voicemorph_engine PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${CMAKE_CURRENT_SOURCE_DIR}/soundtouch
)

target_link_libraries(voicemorph_engine
    PRIVATE
    oboe::oboe
    android
    log
)

# Release optimization
target_compile_options(voicemorph_engine PRIVATE
    $<$<CONFIG:Release>:-O3>
    $<$<CONFIG:Release>:-ffast-math>
    $<$<CONFIG:Release>:-funroll-loops>
)

# SoundTouch için gerekli tanımlar
target_compile_definitions(voicemorph_engine PRIVATE
    SOUNDTOUCH_FLOAT_SAMPLES=1
)


