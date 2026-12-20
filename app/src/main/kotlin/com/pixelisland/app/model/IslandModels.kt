package com.pixelisland.app.model

import android.app.PendingIntent
import android.graphics.Bitmap

enum class IslandPresentationMode {
    HIDDEN,
    COMPACT,
    EXPANDED
}

enum class ActivePillKind {
    NONE,
    CALL,
    SYSTEM_EVENT,
    NOTIFICATION,
    MEDIA
}

enum class BluetoothDeviceKind {
    EARBUDS,
    HEADPHONES,
    SPEAKER,
    WATCH,
    CAR,
    GAMEPAD,
    KEYBOARD,
    MOUSE,
    COMPUTER,
    PHONE,
    ACCESSORY
}

sealed interface SystemEventState {
    val timestamp: Long
    val isSimulated: Boolean

    data class Charging(
        val levelPercent: Int,
        val chargingLabel: String,
        val isWireless: Boolean,
        val isFastCharging: Boolean,
        override val timestamp: Long = System.currentTimeMillis(),
        override val isSimulated: Boolean = false
    ) : SystemEventState

    data class BluetoothConnected(
        val deviceName: String,
        val batteryPercent: Int?,
        val deviceKind: BluetoothDeviceKind,
        val deviceAddress: String? = null,
        val devicePhoto: Bitmap? = null,
        override val timestamp: Long = System.currentTimeMillis(),
        override val isSimulated: Boolean = false
    ) : SystemEventState
}

data class IslandAction(
    val label: String,
    val pendingIntent: PendingIntent?,
    val isPositive: Boolean = false,
    val isDestructive: Boolean = false,
    val onSimulatedClick: (() -> Unit)? = null
)

data class CallState(
    val key: String,
    val callerName: String,
    val subtitle: String,
    val appName: String,
    val packageName: String,
    val isVideoCall: Boolean,
    val isIncoming: Boolean,
    val startTimeMillis: Long,
    val avatar: Bitmap? = null,
    val contentIntent: PendingIntent? = null,
    val answerAction: IslandAction? = null,
    val declineOrHangupAction: IslandAction? = null,
    val muteAction: IslandAction? = null,
    val speakerAction: IslandAction? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isSimulated: Boolean = false
)

data class MediaState(
    val packageName: String,
    val appName: String,
    val title: String,
    val artist: String,
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastUpdateElapsedRealtime: Long = 0L,
    val accentColorArgb: Int? = null,
    val isSimulated: Boolean = false
) {
    val stableKey: String
        get() = "$packageName:$title"
}

data class NotificationAlert(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val icon: Bitmap? = null,
    val contentIntent: PendingIntent? = null,
    val actions: List<IslandAction> = emptyList(),
    val isSimulated: Boolean = false
)

data class CutoutMetrics(
    val detected: Boolean = false,
    val topPx: Int = 0,
    val heightPx: Int = 0,
    val widthPx: Int = 0,
    val centerOffsetXPx: Int = 0
)

data class IslandSettings(
    val masterEnabled: Boolean = true,
    val mediaEnabled: Boolean = true,
    val callsEnabled: Boolean = true,
    val chargingEnabled: Boolean = true,
    val bluetoothEnabled: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val hideInLandscape: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val offsetXdp: Float = 0f,
    val offsetYdp: Float = 0f,
    val pillHeightDp: Float = 41f,
    val cornerRadiusDp: Float = 24f,
    val islandOpacity: Float = 0.76f,
    val notificationDurationSec: Int = 5
)

data class IslandUiState(
    val call: CallState? = null,
    val systemEvent: SystemEventState? = null,
    val media: MediaState? = null,
    val notification: NotificationAlert? = null,
    val mode: IslandPresentationMode = IslandPresentationMode.HIDDEN,
    val focusedKind: ActivePillKind = ActivePillKind.NONE,
    val dismissedMediaKey: String? = null,
    val isLandscapeHidden: Boolean = false,
    val cutout: CutoutMetrics = CutoutMetrics(),
    val serviceRunning: Boolean = false,
    val lastInteractionNonce: Long = 0L,
    val transientWasExpanded: Boolean = false,
    val isSystemDarkTheme: Boolean = true,
    val themeRevision: Long = 0L
)

data class ResolvedIslandActivities(
    val primary: ActivePillKind,
    val secondary: ActivePillKind
)

interface MediaControlHandler {
    fun togglePlayPause()
    fun skipNext()
    fun skipPrevious()
    fun seekTo(positionMs: Long)
    fun openApp()
}
