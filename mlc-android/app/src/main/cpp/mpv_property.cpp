// mpv_property.cpp — Convenience wrappers around mpv_get_property_* /
// mpv_set_property_* for the node format. Currently a stub; node-format
// access is handled inline in mpv_jni.cpp to keep the surface small.
//
// SPDX-License-Identifier: MIT

#include "mpv_internal.hpp"
#include <mpv/client.h>

namespace mlc {

// Reserved for future expansion (e.g. track-list, chapter-list).
void placeholder() {}

}  // namespace mlc
