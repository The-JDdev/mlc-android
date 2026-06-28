package com.jdx.videoplayer.ui

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.Button
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.jdx.videoplayer.R
import com.jdx.videoplayer.cast.CastManager
import com.jdx.videoplayer.core.RecentItems
import com.jdx.videoplayer.core.Storage
import com.jdx.videoplayer.data.BookmarkManager
import com.jdx.videoplayer.databinding.ActivityPlayerBinding
import com.jdx.videoplayer.dialog.AudioEffectsDialog
import com.jdx.videoplayer.dialog.SleepTimerDialog
import com.jdx.videoplayer.dialog.SpeedDialog
import com.jdx.videoplayer.dialog.SubtitleSettingsDialog
import com.jdx.videoplayer.audio.AudioEffects
import com.jdx.videoplayer.player.MPVLib
import com.jdx.videoplayer.player.OrientationPicker
import com.jdx.videoplayer.player.PlaybackWakeLock
import com.jdx.videoplayer.player.PlayerCommands
import com.jdx.videoplayer.player.PlaylistManager
import com.jdx.videoplayer.subtitle.SubtitleManager
import com.jdx.videoplayer.util.L
import com.jdx.videoplayer.util.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Full-screen video player. Owns the [com.jdx.videoplayer.player.MPVView]
 * surface, wires all controls, gestures, dialogs, cast button, wake lock,
 * playlist, subtitle picker, audio boost, pinch-to-zoom and more.
 *
 * On launch:
 *   1. Read the URI from `intent.data`.
 *   2. If a saved bookmark exists for this URI, prompt to resume.
 *   3. Resolve to a playable URL via [Storage.resolvePlayablePath].
 *   4. Hand the URL to MPV + start the refresh loop + acquire wake lock.
 *
 * Gestures:
 *   - Tap = toggle controls
 *   - Double-tap (left/right third) = ±10s seek
 *   - Horizontal swipe (center) = scrub seek
 *   - Vertical swipe (left) = brightness, (right) = volume
 *   - Pinch = zoom (video-zoom + video-pan-x/y)
 */
class PlayerActivity : AppCompatActivity(), MPVLib.Callbacks, PlayerCommands.Holder {

    private lateinit var binding: ActivityPlayerBinding
    private val handler = Handler(Looper.getMainLooper())

    private var currentUri: Uri? = null
    private var playablePath: String? = null
    private var audioEffects: AudioEffects? = null
    private var controlsVisible = true
    private var isLocked = false
    private var videoZoom = 0f   // pinch-to-zoom current value

    private lateinit var wakeLock: PlaybackWakeLock
    private lateinit var seekGesture: GestureDetector
    private lateinit var volBrightGesture: GestureDetector
    private lateinit var pinchGesture: ScaleGestureDetector

