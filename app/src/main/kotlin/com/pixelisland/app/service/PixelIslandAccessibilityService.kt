package com.pixelisland.app.service

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.pixelisland.app.data.IslandStateRepository
import com.pixelisland.app.data.SettingsRepository
import com.pixelisland.app.data.resolvePrimaryAndSecondary
import com.pixelisland.app.model.ActivePillKind
import com.pixelisland.app.model.CutoutMetrics
import com.pixelisland.app.model.IslandPresentationMode
import com.pixelisland.app.ui.island.DynamicIslandOverlay
import com.pixelisland.app.ui.theme.PixelIslandTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class PixelIslandAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var settingsRepository: SettingsRepository

    private var overlayView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var systemEventTracker: SystemEventTracker? = null
    private var hideOverlayJob: Job? = null
    private var transientTtlJob: Job? = null

    private data class TransientKey(
        val primary: ActivePillKind,
        val mode: IslandPresentationMode,
        val systemEventTimestamp: Long?,
        val notificationKey: String?,
        val transientWasExpanded: Boolean,
        val simulatedMediaPausedKey: String?,
        val notificationDurationSec: Int
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        settingsRepository = SettingsRepository(applicationContext)

        IslandStateRepository.setServiceRunning(true)
        updateSystemThemeState(resources.configuration)
        updateLandscapeState(resources.configuration)
        refreshCutoutMetrics()
        attachOverlay()

        systemEventTracker?.stop()
        systemEventTracker = SystemEventTracker(applicationContext).also { it.start() }

        serviceScope.launch {
            settingsRepository.settingsFlow.collect { loadedSettings ->
                IslandStateRepository.applySettings(loadedSettings)
            }
        }

        // Single source of truth for transient auto-dismiss TTL (guarantees zero stuck pills).
        serviceScope.launch {
            combine(
                IslandStateRepository.uiState,
                IslandStateRepository.settings
            ) { state, settings ->
                val resolved = resolvePrimaryAndSecondary(state, settings)
                val simPausedKey = state.media
                    ?.takeIf { it.isSimulated && !it.isPlaying }
                    ?.stableKey
                TransientKey(
                    primary = resolved.primary,
                    mode = state.mode,
                    systemEventTimestamp = state.systemEvent?.timestamp,
                    notificationKey = state.notification?.key,
                    transientWasExpanded = state.transientWasExpanded,
                    simulatedMediaPausedKey = simPausedKey,
                    notificationDurationSec = settings.notificationDurationSec.coerceIn(3, 15)
                )
            }
                .distinctUntilChanged()
                .collect { key ->
                    scheduleUnifiedTransientTtl(key)
                }
        }

        serviceScope.launch {
            combine(
                IslandStateRepository.uiState,
                IslandStateRepository.settings
            ) { state, settings ->
                Pair(state, settings)
            }.collect { (state, settings) ->
                updateOverlayLayout(
                    mode = state.mode,
                    hasActiveContent = resolvePrimaryAndSecondary(state, settings).primary != ActivePillKind.NONE,
                    cutout = state.cutout,
                    pillHeightDp = settings.pillHeightDp,
                    offsetXdp = settings.offsetXdp,
                    offsetYdp = settings.offsetYdp
                )
            }
        }
    }

    private fun scheduleUnifiedTransientTtl(key: TransientKey) {
        transientTtlJob?.cancel()
        transientTtlJob = null

        if (key.mode != IslandPresentationMode.COMPACT) return

        when (key.primary) {
            ActivePillKind.SYSTEM_EVENT -> {
                val ts = key.systemEventTimestamp ?: return
                val waitMs = if (key.transientWasExpanded) AFTER_EXPAND_DISMISS_MS else SYSTEM_EVENT_TTL_MS
                transientTtlJob = serviceScope.launch {
                    delay(waitMs)
                    IslandStateRepository.clearSystemEvent(timestamp = ts)
                }
            }
            ActivePillKind.NOTIFICATION -> {
                val notifKey = key.notificationKey ?: return
                val waitMs = if (key.transientWasExpanded) {
                    AFTER_EXPAND_DISMISS_MS
                } else {
                    key.notificationDurationSec * 1000L
                }
                transientTtlJob = serviceScope.launch {
                    delay(waitMs)
                    IslandStateRepository.clearNotification(key = notifKey)
                }
            }
            ActivePillKind.MEDIA -> {
                val pausedKey = key.simulatedMediaPausedKey ?: return
                transientTtlJob = serviceScope.launch {
                    delay(SIMULATED_PAUSED_MEDIA_TTL_MS)
                    val currentMedia = IslandStateRepository.uiState.value.media
                    if (currentMedia != null && currentMedia.isSimulated && !currentMedia.isPlaying &&
                        currentMedia.stableKey == pausedKey
                    ) {
                        IslandStateRepository.clearMedia(currentMedia.packageName)
                    }
                }
            }
            ActivePillKind.CALL,
            ActivePillKind.NONE -> Unit
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: Pixel Island does not inspect or collect screen content.
    }

    override fun onInterrupt() {
        // No-op.
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateSystemThemeState(newConfig)
        updateLandscapeState(newConfig)
        refreshCutoutMetrics()
    }

    private fun updateSystemThemeState(config: Configuration) {
        val isDark = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        IslandStateRepository.updateSystemTheme(isDark)
    }

    override fun onDestroy() {
        super.onDestroy()
        transientTtlJob?.cancel()
        hideOverlayJob?.cancel()
        systemEventTracker?.stop()
        systemEventTracker = null
        detachOverlay()
        IslandStateRepository.setServiceRunning(false)
        serviceScope.cancel()
    }

    private fun updateLandscapeState(config: Configuration) {
        IslandStateRepository.setLandscapeHidden(config.orientation == Configuration.ORIENTATION_LANDSCAPE)
    }

    private fun refreshCutoutMetrics() {
        try {
            val metrics = windowManager.maximumWindowMetrics
            val cutout = metrics.windowInsets.displayCutout
            val topRect = cutout?.boundingRectTop
            if (topRect != null && !topRect.isEmpty) {
                val screenCenterX = metrics.bounds.width() / 2
                IslandStateRepository.updateCutoutMetrics(
                    CutoutMetrics(
                        detected = true,
                        topPx = topRect.top,
                        heightPx = topRect.height(),
                        widthPx = topRect.width(),
                        centerOffsetXPx = topRect.centerX() - screenCenterX
                    )
                )
            } else {
                IslandStateRepository.updateCutoutMetrics(CutoutMetrics(detected = false))
            }
        } catch (_: Exception) {
            IslandStateRepository.updateCutoutMetrics(CutoutMetrics(detected = false))
        }
    }

    private fun attachOverlay() {
        if (overlayView != null) return

        val lifecycleOwner = OverlayLifecycleOwner()
        lifecycleOwner.onCreate()
        lifecycleOwner.onStart()
        lifecycleOwner.onResume()

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            lifecycleOwner.attachToView(this)
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    IslandStateRepository.collapse()
                    false
                } else {
                    false
                }
            }
            setContent {
                val uiState by IslandStateRepository.uiState.collectAsState()
                key(uiState.isSystemDarkTheme, uiState.themeRevision) {
                    PixelIslandTheme(darkTheme = uiState.isSystemDarkTheme, dynamicColor = true) {
                        DynamicIslandOverlay(isDarkTheme = uiState.isSystemDarkTheme)
                    }
                }
            }
        }

        val density = resources.displayMetrics.density
        val defaultY = (8f * density).roundToInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            baseWindowFlags(watchOutside = false),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = defaultY
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        overlayLifecycleOwner = lifecycleOwner
        overlayView = composeView
        layoutParams = params

        try {
            windowManager.addView(composeView, params)
            composeView.visibility = View.GONE
        } catch (_: Exception) {
            detachOverlay()
        }
    }

    private fun updateOverlayLayout(
        mode: IslandPresentationMode,
        hasActiveContent: Boolean,
        cutout: CutoutMetrics,
        pillHeightDp: Float,
        offsetXdp: Float,
        offsetYdp: Float
    ) {
        val view = overlayView ?: return
        val params = layoutParams ?: return

        val shouldShow = hasActiveContent && mode != IslandPresentationMode.HIDDEN
        if (shouldShow) {
            hideOverlayJob?.cancel()
            hideOverlayJob = null
            if (view.visibility != View.VISIBLE) {
                view.visibility = View.VISIBLE
            }
        } else if (view.visibility == View.VISIBLE && hideOverlayJob == null) {
            hideOverlayJob = serviceScope.launch {
                delay(HIDE_ANIMATION_GRACE_MS)
                view.visibility = View.GONE
                hideOverlayJob = null
            }
        }

        val density = resources.displayMetrics.density
        val baseY = if (cutout.detected) {
            (cutout.topPx + (cutout.heightPx / 2f) - ((pillHeightDp * density) / 2f)).roundToInt().coerceAtLeast(0)
        } else {
            (8f * density).roundToInt()
        }

        val targetX = cutout.centerOffsetXPx + (offsetXdp * density).roundToInt()
        val targetY = (baseY + (offsetYdp * density).roundToInt()).coerceAtLeast(0)
        val targetFlags = if (mode == IslandPresentationMode.EXPANDED && shouldShow) {
            baseWindowFlags(watchOutside = true)
        } else if (shouldShow) {
            baseWindowFlags(watchOutside = false)
        } else {
            baseWindowFlags(watchOutside = false) or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }

        if (params.x != targetX || params.y != targetY || params.flags != targetFlags) {
            params.x = targetX
            params.y = targetY
            params.flags = targetFlags
            try {
                windowManager.updateViewLayout(view, params)
            } catch (_: Exception) {
                // View may have just been detached.
            }
        }
    }

    private fun baseWindowFlags(watchOutside: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (watchOutside) {
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        return flags
    }

    private fun detachOverlay() {
        val view = overlayView
        if (view != null) {
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        layoutParams = null
        overlayLifecycleOwner?.let { owner ->
            owner.onPause()
            owner.onStop()
            owner.onDestroy()
        }
        overlayLifecycleOwner = null
    }

    companion object {
        private const val HIDE_ANIMATION_GRACE_MS = 360L
        private const val SYSTEM_EVENT_TTL_MS = 3_500L
        private const val AFTER_EXPAND_DISMISS_MS = 1_000L
        private const val SIMULATED_PAUSED_MEDIA_TTL_MS = 10_000L
    }
}
