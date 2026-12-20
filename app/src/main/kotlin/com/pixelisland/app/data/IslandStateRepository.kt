package com.pixelisland.app.data

import com.pixelisland.app.model.ActivePillKind
import com.pixelisland.app.model.BluetoothDeviceKind
import com.pixelisland.app.model.CallState
import com.pixelisland.app.model.CutoutMetrics
import com.pixelisland.app.model.IslandAction
import com.pixelisland.app.model.IslandPresentationMode
import com.pixelisland.app.model.IslandSettings
import com.pixelisland.app.model.IslandUiState
import com.pixelisland.app.model.MediaControlHandler
import com.pixelisland.app.model.MediaState
import com.pixelisland.app.model.NotificationAlert
import com.pixelisland.app.model.ResolvedIslandActivities
import com.pixelisland.app.model.SystemEventState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Resolves the primary and optional secondary activity visible inside Pixel Island.
 * Priority order: CALL > SYSTEM_EVENT > NOTIFICATION > MEDIA.
 * If the user explicitly focused another active kind (for example by tapping the secondary bubble),
 * that choice is honored while it remains active.
 */
fun resolvePrimaryAndSecondary(
    state: IslandUiState,
    settings: IslandSettings
): ResolvedIslandActivities {
    if (!settings.masterEnabled) {
        return ResolvedIslandActivities(ActivePillKind.NONE, ActivePillKind.NONE)
    }
    if (settings.hideInLandscape && state.isLandscapeHidden) {
        return ResolvedIslandActivities(ActivePillKind.NONE, ActivePillKind.NONE)
    }

    val activeCandidates = buildList {
        if (settings.callsEnabled && state.call != null) {
            add(ActivePillKind.CALL)
        }
        val sysEvent = state.systemEvent
        if (sysEvent != null) {
            val allowed = sysEvent.isSimulated || when (sysEvent) {
                is SystemEventState.Charging -> settings.chargingEnabled
                is SystemEventState.BluetoothConnected -> settings.bluetoothEnabled
            }
            if (allowed) {
                add(ActivePillKind.SYSTEM_EVENT)
            }
        }
        if (state.notification != null && (settings.notificationsEnabled || state.notification.isSimulated)) {
            add(ActivePillKind.NOTIFICATION)
        }
        val media = state.media
        if (settings.mediaEnabled && media != null && state.dismissedMediaKey != media.stableKey) {
            add(ActivePillKind.MEDIA)
        }
    }

    if (activeCandidates.isEmpty()) {
        return ResolvedIslandActivities(ActivePillKind.NONE, ActivePillKind.NONE)
    }

    val primary = if (state.focusedKind != ActivePillKind.NONE && state.focusedKind in activeCandidates) {
        state.focusedKind
    } else {
        activeCandidates.first()
    }

    val secondary = activeCandidates.firstOrNull { it != primary } ?: ActivePillKind.NONE
    return ResolvedIslandActivities(primary = primary, secondary = secondary)
}

object IslandStateRepository {

    private val _uiState = MutableStateFlow(IslandUiState())
    val uiState: StateFlow<IslandUiState> = _uiState.asStateFlow()

    private val _settings = MutableStateFlow(IslandSettings())
    val settings: StateFlow<IslandSettings> = _settings.asStateFlow()

    @Volatile
    var mediaControlHandler: MediaControlHandler? = null

    fun applySettings(newSettings: IslandSettings) {
        _settings.value = newSettings
        _uiState.update { current ->
            val resolved = resolvePrimaryAndSecondary(current, newSettings)
            if (resolved.primary == ActivePillKind.NONE) {
                current.copy(mode = IslandPresentationMode.HIDDEN, focusedKind = ActivePillKind.NONE)
            } else if (current.mode == IslandPresentationMode.HIDDEN) {
                current.copy(mode = IslandPresentationMode.COMPACT, focusedKind = resolved.primary)
            } else {
                current.copy(focusedKind = resolved.primary)
            }
        }
    }

    fun updateCutoutMetrics(metrics: CutoutMetrics) {
        _uiState.update { it.copy(cutout = metrics) }
    }

    fun setServiceRunning(running: Boolean) {
        _uiState.update { it.copy(serviceRunning = running) }
    }

