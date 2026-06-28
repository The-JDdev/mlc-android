// mpv_jni.cpp — Top-level JNI entry. Creates/destroys the mpv handle,
// attaches an Android Surface for rendering, and exposes the high-level
// play/pause/seek/observe API to Kotlin.
//
// Part of the mlc-android project (jdx namespace).
// SPDX-License-Identifier: MIT

#include <jni.h>
#include <android/native_window_jni.h>
#include <android/log.h>

#include <mpv/client.h>

#include <cstring>
#include <memory>
#include <mutex>
#include <thread>
#include <atomic>
#include <condition_variable>

#include "mpv_internal.hpp"

#define LOG_TAG "mlc_mpv"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN,  LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// The bridge singleton — one mpv per process is plenty for our scope.
namespace {
    struct MpvState {
        mpv_handle*       mpv       = nullptr;
        ANativeWindow*    window    = nullptr;
        std::thread       event_loop;
        std::atomic_bool  running{false};
        std::mutex        window_mtx;
        JavaVM*           jvm       = nullptr;
        jobject           callback_ref = nullptr;  // global ref to MPVLib.Callbacks
    };

    MpvState g_state;
    std::mutex g_state_mtx;

    // Convert JNIEnv-required callbacks into Java callbacks on MPVLib.Callbacks.
    void invoke_java_callback(const char* method_name, const char* sig, ...) {
        JNIEnv* env = nullptr;
        bool attached = false;
        if (g_state.jvm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK) {
            g_state.jvm->AttachCurrentThread(&env, nullptr);
            attached = true;
        }
        if (!env || !g_state.callback_ref) {
            if (attached) g_state.jvm->DetachCurrentThread();
            return;
        }
        jclass cls = env->GetObjectClass(g_state.callback_ref);
        if (!cls) {
            if (attached) g_state.jvm->DetachCurrentThread();
            return;
        }
        jmethodID mid = env->GetMethodID(cls, method_name, sig);
        if (mid) {
            // NOTE: simple arg dispatch kept inline for readability.
            // Add more overloads in invoke_* helpers below as needed.
        }
        env->DeleteLocalRef(cls);
        if (attached) g_state.jvm->DetachCurrentThread();
    }
}

// ---------------------------------------------------------------------------
// Helpers for forwarding common events to Kotlin.
// ---------------------------------------------------------------------------
static void emit_event_property(const char* name, mpv_node* value);
static void emit_event_log(const char* prefix, const char* level, const char* text);
static void emit_event_end_file(int reason);

// ---------------------------------------------------------------------------
// MPV event loop. Runs on a dedicated native thread, forwards events to Java.
// ---------------------------------------------------------------------------
static void event_loop_main() {
    JNIEnv* env = nullptr;
    g_state.jvm->AttachCurrentThread(&env, nullptr);

    while (g_state.running.load()) {
        mpv_event* event = mpv_wait_event(g_state.mpv, 0.1);
        if (event->event_id == MPV_EVENT_NONE) continue;

        switch (event->event_id) {
            case MPV_EVENT_LOG_MESSAGE: {
                auto msg = reinterpret_cast<mpv_event_log_message*>(event->data);
                emit_event_log(msg->prefix, msg->level, msg->text);
                break;
            }
            case MPV_EVENT_PROPERTY_CHANGE: {
                auto prop = reinterpret_cast<mpv_event_property*>(event->data);
                mpv_node* node = (prop->format == MPV_FORMAT_NODE) ? reinterpret_cast<mpv_node*>(prop->data) : nullptr;
                emit_event_property(prop->name, node);
                break;
            }
            case MPV_EVENT_END_FILE: {
                auto ef = reinterpret_cast<mpv_event_end_file*>(event->data);
                emit_event_end_file(ef->reason);
                break;
            }
            case MPV_EVENT_FILE_LOADED:
                mlc::emit_simple_event(env, g_state.callback_ref, "onFileLoaded");
                break;
            case MPV_EVENT_VIDEO_RECONFIG:
                mlc::emit_simple_event(env, g_state.callback_ref, "onVideoReconfig");
                break;
            case MPV_EVENT_SHUTDOWN:
                g_state.running.store(false);
                mlc::emit_simple_event(env, g_state.callback_ref, "onShutdown");
                break;
            default:
                break;
        }
    }

    g_state.jvm->DetachCurrentThread();
}

