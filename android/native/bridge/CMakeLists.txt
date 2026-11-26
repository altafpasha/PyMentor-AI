cmake_minimum_required(VERSION 3.22.1)

project("mobilellm_bridge" LANGUAGES CXX C)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Optimization flags for ARM64 and NEON
if (${ANDROID_ABI} STREQUAL "arm64-v8a")
    add_compile_options(-O3 -fPIC -pthread)
endif()

add_library(
    mobilellm_bridge
    SHARED
    mobilellm_bridge.cpp
    mobilellm_engine.cpp
)

# 16 KB page size support for Android 15+ devices and emulators
target_link_options(
    mobilellm_bridge
    PRIVATE
    "-Wl,-z,max-page-size=16384"
)

find_library(log-lib log)

target_link_libraries(
    mobilellm_bridge
    ${log-lib}
)