    fun updateSystemTheme(isDark: Boolean) {
        _uiState.update { current ->
            current.copy(
                isSystemDarkTheme = isDark,
                themeRevision = current.themeRevision + 1L
            )
        }
    }

    fun setLandscapeHidden(hidden: Boolean) {
        _uiState.update { current ->
            val next = current.copy(isLandscapeHidden = hidden)
            val resolved = resolvePrimaryAndSecondary(next, _settings.value)
            if (resolved.primary == ActivePillKind.NONE) {
                next.copy(mode = IslandPresentationMode.HIDDEN)
            } else if (next.mode == IslandPresentationMode.HIDDEN) {
                next.copy(mode = IslandPresentationMode.COMPACT, focusedKind = resolved.primary)
            } else {
                next
            }
        }
    }

    fun notifyExpandedInteraction() {
        _uiState.update { current ->
            current.copy(lastInteractionNonce = current.lastInteractionNonce + 1L)
        }
    }

    fun updateCall(call: CallState) {
        _uiState.update { current ->
            val nextMode = if (!_settings.value.masterEnabled || !_settings.value.callsEnabled) {
                current.mode
            } else if (current.mode == IslandPresentationMode.EXPANDED) {
                IslandPresentationMode.EXPANDED
            } else {
                IslandPresentationMode.COMPACT
            }
            val next = current.copy(
                call = call,
                focusedKind = ActivePillKind.CALL,
                mode = nextMode
            )
            val resolved = resolvePrimaryAndSecondary(next, _settings.value)
            next.copy(
                mode = if (resolved.primary == ActivePillKind.NONE) IslandPresentationMode.HIDDEN else next.mode
            )
        }
    }

    fun clearCall(key: String? = null) {
        _uiState.update { current ->
            if (key != null && current.call?.key != key) return@update current
            val next = current.copy(call = null, focusedKind = ActivePillKind.NONE)
            val resolved = resolvePrimaryAndSecondary(next, _settings.value)
            next.copy(
                focusedKind = resolved.primary,
                mode = if (resolved.primary == ActivePillKind.NONE) {
                    IslandPresentationMode.HIDDEN
                } else {
                    IslandPresentationMode.COMPACT
                }
            )
        }
    }

    fun postSystemEvent(event: SystemEventState) {
        _uiState.update { current ->
            val draft = current.copy(
                systemEvent = event,
                transientWasExpanded = false,
                focusedKind = if (current.call != null && _settings.value.callsEnabled) {
                    ActivePillKind.CALL
                } else {
                    ActivePillKind.SYSTEM_EVENT
                }
            )
            val resolved = resolvePrimaryAndSecondary(draft, _settings.value)
            val nextMode = when {
                resolved.primary == ActivePillKind.NONE -> IslandPresentationMode.HIDDEN
                current.mode == IslandPresentationMode.EXPANDED -> IslandPresentationMode.EXPANDED
                else -> IslandPresentationMode.COMPACT
            }
            draft.copy(focusedKind = resolved.primary, mode = nextMode)
        }
    }

    fun updateBluetoothBattery(deviceAddress: String, batteryPercent: Int) {
        if (batteryPercent !in 0..100) return
        _uiState.update { current ->
            val sys = current.systemEvent as? SystemEventState.BluetoothConnected ?: return@update current
            if (sys.deviceAddress != null && sys.deviceAddress.equals(deviceAddress, ignoreCase = true)) {
                current.copy(systemEvent = sys.copy(batteryPercent = batteryPercent))
            } else {
                current
            }
        }
    }

    fun updateBluetoothPhoto(deviceNameOrTitle: String, photo: android.graphics.Bitmap) {
        _uiState.update { current ->
            val sys = current.systemEvent as? SystemEventState.BluetoothConnected ?: return@update current
            val normA = BluetoothIconCache.normalizeKey(sys.deviceName)
            val normB = BluetoothIconCache.normalizeKey(deviceNameOrTitle)
            if (normA.isNotEmpty() && normB.isNotEmpty() && (normA.contains(normB) || normB.contains(normA))) {
                current.copy(systemEvent = sys.copy(devicePhoto = photo))
            } else {
                current
            }
        }
    }

