package com.pixelisland.app.service

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.pixelisland.app.data.IslandStateRepository
import com.pixelisland.app.model.MediaControlHandler
import com.pixelisland.app.model.MediaState

enum class MediaSessionDecision {
    SHOW_ACTIVE,
    SHOW_PAUSED_WITH_TIMEOUT,
    IGNORE,
    HIDE_IMMEDIATELY
}

/**
 * Pure Kotlin policy preventing cold-opened media apps (e.g., opening Spotify without pressing play)
 * from popping up the island, while keeping a short grace window after active playback is paused.
 */
class MediaSessionLifecyclePolicy {
    private val playedPackages = mutableSetOf<String>()

    fun onPlaybackObserved(
        packageName: String,
        isPlaying: Boolean,
        isPaused: Boolean
    ): MediaSessionDecision {
        return when {
            isPlaying -> {
                playedPackages.add(packageName)
                MediaSessionDecision.SHOW_ACTIVE
            }
            isPaused -> {
                if (packageName in playedPackages) {
                    MediaSessionDecision.SHOW_PAUSED_WITH_TIMEOUT
                } else {
                    MediaSessionDecision.IGNORE
                }
            }
            else -> {
                playedPackages.remove(packageName)
                MediaSessionDecision.HIDE_IMMEDIATELY
            }
        }
    }

    fun onPauseTimeoutExpired(packageName: String) {
        playedPackages.remove(packageName)
    }

    fun onSessionDestroyed(packageName: String) {
        playedPackages.remove(packageName)
    }

    fun clear() {
        playedPackages.clear()
    }
}

