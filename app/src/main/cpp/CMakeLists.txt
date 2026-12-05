cmake_minimum_required(VERSION 3.22.1)
project(ppsspp_android_host LANGUAGES C CXX)

# Direct PPSSPP Android CMake Integration
# Expected local checkout path (with git submodules initialized):
#   git clone --recurse-submodules https://github.com/hrydgard/ppsspp.git third_party/ppsspp
#
# When third_party/ppsspp/CMakeLists.txt exists, app/build.gradle.kts automatically
# activates externalNativeBuild and invokes this file to compile libppsspp_jni.so
# targeting arm64-v8a with Vulkan, OpenGL ES, and FFmpeg/Atrac3+ audio support.

if(NOT DEFINED PPSSPP_ROOT)
    get_filename_component(PPSSPP_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party/ppsspp" ABSOLUTE)
endif()

if(EXISTS "${PPSSPP_ROOT}/CMakeLists.txt")
    message(STATUS "Building official PPSSPP Android JNI core from: ${PPSSPP_ROOT}")

    set(ANDROID ON CACHE BOOL "" FORCE)
    set(USING_GLES2 ON CACHE BOOL "" FORCE)
    set(VULKAN ON CACHE BOOL "" FORCE)
    set(USE_FFMPEG ON CACHE BOOL "" FORCE)
    set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
    set(UNITTEST OFF CACHE BOOL "" FORCE)
    set(HEADLESS OFF CACHE BOOL "" FORCE)

    # Delegate directly to upstream PPSSPP's CMakeLists which defines ppsspp_jni
    add_subdirectory("${PPSSPP_ROOT}" "${CMAKE_CURRENT_BINARY_DIR}/ppsspp_upstream")
else()
    message(FATAL_ERROR
        "PPSSPP source tree not found at ${PPSSPP_ROOT}. "
        "Clone https://github.com/hrydgard/ppsspp.git with --recurse-submodules into third_party/ppsspp."
    )
endif()