    fun clearSystemEvent(
        timestamp: Long? = null,
        onlyIfNotExpanded: Boolean = false,
        chargingOnly: Boolean = false,
        bluetoothOnly: Boolean = false
    ) {
        _uiState.update { current ->
            val existing = current.systemEvent ?: return@update current
            if (timestamp != null && existing.timestamp != timestamp) return@update current
            if (chargingOnly && existing !is SystemEventState.Charging) return@update current
            if (bluetoothOnly && existing !is SystemEventState.BluetoothConnected) return@update current
            if (onlyIfNotExpanded && current.mode == IslandPresentationMode.EXPANDED &&
                current.focusedKind == ActivePillKind.SYSTEM_EVENT
            ) {
                return@update current
            }
            val next = current.copy(
                systemEvent = null,
                transientWasExpanded = false,
                focusedKind = if (current.focusedKind == ActivePillKind.SYSTEM_EVENT) {
                    ActivePillKind.NONE
                } else {
                    current.focusedKind
                }
            )
            val resolved = resolvePrimaryAndSecondary(next, _settings.value)
            next.copy(
                focusedKind = resolved.primary,
                mode = if (resolved.primary == ActivePillKind.NONE) {
                    IslandPresentationMode.HIDDEN
                } else {
                    IslandPresentationMode.COMPACT
                }
            )
        }
    }

    fun updateMedia(media: MediaState) {
        _uiState.update { current ->
            val currentMedia = current.media
            val shouldResetDismiss = currentMedia?.stableKey != media.stableKey ||
                (media.isPlaying && !currentMedia.isPlaying)
            val nextDismissed = if (shouldResetDismiss) null else current.dismissedMediaKey
            val draft = current.copy(media = media, dismissedMediaKey = nextDismissed)
            val resolved = resolvePrimaryAndSecondary(draft, _settings.value)
            val nextMode = when {
                resolved.primary == ActivePillKind.NONE -> IslandPresentationMode.HIDDEN
                current.mode == IslandPresentationMode.HIDDEN -> IslandPresentationMode.COMPACT
                else -> current.mode
            }
            draft.copy(focusedKind = resolved.primary, mode = nextMode)
        }
    }

    fun clearMedia(packageName: String? = null) {
        _uiState.update { current ->
            if (packageName != null && current.media?.packageName != packageName) return@update current
            val next = current.copy(
                media = null,
                dismissedMediaKey = null,
                focusedKind = if (current.focusedKind == ActivePillKind.MEDIA) ActivePillKind.NONE else current.focusedKind
            )
            val resolved = resolvePrimaryAndSecondary(next, _settings.value)
            next.copy(
                focusedKind = resolved.primary,
                mode = if (resolved.primary == ActivePillKind.NONE) {
                    IslandPresentationMode.HIDDEN
                } else {
                    IslandPresentationMode.COMPACT
                }
            )
        }
    }

    fun postNotification(alert: NotificationAlert) {
        _uiState.update { current ->
            val draft = current.copy(
                notification = alert,
                transientWasExpanded = false,
                focusedKind = when {
                    current.call != null && _settings.value.callsEnabled -> ActivePillKind.CALL
                    current.systemEvent != null -> ActivePillKind.SYSTEM_EVENT
                    else -> ActivePillKind.NOTIFICATION
                }
            )
            val resolved = resolvePrimaryAndSecondary(draft, _settings.value)
            val nextMode = when {
                resolved.primary == ActivePillKind.NONE -> IslandPresentationMode.HIDDEN
                current.mode == IslandPresentationMode.EXPANDED -> IslandPresentationMode.EXPANDED
                else -> IslandPresentationMode.COMPACT
            }
            draft.copy(focusedKind = resolved.primary, mode = nextMode)
        }
    }

    fun clearNotification(key: String? = null, onlyIfNotExpanded: Boolean = false) {
        _uiState.update { current ->
            if (key != null && current.notification?.key != key) return@update current
            if (onlyIfNotExpanded && current.mode == IslandPresentationMode.EXPANDED &&
                current.focusedKind == ActivePillKind.NOTIFICATION
            ) {
                return@update current
            }
            val next = current.copy(
                notification = null,
                transientWasExpanded = false,
                focusedKind = if (current.focusedKind == ActivePillKind.NOTIFICATION) {
                    ActivePillKind.NONE
                } else {
                    current.focusedKind
                }
            )
            val resolved = resolvePrimaryAndSecondary(next, _settings.value)
            next.copy(
                focusedKind = resolved.primary,
                mode = if (resolved.primary == ActivePillKind.NONE) {
                    IslandPresentationMode.HIDDEN
                } else {
                    IslandPresentationMode.COMPACT
                }
            )
        }
    }