class MediaSessionTracker(
    private val context: Context,
    private val listenerComponent: ComponentName
) : MediaControlHandler {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val trackedControllers = mutableListOf<MediaController>()
    private val lifecyclePolicy = MediaSessionLifecyclePolicy()

    private var pendingPauseHidePackage: String? = null
    private val pauseHideRunnable = Runnable {
        val pkg = pendingPauseHidePackage ?: return@Runnable
        pendingPauseHidePackage = null
        lifecyclePolicy.onPauseTimeoutExpired(pkg)
        val currentMedia = IslandStateRepository.uiState.value.media
        if (currentMedia != null && !currentMedia.isSimulated && currentMedia.packageName == pkg) {
            IslandStateRepository.clearMedia(pkg)
        }
    }

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        refreshControllers(controllers.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            reselectBestController()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            reselectBestController()
        }

        override fun onSessionDestroyed() {
            reselectBestController()
        }
    }

    fun start() {
        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                ?: return
            sessionManager = manager
            IslandStateRepository.mediaControlHandler = this
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, listenerComponent, mainHandler)
            refreshControllers(manager.getActiveSessions(listenerComponent))
        } catch (_: SecurityException) {
            // Notification listener permission may not be granted yet.
        }
    }

    fun stop() {
        cancelPauseHideTimer()
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: Exception) {
            // Ignore cleanup failures.
        }
        trackedControllers.forEach { controller ->
            try {
                controller.unregisterCallback(controllerCallback)
            } catch (_: Exception) {
            }
        }
        trackedControllers.clear()
        activeController = null
        lifecyclePolicy.clear()
        if (IslandStateRepository.mediaControlHandler === this) {
            IslandStateRepository.mediaControlHandler = null
        }
    }

    private fun refreshControllers(controllers: List<MediaController>) {
        val currentPackages = controllers.mapTo(mutableSetOf()) { it.packageName }
        trackedControllers.forEach { old ->
            try {
                old.unregisterCallback(controllerCallback)
            } catch (_: Exception) {
            }
            if (old.packageName !in currentPackages) {
                lifecyclePolicy.onSessionDestroyed(old.packageName)
            }
        }
        trackedControllers.clear()
        trackedControllers.addAll(controllers)
        trackedControllers.forEach { controller ->
            try {
                controller.registerCallback(controllerCallback, mainHandler)
            } catch (_: Exception) {
            }
        }
        reselectBestController()
    }

    private fun reselectBestController() {
        var selected: MediaController? = null
        var selectedDecision = MediaSessionDecision.IGNORE

        // 1. Prefer any actively playing session
        for (controller in trackedControllers) {
            val isPlaying = isPlayingState(controller.playbackState)
            if (isPlaying && controller.metadata != null) {
                selected = controller
                selectedDecision = lifecyclePolicy.onPlaybackObserved(
                    packageName = controller.packageName,
                    isPlaying = true,
                    isPaused = false
                )
                break
            }
        }

        // 2. Otherwise inspect paused/stopped sessions through the lifecycle policy
        if (selected == null) {
            for (controller in trackedControllers) {
                val isPaused = controller.playbackState?.state == PlaybackState.STATE_PAUSED
                val decision = lifecyclePolicy.onPlaybackObserved(
                    packageName = controller.packageName,
                    isPlaying = false,
                    isPaused = isPaused
                )
                if (decision == MediaSessionDecision.SHOW_PAUSED_WITH_TIMEOUT && controller.metadata != null) {
                    selected = controller
                    selectedDecision = decision
                    break
                }
            }
        }

        activeController = selected

        when (selectedDecision) {
            MediaSessionDecision.SHOW_ACTIVE -> {
                cancelPauseHideTimer()
                pushCurrentState()
            }
            MediaSessionDecision.SHOW_PAUSED_WITH_TIMEOUT -> {
                val controller = selected ?: return
                pushCurrentState()
                schedulePauseHideTimer(controller.packageName)
            }
            MediaSessionDecision.IGNORE,
            MediaSessionDecision.HIDE_IMMEDIATELY -> {
                cancelPauseHideTimer()
                val currentMedia = IslandStateRepository.uiState.value.media
                if (currentMedia != null && !currentMedia.isSimulated) {
                    IslandStateRepository.clearMedia()
                }
            }
        }
    }

    private fun schedulePauseHideTimer(packageName: String) {
        if (pendingPauseHidePackage == packageName) return
        cancelPauseHideTimer()
        pendingPauseHidePackage = packageName
        mainHandler.postDelayed(pauseHideRunnable, PAUSE_HIDE_TIMEOUT_MS)
    }

    private fun cancelPauseHideTimer() {
        mainHandler.removeCallbacks(pauseHideRunnable)
        pendingPauseHidePackage = null
    }

    private fun pushCurrentState() {
        val controller = activeController ?: return
        val metadata = controller.metadata ?: return
        val playbackState = controller.playbackState

        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return

        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: resolveAppName(context, controller.packageName)

        val albumArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        val durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val positionMs = playbackState?.position?.coerceAtLeast(0L) ?: 0L
        val lastUpdate = playbackState?.lastPositionUpdateTime?.takeIf { it > 0L }
            ?: SystemClock.elapsedRealtime()
        val isPlaying = isPlayingState(playbackState)

        IslandStateRepository.updateMedia(
            MediaState(
                packageName = controller.packageName,
                appName = resolveAppName(context, controller.packageName),
                title = title,
                artist = artist,
                albumArt = albumArt,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                lastUpdateElapsedRealtime = lastUpdate,
                accentColorArgb = albumArt?.let { sampleAccentColor(it) },
                isSimulated = false
            )
        )
    }

    private fun isPlayingState(state: PlaybackState?): Boolean {
        val code = state?.state ?: return false
        return code == PlaybackState.STATE_PLAYING ||
            code == PlaybackState.STATE_BUFFERING ||
            code == PlaybackState.STATE_FAST_FORWARDING ||
            code == PlaybackState.STATE_REWINDING
    }

    private fun sampleAccentColor(bitmap: Bitmap): Int? {
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            val hsv = FloatArray(3)
            for (x in 0 until scaled.width) {
                for (y in 0 until scaled.height) {
                    val pixel = scaled.getPixel(x, y)
                    Color.colorToHSV(pixel, hsv)
                    if (hsv[1] > 0.25f && hsv[2] > 0.25f && hsv[2] < 0.95f) {
                        rSum += Color.red(pixel)
                        gSum += Color.green(pixel)
                        bSum += Color.blue(pixel)
                        count++
                    }
                }
            }
            if (scaled !== bitmap) scaled.recycle()
            if (count == 0L) return null
            val avg = Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
            Color.colorToHSV(avg, hsv)
            hsv[1] = hsv[1].coerceIn(0.35f, 0.78f)
            hsv[2] = hsv[2].coerceAtLeast(0.75f)
            Color.HSVToColor(hsv)
        } catch (_: Exception) {
            null
        }
    }

    override fun togglePlayPause() {
        val controller = activeController ?: return
        if (isPlayingState(controller.playbackState)) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    override fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    override fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    override fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs)
    }

    override fun openApp() {
        val controller = activeController ?: return
        val sessionActivity = controller.sessionActivity
        if (sessionActivity != null) {
            try {
                sessionActivity.send()
                return
            } catch (_: Exception) {
            }
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(controller.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        }
    }

    companion object {
        const val PAUSE_HIDE_TIMEOUT_MS = 10_000L
    }
}
