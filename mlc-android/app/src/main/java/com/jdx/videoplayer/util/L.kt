package com.jdx.videoplayer.util

import android.util.Log
import com.jdx.videoplayer.BuildConfig

/**
 * Centralised logging. Wraps android.util.Log so we can disable verbose
 * output in release builds without if/else everywhere.
 */
object L {
    private const val ROOT = "mlc"

    fun v(tag: String, msg: String) { if (BuildConfig.DEBUG) Log.v("$ROOT/$tag", msg) }
    fun d(tag: String, msg: String) { if (BuildConfig.DEBUG) Log.d("$ROOT/$tag", msg) }
    fun i(tag: String, msg: String) { Log.i("$ROOT/$tag", msg) }
    fun w(tag: String, msg: String, t: Throwable? = null) { Log.w("$ROOT/$tag", msg, t) }
    fun e(tag: String, msg: String, t: Throwable? = null) { Log.e("$ROOT/$tag", msg, t) }
}