    fun toggleExpanded() {
        _uiState.update { current ->
            val resolved = resolvePrimaryAndSecondary(current, _settings.value)
            if (resolved.primary == ActivePillKind.NONE) {
                return@update current.copy(mode = IslandPresentationMode.HIDDEN)
            }
            val expanding = current.mode != IslandPresentationMode.EXPANDED
            val isTransient = resolved.primary == ActivePillKind.SYSTEM_EVENT ||
                resolved.primary == ActivePillKind.NOTIFICATION
            current.copy(
                mode = if (expanding) IslandPresentationMode.EXPANDED else IslandPresentationMode.COMPACT,
                focusedKind = resolved.primary,
                lastInteractionNonce = if (expanding) current.lastInteractionNonce + 1L else current.lastInteractionNonce,
                transientWasExpanded = if (expanding && isTransient) true else current.transientWasExpanded
            )
        }
    }

    fun collapse() {
        _uiState.update { current ->
            if (current.mode == IslandPresentationMode.EXPANDED) {
                current.copy(mode = IslandPresentationMode.COMPACT)
            } else {
                current
            }
        }
    }

    fun setFocusedKind(kind: ActivePillKind, expand: Boolean = false) {
        _uiState.update { current ->
            val draft = current.copy(focusedKind = kind)
            val resolved = resolvePrimaryAndSecondary(draft, _settings.value)
            draft.copy(
                focusedKind = resolved.primary,
                mode = when {
                    resolved.primary == ActivePillKind.NONE -> IslandPresentationMode.HIDDEN
                    expand -> IslandPresentationMode.EXPANDED
                    else -> IslandPresentationMode.COMPACT
                },
                lastInteractionNonce = if (expand) current.lastInteractionNonce + 1L else current.lastInteractionNonce
            )
        }
    }

    fun dismissCurrent() {
        _uiState.update { current ->
            val resolved = resolvePrimaryAndSecondary(current, _settings.value)
            val updated = when (resolved.primary) {
                ActivePillKind.SYSTEM_EVENT -> current.copy(systemEvent = null, focusedKind = ActivePillKind.NONE)
                ActivePillKind.NOTIFICATION -> current.copy(notification = null, focusedKind = ActivePillKind.NONE)
                ActivePillKind.CALL -> current.copy(call = null, focusedKind = ActivePillKind.NONE)
                ActivePillKind.MEDIA -> current.copy(
                    dismissedMediaKey = current.media?.stableKey,
                    focusedKind = ActivePillKind.NONE
                )
                ActivePillKind.NONE -> current
            }
            val nextResolved = resolvePrimaryAndSecondary(updated, _settings.value)
            updated.copy(
                focusedKind = nextResolved.primary,
                mode = if (nextResolved.primary == ActivePillKind.NONE) {
                    IslandPresentationMode.HIDDEN
                } else {
                    IslandPresentationMode.COMPACT
                }
            )
        }
    }

    // ---- Media Controls (handles both live MediaSession and simulated demo state) ----

    fun mediaTogglePlayPause() {
        val currentMedia = _uiState.value.media ?: return
        notifyExpandedInteraction()
        if (currentMedia.isSimulated) {
            _uiState.update { state ->
                val m = state.media ?: return@update state
                val nowElapsed = try {
                    android.os.SystemClock.elapsedRealtime()
                } catch (_: Throwable) {
                    0L
                }
                val newPos = if (m.isPlaying && m.lastUpdateElapsedRealtime > 0L) {
                    (m.positionMs + (nowElapsed - m.lastUpdateElapsedRealtime)).coerceAtMost(m.durationMs)
                } else {
                    m.positionMs
                }
                state.copy(
                    media = m.copy(
                        isPlaying = !m.isPlaying,
                        positionMs = newPos,
                        lastUpdateElapsedRealtime = nowElapsed
                    )
                )
            }
        } else {
            mediaControlHandler?.togglePlayPause()
        }
    }