// emit_simple_event is defined in mpv_event.cpp — no duplicate here.

static void emit_event_log(const char* prefix, const char* level, const char* text) {
    JNIEnv* env = nullptr;
    g_state.jvm->AttachCurrentThread(&env, nullptr);
    if (!env || !g_state.callback_ref) { g_state.jvm->DetachCurrentThread(); return; }
    jclass cls = env->GetObjectClass(g_state.callback_ref);
    if (!cls) { g_state.jvm->DetachCurrentThread(); return; }
    jmethodID mid = env->GetMethodID(cls, "onLogMessage",
        "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V");
    if (mid) {
        jstring jPrefix = env->NewStringUTF(prefix ? prefix : "");
        jstring jLevel  = env->NewStringUTF(level  ? level  : "");
        jstring jText   = env->NewStringUTF(text   ? text   : "");
        env->CallVoidMethod(g_state.callback_ref, mid, jPrefix, jLevel, jText);
        env->DeleteLocalRef(jPrefix);
        env->DeleteLocalRef(jLevel);
        env->DeleteLocalRef(jText);
    }
    env->DeleteLocalRef(cls);
    if (env->ExceptionCheck()) env->ExceptionClear();
    g_state.jvm->DetachCurrentThread();
}

static void emit_event_property(const char* name, mpv_node* /*value*/) {
    // For simplicity we ask Kotlin to query the property via get_property_*.
    // mpv_node → JNI mapping gets verbose; this keeps the bridge compact.
    JNIEnv* env = nullptr;
    g_state.jvm->AttachCurrentThread(&env, nullptr);
    if (!env || !g_state.callback_ref) { g_state.jvm->DetachCurrentThread(); return; }
    jclass cls = env->GetObjectClass(g_state.callback_ref);
    if (!cls) { g_state.jvm->DetachCurrentThread(); return; }
    jmethodID mid = env->GetMethodID(cls, "onPropertyChange",
        "(Ljava/lang/String;)V");
    if (mid) {
        jstring jName = env->NewStringUTF(name ? name : "");
        env->CallVoidMethod(g_state.callback_ref, mid, jName);
        env->DeleteLocalRef(jName);
    }
    env->DeleteLocalRef(cls);
    if (env->ExceptionCheck()) env->ExceptionClear();
    g_state.jvm->DetachCurrentThread();
}

static void emit_event_end_file(int reason) {
    JNIEnv* env = nullptr;
    g_state.jvm->AttachCurrentThread(&env, nullptr);
    if (!env || !g_state.callback_ref) { g_state.jvm->DetachCurrentThread(); return; }
    jclass cls = env->GetObjectClass(g_state.callback_ref);
    if (!cls) { g_state.jvm->DetachCurrentThread(); return; }
    jmethodID mid = env->GetMethodID(cls, "onEndFile", "(I)V");
    if (mid) env->CallVoidMethod(g_state.callback_ref, mid, static_cast<jint>(reason));
    env->DeleteLocalRef(cls);
    if (env->ExceptionCheck()) env->ExceptionClear();
    g_state.jvm->DetachCurrentThread();
}