    private val subtitlePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val title = Storage.displayName(this, uri)
            SubtitleManager.loadExternal(this, uri, title = title, lang = null)
            showOsd("Subtitle loaded")
        }
    }

    // --- Lifecycle --------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Start with sensor orientation; auto-pick on first video reconfig
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR

        currentUri = intent.data ?: (
            if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(EXTRA_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_URI) as? Uri
            }
        )
        if (currentUri == null) { finish(); return }

        // Boot MPV
        if (!MPVLib.create(this)) {
            L.e(TAG, "MPVLib.create failed — is libmlc_mpv.so loaded?")
            finish(); return
        }

        // Observe key properties
        listOf(
            "time-pos" to MPVLib.Format.DOUBLE,
            "duration" to MPVLib.Format.DOUBLE,
            "pause"    to MPVLib.Format.FLAG,
            "volume"   to MPVLib.Format.INT64,
            "mute"     to MPVLib.Format.FLAG,
            "eof-reached" to MPVLib.Format.FLAG,
            "media-title" to MPVLib.Format.STRING,
            "track-list/count" to MPVLib.Format.INT64,
            "width"    to MPVLib.Format.INT64,
            "height"   to MPVLib.Format.INT64
        ).forEach { (name, fmt) -> MPVLib.observeProperty(System.nanoTime(), name, fmt) }

        // Audio boost — allow up to 200%
        MPVLib.setOptionString("volume-max", "200")

        wakeLock = PlaybackWakeLock(this).also { it.acquire() }

        setupGestures()
        setupControls()
        setupCastButton()

        // Load file (optionally resuming from saved position)
        val uri = currentUri!!
        val title = Storage.displayName(this, uri)
        val savedPos = BookmarkManager.resumePosition(uri.toString())
        if (savedPos > 5) {
            promptResume(savedPos, title) { startAt ->
                loadAndPlay(uri, startAt)
            }
        } else {
            loadAndPlay(uri, 0)
        }
    }

    private fun loadAndPlay(uri: Uri, startAtSeconds: Long) {
        lifecycleScope.launch {
            val path = withContext(Dispatchers.IO) {
                Storage.resolvePlayablePath(this@PlayerActivity, uri)
            }
            playablePath = path
            if (path != null) {
                handler.postDelayed({
                    MPVLib.loadFile(path)
                    if (startAtSeconds > 0) MPVLib.setTime(startAtSeconds.toDouble())
                }, 300)
            } else {
                L.e(TAG, "Could not resolve playable path for $uri")
                finish()
            }
        }
    }

    private fun promptResume(savedPos: Long, title: String, onChoose: (Long) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle("Resume $title?")
            .setMessage("Resume from ${Ui.formatTime(savedPos)} or start over?")
            .setPositiveButton("Resume") { _, _ -> onChoose(savedPos) }
            .setNegativeButton("Start over") { _, _ -> onChoose(0) }
            .setCancelable(false)
            .show()
    }

    override fun onResume() {
        super.onResume()
        PlayerCommands.register(this)
    }

    override fun onPause() {
        super.onPause()
        try {
            val pos = MPVLib.getTime().toLong()
            if (pos > 0 && currentUri != null) {
                val title = Storage.displayName(this, currentUri!!)
                BookmarkManager.saveResume(currentUri.toString(), title, pos)
                RecentItems.savePosition(currentUri.toString(), pos)
            }
        } catch (_: Throwable) {}
        PlayerCommands.unregister(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        wakeLock.release()
        audioEffects?.release()
    }

    // --- Controls wiring --------------------------------------------------

    private fun setupControls() {
        binding.playPauseBtn.setOnClickListener { MPVLib.togglePause() }
        binding.seekBack10Btn.setOnClickListener  { MPVLib.seekRelative(-10.0); showOsd("-10s") }
        binding.seekFwd30Btn.setOnClickListener   { MPVLib.seekRelative(30.0);  showOsd("+30s") }
        binding.audioBtn.setOnClickListener {
            TrackListDialog.newInstance(TrackListDialog.Kind.AUDIO)
                .show(supportFragmentManager, "audio_tracks")
        }
        binding.subBtn.setOnClickListener {
            TrackListDialog.newInstance(TrackListDialog.Kind.SUBTITLE)
                .show(supportFragmentManager, "sub_tracks")
        }
        binding.aspectBtn.setOnClickListener {
            MPVLib.cycleAspect()
            showOsd("Aspect: " + MPVLib.getString("video-aspect-override"))
        }
        binding.pipBtn.setOnClickListener         { enterPipMode() }
        binding.lockBtn.setOnClickListener        { toggleLock() }
        binding.backBtn.setOnClickListener        { finish() }

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) binding.positionText.text = Ui.formatTime(progress.toLong())
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                MPVLib.setTime(sb?.progress?.toDouble() ?: 0.0)
                hideControlsDelayed()
            }
        })

        // Double-tap to seek zones
        binding.tapSeekLayout.onSeek = { delta ->
            MPVLib.seekRelative(delta)
            showOsd((if (delta >= 0) "+" else "") + "${delta.toInt()}s")
        }

        // Overflow menu (extra options)
        binding.overflowBtn.setOnClickListener { showOverflowMenu() }
        binding.root.setOnClickListener { if (!isLocked) toggleControls() }

        // Start the periodic UI refresh — seekbar, time text, button states
        handler.post(refreshLoop)
    }

    private val refreshLoop = object : Runnable {
        override fun run() {
            try {
                val pos = MPVLib.getTime()
                val dur = MPVLib.getDuration()
                val paused = MPVLib.isPaused()

                if (dur > 0) {
                    binding.seekBar.max = dur.toInt()
                    if (!binding.seekBar.isPressed) binding.seekBar.progress = pos.toInt()
                }
                binding.positionText.text = Ui.formatTime(pos.toLong())
                binding.durationText.text = Ui.formatTime(dur.toLong())
                binding.playPauseBtn.setImageResource(
                    if (paused) R.drawable.ic_play else R.drawable.ic_pause
                )
            } catch (_: Throwable) {}
            handler.postDelayed(this, 500)
        }
    }

    private fun showOverflowMenu() {
        val items = arrayOf(
            getString(R.string.speed),
            getString(R.string.audio_effects),
            getString(R.string.subtitle_settings),
            "Add subtitle file",
            "Subtitle delay +100ms",
            "Subtitle delay -100ms",
            "Audio boost +20%",
            "Audio boost -20%",
            getString(R.string.sleep_timer),
            getString(R.string.bookmarks)
        )
        AlertDialog.Builder(this)
            .setTitle("Options")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> SpeedDialog().show(supportFragmentManager, "speed")
                    1 -> {
                        if (audioEffects == null) {
                            audioEffects = AudioEffects(getOrCreateAudioSessionId()).also { it.init() }
                        }
                        AudioEffectsDialog(audioEffects!!).show(supportFragmentManager, "audio")
                    }
                    2 -> SubtitleSettingsDialog().show(supportFragmentManager, "sub")
                    3 -> subtitlePicker.launch(arrayOf("*/*"))
                    4 -> { SubtitleManager.setDelay(SubtitleManager.getDelay() + 0.1)
                           showOsd("Sub delay +100ms (${SubtitleManager.getDelay()}s)") }
                    5 -> { SubtitleManager.setDelay(SubtitleManager.getDelay() - 0.1)
                           showOsd("Sub delay -100ms (${SubtitleManager.getDelay()}s)") }
                    6 -> {
                        val newVol = (MPVLib.getVolume() + 20).coerceAtMost(200)
                        MPVLib.setVolume(newVol); showOsd("Volume $newVol%")
                    }
                    7 -> {
                        val newVol = (MPVLib.getVolume() - 20).coerceAtLeast(0)
                        MPVLib.setVolume(newVol); showOsd("Volume $newVol%")
                    }
                    8 -> SleepTimerDialog {
                        MPVLib.pause()
                        Toast.makeText(this, "Sleep timer ended", Toast.LENGTH_SHORT).show()
                    }.show(supportFragmentManager, "sleep")
                    9 -> showBookmarksMenu()
                }
            }
            .show()
    }

    private fun showBookmarksMenu() {
        val marks = BookmarkManager.all().filter { it.uri == currentUri.toString() }
        if (marks.isEmpty()) {
            val pos = MPVLib.getTime().toLong()
            val title = Storage.displayName(this, currentUri!!)
            BookmarkManager.addNamed(currentUri.toString(), title, pos, "Bookmark @ ${Ui.formatTime(pos)}")
            Toast.makeText(this, "Bookmark added at ${Ui.formatTime(pos)}", Toast.LENGTH_SHORT).show()
        } else {
            val items = marks.map { "${it.label ?: ""} (${Ui.formatTime(it.position)})" }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Jump to bookmark")
                .setItems(items) { _, i -> MPVLib.setTime(marks[i].position.toDouble()) }
                .setNeutralButton("Add current") { _, _ ->
                    val pos = MPVLib.getTime().toLong()
                    val title = Storage.displayName(this, currentUri!!)
                    BookmarkManager.addNamed(currentUri.toString(), title, pos, "Bookmark @ ${Ui.formatTime(pos)}")
                }
                .show()
        }
    }

    private fun getOrCreateAudioSessionId(): Int {
        val am = getSystemService(android.media.AudioManager::class.java)
        return am?.let {
            @Suppress("DEPRECATION")
            it.generateAudioSessionId()
        } ?: 0
    }

    // --- OSD (on-screen display) ------------------------------------------

    private fun showOsd(text: String) {
        binding.osdText.text = text
        binding.osdText.visibility = View.VISIBLE
        binding.osdText.alpha = 1f
        handler.removeCallbacks(hideOsdRunnable)
        handler.postDelayed(hideOsdRunnable, 1200)
    }

    private val hideOsdRunnable = Runnable {
        binding.osdText.animate().alpha(0f).setDuration(200).withEndAction {
            binding.osdText.visibility = View.GONE
        }.start()
    }

    // --- Lock -------------------------------------------------------------

    private fun toggleLock() {
        isLocked = !isLocked
        binding.lockBtn.setImageResource(
            if (isLocked) android.R.drawable.ic_lock_lock else android.R.drawable.ic_menu_view
        )
        if (isLocked) {
            hideControls()
            binding.lockBtn.visibility = View.VISIBLE
            Toast.makeText(this, "Controls locked", Toast.LENGTH_SHORT).show()
        } else {
            showControls()
            Toast.makeText(this, "Controls unlocked", Toast.LENGTH_SHORT).show()
        }
    }

    // --- Cast button ------------------------------------------------------

    private fun setupCastButton() {
        CastManager.get().init(this)
        // Build a real MediaRouteButton wired to the Cast framework
        val castBtn = MediaRouteButton(this).apply {
            id = View.generateViewId()
            // Tell Cast framework to use this button for route discovery
            CastButtonFactory.setUpMediaRouteButton(this@PlayerActivity, this)
            // Style: white tint to match the rest of the toolbar
            // setRemoteIndicatorDrawable removed
        }
        // Add it to the top bar
        val topBar = binding.controlsPanel.getChildAt(0) as? android.widget.LinearLayout
        topBar?.addView(castBtn, topBar.childCount - 1)  // insert before the last (pip) button
    }

    // --- Gestures ---------------------------------------------------------

    private fun setupGestures() {
        seekGesture = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onScroll(
                e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float
            ): Boolean {
                if (e1 == null || abs(dx) < abs(dy)) return false
                val deltaSeconds = (dx / 8f).toInt()
                MPVLib.seekRelative(deltaSeconds.toDouble())
                showOsd((if (deltaSeconds >= 0) "+" else "") + "${deltaSeconds}s")
                return true
            }
        })

        volBrightGesture = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onScroll(
                e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float
            ): Boolean {
                if (e1 == null || abs(dy) < 32) return false
                val onLeft = e1.x < widthPixels() / 2
                val delta = (-dy / 400f).coerceIn(-1f, 1f)
                if (onLeft) {
                    val lp = window.attributes
                    lp.screenBrightness = (lp.screenBrightness + delta).coerceIn(0f, 1f)
                    window.attributes = lp
                    binding.brightnessBar.kind = com.jdx.videoplayer.widget.VerticalBar.Kind.BRIGHTNESS
                    binding.brightnessBar.value = (lp.screenBrightness * 100).toInt()
                    binding.brightnessBar.visibility = View.VISIBLE
                    handler.removeCallbacks(hideBarsRunnable)
                    handler.postDelayed(hideBarsRunnable, 1500)
                } else {
                    val vol = (MPVLib.getVolume() + (delta * 100).toInt()).coerceIn(0, 200)
                    MPVLib.setVolume(vol)
                    binding.volumeBar.kind = com.jdx.videoplayer.widget.VerticalBar.Kind.VOLUME
                    binding.volumeBar.value = vol.coerceAtMost(100)
                    binding.volumeBar.visibility = View.VISIBLE
                    handler.removeCallbacks(hideBarsRunnable)
                    handler.postDelayed(hideBarsRunnable, 1500)
                }
                return true
            }
        })

        // Pinch-to-zoom
        pinchGesture = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                videoZoom = (videoZoom + (detector.scaleFactor - 1f) * 2f).coerceIn(-1f, 4f)
                MPVLib.setDouble("video-zoom", videoZoom.toDouble())
                showOsd("Zoom ${"%.1f".format(videoZoom)}x")
                return true
            }
        })

        binding.gestureLayer.setOnTouchListener { _, e ->
            seekGesture.onTouchEvent(e)
            volBrightGesture.onTouchEvent(e)
            pinchGesture.onTouchEvent(e)
            binding.tapSeekLayout.onTouchEvent(e)
            false
        }
    }

    private val hideBarsRunnable = Runnable {
        binding.brightnessBar.visibility = View.GONE
        binding.volumeBar.visibility = View.GONE
    }

    private fun widthPixels(): Int = resources.displayMetrics.widthPixels

    // --- Controls visibility ----------------------------------------------

    private fun toggleControls() {
        if (controlsVisible) hideControls() else showControls()
    }

    private fun showControls() {
        if (isLocked) return
        controlsVisible = true
        binding.controlsPanel.visibility = View.VISIBLE
        binding.controlsPanel.startAnimation(
            AnimationUtils.loadAnimation(this, android.R.anim.fade_in)
        )
        hideControlsDelayed()
    }

    private fun hideControls() {
        controlsVisible = false
        binding.controlsPanel.startAnimation(
            AnimationUtils.loadAnimation(this, android.R.anim.fade_out)
        )
        binding.controlsPanel.visibility = View.GONE
    }

    private fun hideControlsDelayed() {
        handler.removeCallbacks(hideControlsRunnable2)
        handler.postDelayed(hideControlsRunnable2, 4000)
    }

    private val hideControlsRunnable2 = Runnable {
        if (!binding.seekBar.isPressed && !isLocked) hideControls()
    }

    // --- PiP ---------------------------------------------------------------

    private fun enterPipMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .build()
        try { enterPictureInPictureMode(params) } catch (e: IllegalStateException) {
            L.w(TAG, "PiP not allowed", e)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && currentUri != null) {
            enterPipMode()
        }
    }

    // --- MPVLib.Callbacks -------------------------------------------------

    override fun onFileLoaded() {
        L.i(TAG, "onFileLoaded")
        currentUri?.let { uri ->
            val title = Storage.displayName(this, uri)
            RecentItems.add(RecentItems.Item(uri.toString(), title, 0L))
        }
    }

    override fun onVideoReconfig() {
        // Pick best orientation based on actual video dimensions
        handler.post {
            try {
                val w = MPVLib.getInt("width", 0)
                val h = MPVLib.getInt("height", 0)
                if (w > 0 && h > 0) {
                    requestedOrientation = OrientationPicker.bestOrientationFor(w, h)
                    L.d(TAG, "orientation set for ${w}x${h}")
                }
            } catch (_: Throwable) {}
        }
    }

    override fun onPropertyChange(name: String) {
        when (name) {
            "pause" -> handler.post {
                binding.playPauseBtn.setImageResource(
                    if (MPVLib.isPaused()) R.drawable.ic_play else R.drawable.ic_pause
                )
            }
            "eof-reached" -> handler.post {
                if (MPVLib.getBool("eof-reached")) {
                    // Try next playlist entry; otherwise finish.
                    MPVLib.command("playlist-next", "weak")
                    if (MPVLib.getBool("eof-reached")) finish()
                }
            }
        }
    }

    override fun onEndFile(reason: Int) {
        L.i(TAG, "onEndFile reason=$reason")
        if (reason == 0) {
            // EOF — playlist-next handled in eof-reached property
        }
    }

    override fun onLogMessage(prefix: String, level: String, text: String) {
        L.d("mpv/$prefix", "[$level] ${text.trim()}")
    }

    override fun onPlayerCommand(cmd: PlayerCommands.Cmd) {
        when (cmd) {
            PlayerCommands.Cmd.TOGGLE_PAUSE -> MPVLib.togglePause()
            PlayerCommands.Cmd.STOP -> { MPVLib.stop(); finish() }
            PlayerCommands.Cmd.SEEK_FORWARD_10 -> MPVLib.seekRelative(10.0)
            PlayerCommands.Cmd.SEEK_BACK_10 -> MPVLib.seekRelative(-10.0)
            PlayerCommands.Cmd.SEEK_FORWARD_30 -> MPVLib.seekRelative(30.0)
            PlayerCommands.Cmd.SEEK_BACK_30 -> MPVLib.seekRelative(-30.0)
            PlayerCommands.Cmd.NEXT_TRACK -> MPVLib.command("playlist-next")
            PlayerCommands.Cmd.PREV_TRACK -> MPVLib.command("playlist-prev")
        }
    }

    companion object {
        private const val TAG = "PlayerActivity"
        const val EXTRA_URI = "extra_uri"

        fun launchIntent(context: android.content.Context, uri: Uri): Intent =
            Intent(context, PlayerActivity::class.java)
                .setDataAndType(uri, "video/*")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        /** Launch with a queue of multiple URIs. */
        fun launchQueue(context: android.content.Context, uris: List<Uri>): Intent {
            val first = uris.first()
            PlaylistManager.setQueue(uris.map { it to it.lastPathSegment.orEmpty() })
            return Intent(context, PlayerActivity::class.java)
                .setDataAndType(first, "video/*")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