    fun mediaSkipNext() {
        val currentMedia = _uiState.value.media ?: return
        notifyExpandedInteraction()
        if (currentMedia.isSimulated) {
            val nowElapsed = try {
                android.os.SystemClock.elapsedRealtime()
            } catch (_: Throwable) {
                0L
            }
            val nextTrack = if (currentMedia.title == "Midnight Horizon") {
                currentMedia.copy(
                    title = "Material Nights",
                    artist = "Pixel Sound Lab",
                    positionMs = 0L,
                    durationMs = 198_000L,
                    lastUpdateElapsedRealtime = nowElapsed,
                    accentColorArgb = 0xFF7CB7FF.toInt()
                )
            } else {
                currentMedia.copy(
                    title = "Midnight Horizon",
                    artist = "Luna Nova",
                    positionMs = 0L,
                    durationMs = 214_000L,
                    lastUpdateElapsedRealtime = nowElapsed,
                    accentColorArgb = 0xFFB8A1FF.toInt()
                )
            }
            _uiState.update { it.copy(media = nextTrack) }
        } else {
            mediaControlHandler?.skipNext()
        }
    }

    fun mediaSkipPrevious() {
        val currentMedia = _uiState.value.media ?: return
        notifyExpandedInteraction()
        if (currentMedia.isSimulated) {
            val nowElapsed = try {
                android.os.SystemClock.elapsedRealtime()
            } catch (_: Throwable) {
                0L
            }
            _uiState.update { state ->
                val m = state.media ?: return@update state
                state.copy(media = m.copy(positionMs = 0L, lastUpdateElapsedRealtime = nowElapsed))
            }
        } else {
            mediaControlHandler?.skipPrevious()
        }
    }

    fun mediaSeekTo(positionMs: Long) {
        val currentMedia = _uiState.value.media ?: return
        notifyExpandedInteraction()
        if (currentMedia.isSimulated) {
            val nowElapsed = try {
                android.os.SystemClock.elapsedRealtime()
            } catch (_: Throwable) {
                0L
            }
            _uiState.update { state ->
                val m = state.media ?: return@update state
                state.copy(
                    media = m.copy(
                        positionMs = positionMs.coerceIn(0L, m.durationMs.coerceAtLeast(1L)),
                        lastUpdateElapsedRealtime = nowElapsed
                    )
                )
            }
        } else {
            mediaControlHandler?.seekTo(positionMs)
        }
    }

    fun mediaOpenApp() {
        collapse()
        if (_uiState.value.media?.isSimulated == false) {
            mediaControlHandler?.openApp()
        }
    }

    // ---- Built-in Demo / Simulator Triggers ----

    fun simulateMedia() {
        val nowElapsed = try {
            android.os.SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            0L
        }
        updateMedia(
            MediaState(
                packageName = "com.pixelisland.demo.music",
                appName = "YouTube Music",
                title = "Midnight Horizon",
                artist = "Luna Nova",
                albumArt = createSimulatedAlbumArt(),
                isPlaying = true,
                positionMs = 46_000L,
                durationMs = 214_000L,
                lastUpdateElapsedRealtime = nowElapsed,
                accentColorArgb = 0xFFB8A1FF.toInt(),
                isSimulated = true
            )
        )
        setFocusedKind(ActivePillKind.MEDIA, expand = false)
    }