// ===========================================================================
// JNI exported functions — match MPVLib.kt signatures.
// ===========================================================================
extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeCreate(
        JNIEnv* env, jclass, jobject callbacks) {
    std::lock_guard<std::mutex> lock(g_state_mtx);
    if (g_state.mpv) {
        LOGW("nativeCreate: mpv already initialised");
        return JNI_TRUE;
    }
    env->GetJavaVM(&g_state.jvm);
    g_state.callback_ref = env->NewGlobalRef(callbacks);

    g_state.mpv = mpv_create();
    if (!g_state.mpv) {
        LOGE("mpv_create() failed");
        return JNI_FALSE;
    }

    // Sensible defaults for an Android player.
    mpv_set_option_string(g_state.mpv, "config",         "yes");
    mpv_set_option_string(g_state.mpv, "config-dir",     mlc::mpv_config_dir().c_str());
    mpv_set_option_string(g_state.mpv, "terminal",       "no");
    mpv_set_option_string(g_state.mpv, "msg-level",      "all=warn");
    mpv_set_option_string(g_state.mpv, "hwdec",          "auto-safe");
    mpv_set_option_string(g_state.mpv, "vo",             "gpu");
    mpv_set_option_string(g_state.mpv, "gpu-context",    "android");
    mpv_set_option_string(g_state.mpv, "ao",             "audiotrack");
    mpv_set_option_string(g_state.mpv, "cache",          "yes");
    mpv_set_option_string(g_state.mpv, "demuxer-max-bytes", "50MiB");
    mpv_set_option_string(g_state.mpv, "sub-font-provider", "auto");

    if (mpv_initialize(g_state.mpv) < 0) {
        LOGE("mpv_initialize() failed");
        mpv_destroy(g_state.mpv);
        g_state.mpv = nullptr;
        return JNI_FALSE;
    }

    g_state.running.store(true);
    g_state.event_loop = std::thread(event_loop_main);

    // Subscribe to log messages.
    mpv_request_log_messages(g_state.mpv, "info");

    LOGI("mpv %s initialised", mpv_client_name(g_state.mpv));
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeDestroy(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(g_state_mtx);
    if (!g_state.mpv) return;

    g_state.running.store(false);
    mpv_command_string(g_state.mpv, "quit");
    if (g_state.event_loop.joinable()) g_state.event_loop.join();

    mpv_destroy(g_state.mpv);
    g_state.mpv = nullptr;

    {
        std::lock_guard<std::mutex> w(g_state.window_mtx);
        if (g_state.window) {
            ANativeWindow_release(g_state.window);
            g_state.window = nullptr;
        }
    }

    if (g_state.callback_ref) {
        JNIEnv* env = nullptr;
        g_state.jvm->AttachCurrentThread(&env, nullptr);
        env->DeleteGlobalRef(g_state.callback_ref);
        g_state.jvm->DetachCurrentThread();
        g_state.callback_ref = nullptr;
    }
    LOGI("mpv destroyed");
}

JNIEXPORT jboolean JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeSetSurface(
        JNIEnv* env, jclass, jobject surface) {
    std::lock_guard<std::mutex> lock(g_state.window_mtx);

    if (g_state.window) {
        ANativeWindow_release(g_state.window);
        g_state.window = nullptr;
    }
    if (surface) {
        g_state.window = ANativeWindow_fromSurface(env, surface);
        if (!g_state.window) {
            LOGE("ANativeWindow_fromSurface failed");
            return JNI_FALSE;
        }
        int64_t wid = reinterpret_cast<int64_t>(g_state.window);
        mpv_set_option(g_state.mpv, "wid", MPV_FORMAT_INT64, &wid);
        mpv_set_option_string(g_state.mpv, "force-window", "yes");
        LOGI("Surface attached: %p", g_state.window);
    } else {
        mpv_set_option_string(g_state.mpv, "force-window", "no");
        LOGI("Surface detached");
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeCommand(
        JNIEnv* env, jclass, jobjectArray jargs) {
    if (!g_state.mpv) return;
    jsize argc = env->GetArrayLength(jargs);
    if (argc <= 0) return;

    std::vector<const char*> argv;
    argv.reserve(argc + 1);
    std::vector<std::string> tmp;
    tmp.reserve(argc);

    for (jsize i = 0; i < argc; ++i) {
        auto jstr = static_cast<jstring>(env->GetObjectArrayElement(jargs, i));
        const char* cstr = env->GetStringUTFChars(jstr, nullptr);
        tmp.emplace_back(cstr ? cstr : "");
        env->ReleaseStringUTFChars(jstr, cstr);
        env->DeleteLocalRef(jstr);
        argv.push_back(tmp.back().c_str());
    }
    argv.push_back(nullptr);

    mpv_command(g_state.mpv, const_cast<const char**>(argv.data()));
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeSetOptionString(
        JNIEnv* env, jclass, jstring jname, jstring jvalue) {
    if (!g_state.mpv) return;
    const char* name  = env->GetStringUTFChars(jname,  nullptr);
    const char* value = env->GetStringUTFChars(jvalue, nullptr);
    mpv_set_option_string(g_state.mpv, name, value);
    env->ReleaseStringUTFChars(jname,  name);
    env->ReleaseStringUTFChars(jvalue, value);
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeObserveProperty(
        JNIEnv*, jclass, jlong reply_id, jstring jname, jint format) {
    if (!g_state.mpv || !jname) return;
    JNIEnv* env = nullptr;
    g_state.jvm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    const char* name = env->GetStringUTFChars(jname, nullptr);
    mpv_observe_property(g_state.mpv, static_cast<uint64_t>(reply_id),
                         name, static_cast<mpv_format>(format));
    env->ReleaseStringUTFChars(jname, name);
}

// --- Convenience property getters/setters -------------------------------

JNIEXPORT jboolean JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeGetBool(
        JNIEnv* env, jclass, jstring jname) {
    if (!g_state.mpv) return JNI_FALSE;
    const char* name = env->GetStringUTFChars(jname, nullptr);
    int v = 0;
    mpv_get_property(g_state.mpv, name, MPV_FORMAT_FLAG, &v);
    env->ReleaseStringUTFChars(jname, name);
    return v ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeGetInt(
        JNIEnv* env, jclass, jstring jname) {
    if (!g_state.mpv) return 0;
    const char* name = env->GetStringUTFChars(jname, nullptr);
    int64_t v = 0;
    mpv_get_property(g_state.mpv, name, MPV_FORMAT_INT64, &v);
    env->ReleaseStringUTFChars(jname, name);
    return static_cast<jint>(v);
}

JNIEXPORT jdouble JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeGetDouble(
        JNIEnv* env, jclass, jstring jname) {
    if (!g_state.mpv) return 0.0;
    const char* name = env->GetStringUTFChars(jname, nullptr);
    double v = 0.0;
    mpv_get_property(g_state.mpv, name, MPV_FORMAT_DOUBLE, &v);
    env->ReleaseStringUTFChars(jname, name);
    return v;
}

JNIEXPORT jstring JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeGetString(
        JNIEnv* env, jclass, jstring jname) {
    if (!g_state.mpv) return env->NewStringUTF("");
    const char* name = env->GetStringUTFChars(jname, nullptr);
    char* v = mpv_get_property_string(g_state.mpv, name);
    env->ReleaseStringUTFChars(jname, name);
    jstring result = v ? env->NewStringUTF(v) : env->NewStringUTF("");
    if (v) mpv_free(v);
    return result;
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeSetBool(
        JNIEnv* env, jclass, jstring jname, jboolean value) {
    if (!g_state.mpv) return;
    const char* name = env->GetStringUTFChars(jname, nullptr);
    int v = value ? 1 : 0;
    mpv_set_property(g_state.mpv, name, MPV_FORMAT_FLAG, &v);
    env->ReleaseStringUTFChars(jname, name);
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeSetInt(
        JNIEnv* env, jclass, jstring jname, jint value) {
    if (!g_state.mpv) return;
    const char* name = env->GetStringUTFChars(jname, nullptr);
    int64_t v = value;
    mpv_set_property(g_state.mpv, name, MPV_FORMAT_INT64, &v);
    env->ReleaseStringUTFChars(jname, name);
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeSetDouble(
        JNIEnv* env, jclass, jstring jname, jdouble value) {
    if (!g_state.mpv) return;
    const char* name = env->GetStringUTFChars(jname, nullptr);
    double v = value;
    mpv_set_property(g_state.mpv, name, MPV_FORMAT_DOUBLE, &v);
    env->ReleaseStringUTFChars(jname, name);
}

JNIEXPORT void JNICALL
Java_com_jdx_videoplayer_player_MPVLib_nativeSetString(
        JNIEnv* env, jclass, jstring jname, jstring jvalue) {
    if (!g_state.mpv) return;
    const char* name  = env->GetStringUTFChars(jname,  nullptr);
    const char* value = env->GetStringUTFChars(jvalue, nullptr);
    mpv_set_property_string(g_state.mpv, name, value);
    env->ReleaseStringUTFChars(jname,  name);
    env->ReleaseStringUTFChars(jvalue, value);
}

}  // extern "C"
