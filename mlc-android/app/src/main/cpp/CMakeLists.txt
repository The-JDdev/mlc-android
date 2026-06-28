# For more information about using CMake with Android Studio, read the
# documentation: https://d.android.com/studio/projects/add-native-code.html

cmake_minimum_required(VERSION 3.22.1)

project(mlc_mpv LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_C_STANDARD 11)

# ---------------------------------------------------------------------
# MPV prebuilt location.
# Place libmpv.so (and its FFmpeg deps libav*.so, libsw*.so, libpost*.so)
# under app/src/main/jniLibs/<ABI>/ before building.
# See README.md → "Obtaining libmpv.so" for instructions.
# ---------------------------------------------------------------------
set(MPV_PREBUILT_DIR "${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}")

# Library search path is forwarded to the linker so the prebuilt .so files
# are picked up automatically when present.
if(EXISTS "${MPV_PREBUILT_DIR}/libmpv.so")
    add_library(mpv SHARED IMPORTED)
    set_target_properties(mpv PROPERTIES
        IMPORTED_LOCATION "${MPV_PREBUILT_DIR}/libmpv.so")
    message(STATUS "MPV: using prebuilt libmpv.so from ${MPV_PREBUILT_DIR}")
    set(MPV_FOUND TRUE)
else()
    message(WARNING
        "MPV: libmpv.so not found at ${MPV_PREBUILT_DIR}.\n"
        "The native bridge will still compile, but playback will fail at runtime.\n"
        "See README.md → 'Obtaining libmpv.so'.")
    set(MPV_FOUND FALSE)
endif()

# ---------------------------------------------------------------------
# Our JNI bridge library: libmlc_mpv.so
# ---------------------------------------------------------------------
add_library(mlc_mpv SHARED
    mpv_jni.cpp
    mpv_event.cpp
    mpv_property.cpp
)

# Headers shipped with the project (a copy of mpv/client.h lives here).
# If you have a full MPV SDK, drop its include/ dir contents into cpp/include/mpv/.
target_include_directories(mlc_mpv PRIVATE
    ${CMAKE_SOURCE_DIR}/include
)

find_library(log-lib log)
find_library(android-lib android)

target_link_libraries(mlc_mpv
    ${log-lib}
    ${android-lib}
)

if(MPV_FOUND)
    target_link_libraries(mlc_mpv mpv)
    target_compile_definitions(mlc_mpv PRIVATE MPV_AVAILABLE=1)
else()
    target_compile_definitions(mlc_mpv PRIVATE MPV_AVAILABLE=0)
endif()

# Strip symbols in release builds for smaller .so files.
if(CMAKE_BUILD_TYPE STREQUAL "Release")
    add_link_options(-Wl,--gc-sections,--strip-all)
endif()