    private fun createSimulatedAlbumArt(): android.graphics.Bitmap? {
        return try {
            val size = 128
            val bitmap = android.graphics.Bitmap.createBitmap(
                size,
                size,
                android.graphics.Bitmap.Config.ARGB_8888
            )
            val canvas = android.graphics.Canvas(bitmap)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    intArrayOf(
                        android.graphics.Color.parseColor("#5C7CFA"),
                        android.graphics.Color.parseColor("#9C7DFF"),
                        android.graphics.Color.parseColor("#6CE5FF")
                    ),
                    null,
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
            val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(95, 255, 255, 255)
            }
            canvas.drawCircle(size * 0.72f, size * 0.28f, size * 0.34f, glowPaint)
            canvas.drawCircle(size * 0.26f, size * 0.78f, size * 0.26f, glowPaint)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    fun simulateVoiceCall() {
        val key = "sim-voice-call"
        updateCall(
            CallState(
                key = key,
                callerName = "Sofía Ramírez",
                subtitle = "Llamada de voz en curso",
                appName = "Teléfono",
                packageName = "com.google.android.dialer",
                isVideoCall = false,
                isIncoming = false,
                startTimeMillis = System.currentTimeMillis() - 18_000L,
                muteAction = IslandAction(
                    label = "Silenciar",
                    pendingIntent = null,
                    onSimulatedClick = {
                        notifyExpandedInteraction()
                        toggleSimulatedMute()
                    }
                ),
                speakerAction = IslandAction(
                    label = "Altavoz",
                    pendingIntent = null,
                    onSimulatedClick = {
                        notifyExpandedInteraction()
                        toggleSimulatedSpeaker()
                    }
                ),
                declineOrHangupAction = IslandAction(
                    label = "Colgar",
                    pendingIntent = null,
                    isDestructive = true,
                    onSimulatedClick = { clearCall(key) }
                ),
                isSimulated = true
            )
        )
    }

    fun simulateVideoCall() {
        val key = "sim-video-call"
        updateCall(
            CallState(
                key = key,
                callerName = "Equipo Diseño Pixel",
                subtitle = "Reunión de video",
                appName = "Google Meet",
                packageName = "com.google.android.apps.meetings",
                isVideoCall = true,
                isIncoming = false,
                startTimeMillis = System.currentTimeMillis() - 74_000L,
                muteAction = IslandAction(
                    label = "Mic",
                    pendingIntent = null,
                    onSimulatedClick = {
                        notifyExpandedInteraction()
                        toggleSimulatedMute()
                    }
                ),
                speakerAction = IslandAction(
                    label = "Altavoz",
                    pendingIntent = null,
                    onSimulatedClick = {
                        notifyExpandedInteraction()
                        toggleSimulatedSpeaker()
                    }
                ),
                declineOrHangupAction = IslandAction(
                    label = "Salir",
                    pendingIntent = null,
                    isDestructive = true,
                    onSimulatedClick = { clearCall(key) }
                ),
                isSimulated = true
            )
        )
    }

    fun simulateCharging() {
        postSystemEvent(
            SystemEventState.Charging(
                levelPercent = 84,
                chargingLabel = "Carga rápida · USB-C",
                isWireless = false,
                isFastCharging = true,
                isSimulated = true
            )
        )
    }

    fun simulateBluetooth() {
        postSystemEvent(
            SystemEventState.BluetoothConnected(
                deviceName = "Pixel Buds Pro 2",
                batteryPercent = 92,
                deviceKind = BluetoothDeviceKind.EARBUDS,
                isSimulated = true
            )
        )
    }

    fun simulateNotification() {
        val key = "sim-notification"
        postNotification(
            NotificationAlert(
                key = key,
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                title = "Daniel Morales",
                text = "¡Qué increíble se ve la Pixel Island en el Pixel 11 Pro!",
                timestamp = System.currentTimeMillis(),
                actions = listOf(
                    IslandAction(
                        label = "Marcar leído",
                        pendingIntent = null,
                        isPositive = true,
                        onSimulatedClick = { clearNotification(key) }
                    )
                ),
                isSimulated = true
            )
        )
    }

    fun clearSimulation() {
        _uiState.update { current ->
            val next = current.copy(
                call = if (current.call?.isSimulated == true) null else current.call,
                systemEvent = if (current.systemEvent?.isSimulated == true) null else current.systemEvent,
                media = if (current.media?.isSimulated == true) null else current.media,
                notification = if (current.notification?.isSimulated == true) null else current.notification,
                focusedKind = ActivePillKind.NONE,
                dismissedMediaKey = null
            )
            val resolved = resolvePrimaryAndSecondary(next, _settings.value)
            next.copy(
                focusedKind = resolved.primary,
                mode = if (resolved.primary == ActivePillKind.NONE) {
                    IslandPresentationMode.HIDDEN
                } else {
                    IslandPresentationMode.COMPACT
                }
            )
        }
    }

    private fun toggleSimulatedMute() {
        _uiState.update { current ->
            val call = current.call ?: return@update current
            current.copy(call = call.copy(isMuted = !call.isMuted))
        }
    }

    private fun toggleSimulatedSpeaker() {
        _uiState.update { current ->
            val call = current.call ?: return@update current
            current.copy(call = call.copy(isSpeakerOn = !call.isSpeakerOn))
        }
    }
}
