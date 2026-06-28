// mpv_event.cpp — Definitions for event helpers declared in mpv_internal.hpp.
// SPDX-License-Identifier: MIT

#include "mpv_internal.hpp"

namespace mlc {

void emit_simple_event(JNIEnv* env, jobject cb, const char* name) {
    if (!env || !cb || !name) return;
    jclass cls = env->GetObjectClass(cb);
    if (!cls) return;
    jmethodID mid = env->GetMethodID(cls, name, "()V");
    if (mid) env->CallVoidMethod(cb, mid);
    env->DeleteLocalRef(cls);
    if (env->ExceptionCheck()) env->ExceptionClear();
}

}  // namespace mlc
