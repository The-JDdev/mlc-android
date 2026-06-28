// mpv_internal.hpp — Shared internal helpers for the mlc_mpv bridge.
// SPDX-License-Identifier: MIT

#pragma once

#include <jni.h>
#include <string>

namespace mlc {

// Where MPV will store its config/scripts/cache.
// Default: <app_files_dir>/mpv
// Set via setConfigDir() from Kotlin at startup.
inline std::string& mpv_config_dir_storage() {
    static std::string dir = "/data/data/com.jdx.videoplayer/files/mpv";
    return dir;
}
inline const std::string mpv_config_dir() {
    return mpv_config_dir_storage();
}
inline void set_mpv_config_dir(const std::string& d) {
    mpv_config_dir_storage() = d;
}

// Fire a void() Java callback method on the MPVLib.Callbacks instance.
void emit_simple_event(JNIEnv* env, jobject callbacks_ref, const char* method_name);

}  // namespace mlc
