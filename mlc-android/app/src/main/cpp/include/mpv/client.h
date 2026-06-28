/* Minimal forward declarations for the mpv client API used by mlc_mpv.
 *
 * For a real build, replace this file with the official mpv/client.h
 * shipped with libmpv-dev (see README → "Obtaining libmpv.so").
 * The function signatures below are stable API; they have not changed
 * in years.
 *
 * SPDX-License-Identifier: MIT
 */
#ifndef MPV_CLIENT_H
#define MPV_CLIENT_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct mpv_handle mpv_handle;

typedef enum {
    MPV_FORMAT_NONE      = 0,
    MPV_FORMAT_STRING    = 1,
    MPV_FORMAT_OSD_STRING= 2,
    MPV_FORMAT_FLAG      = 3,
    MPV_FORMAT_INT64     = 4,
    MPV_FORMAT_DOUBLE    = 5,
    MPV_FORMAT_NODE      = 6,
    MPV_FORMAT_NODE_ARRAY= 7,
    MPV_FORMAT_NODE_MAP  = 8,
    MPV_FORMAT_BYTE_ARRAY= 9
} mpv_format;

typedef enum {
    MPV_EVENT_NONE              = 0,
    MPV_EVENT_SHUTDOWN          = 1,
    MPV_EVENT_LOG_MESSAGE       = 2,
    MPV_EVENT_GET_PROPERTY_REPLY= 3,
    MPV_EVENT_SET_PROPERTY_REPLY= 4,
    MPV_EVENT_COMMAND_REPLY     = 5,
    MPV_EVENT_START_FILE        = 6,
    MPV_EVENT_END_FILE          = 7,
    MPV_EVENT_FILE_LOADED       = 8,
    MPV_EVENT_PROPERTY_CHANGE   = 11,
    MPV_EVENT_CLIENT_MESSAGE    = 16,
    MPV_EVENT_VIDEO_RECONFIG    = 17,
    MPV_EVENT_AUDIO_RECONFIG    = 18,
    MPV_EVENT_SEEK              = 20,
    MPV_EVENT_PLAYBACK_RESTART  = 21,
    MPV_EVENT_QUEUE_OVERFLOW    = 24,
    MPV_EVENT_HOOK              = 25
} mpv_event_id;

typedef enum {
    MPV_END_FILE_REASON_EOF    = 0,
    MPV_END_FILE_REASON_STOP   = 2,
    MPV_END_FILE_REASON_QUIT   = 3,
    MPV_END_FILE_REASON_ERROR  = 4,
    MPV_END_FILE_REASON_REDIRECT= 5
} mpv_end_file_reason;

typedef struct mpv_node {
    mpv_format format;
    union {
        const char* string;
        int flag;
        int64_t int64;
        double double_;
        struct {
            mpv_node* items;
            int num;
        } list;
        struct {
            char** keys;
            mpv_node* values;
            int num;
        } map;
    } u;
} mpv_node;

typedef struct mpv_event_property {
    const char* name;
    mpv_format format;
    void* data;          // for MPV_FORMAT_NODE this is mpv_node*
} mpv_event_property;

typedef struct mpv_event_log_message {
    const char* prefix;
    const char* level;
    const char* text;
    int log_level;
} mpv_event_log_message;

typedef struct mpv_event_end_file {
    int reason;
    int error;
} mpv_event_end_file;

typedef struct mpv_event {
    mpv_event_id event_id;
    int error;
    uint64_t reply_userdata;
    void* data;
} mpv_event;

// ---- Core lifecycle ----
mpv_handle* mpv_create(void);
int         mpv_initialize(mpv_handle* ctx);
void        mpv_destroy(mpv_handle* ctx);
const char* mpv_client_name(mpv_handle* ctx);
void        mpv_wait_async_requests(mpv_handle* ctx);

// ---- Event loop ----
mpv_event*  mpv_wait_event(mpv_handle* ctx, double timeout);
void        mpv_request_log_messages(mpv_handle* ctx, const char* min_level);

// ---- Options / Properties ----
int mpv_set_option_string(mpv_handle* ctx, const char* name, const char* data);
int mpv_set_option(mpv_handle* ctx, const char* name, mpv_format format, void* data);

int mpv_set_property(mpv_handle* ctx, const char* name, mpv_format format, void* data);
int mpv_set_property_string(mpv_handle* ctx, const char* name, const char* data);
int mpv_get_property(mpv_handle* ctx, const char* name, mpv_format format, void* data);
char* mpv_get_property_string(mpv_handle* ctx, const char* name);
void  mpv_free(void* data);

uint64_t mpv_observe_property(mpv_handle* ctx, uint64_t reply_userdata,
                              const char* name, mpv_format format);

// ---- Commands ----
int mpv_command(mpv_handle* ctx, const char** args);
int mpv_command_string(mpv_handle* ctx, const char* args);
int mpv_command_async(mpv_handle* ctx, uint64_t reply_userdata, const char** args);

#ifdef __cplusplus
}  // extern "C"
#endif

#endif  // MPV_CLIENT_H
