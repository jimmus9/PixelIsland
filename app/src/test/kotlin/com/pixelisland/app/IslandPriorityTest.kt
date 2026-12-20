package com.pixelisland.app

import com.pixelisland.app.data.IslandStateRepository
import com.pixelisland.app.data.resolvePrimaryAndSecondary
import com.pixelisland.app.model.ActivePillKind
import com.pixelisland.app.model.BluetoothDeviceKind
import com.pixelisland.app.model.CallState
import com.pixelisland.app.model.IslandSettings
import com.pixelisland.app.model.IslandUiState
import com.pixelisland.app.model.MediaState
import com.pixelisland.app.model.NotificationAlert
import com.pixelisland.app.model.SystemEventState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandPriorityTest {

    private fun sampleCall() = CallState(
        key = "call-1",
        callerName = "Sofía",
        subtitle = "En curso",
        appName = "Teléfono",
        packageName = "com.google.android.dialer",
        isVideoCall = false,
        isIncoming = false,
        startTimeMillis = 1000L
    )

    private fun sampleMedia(title: String = "Track A") = MediaState(
        packageName = "com.spotify.music",
        appName = "Spotify",
        title = title,
        artist = "Artist",
        isPlaying = true
    )

    private fun sampleNotification() = NotificationAlert(
        key = "notif-1",
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        title = "Daniel",
        text = "Hola!",
        timestamp = 1000L
    )

    @Test
    fun `empty state resolves to NONE`() {
        val result = resolvePrimaryAndSecondary(IslandUiState(), IslandSettings())
        assertEquals(ActivePillKind.NONE, result.primary)
        assertEquals(ActivePillKind.NONE, result.secondary)
    }

    @Test
    fun `call takes priority over notification and media with secondary bubble`() {
        val state = IslandUiState(
            call = sampleCall(),
            notification = sampleNotification(),
            media = sampleMedia()
        )
        val result = resolvePrimaryAndSecondary(state, IslandSettings(notificationsEnabled = true))
        assertEquals(ActivePillKind.CALL, result.primary)
        assertEquals(ActivePillKind.NOTIFICATION, result.secondary)
    }

    @Test
    fun `notification takes priority over media with media as secondary`() {
        val state = IslandUiState(
            notification = sampleNotification(),
            media = sampleMedia()
        )
        val result = resolvePrimaryAndSecondary(state, IslandSettings(notificationsEnabled = true))
        assertEquals(ActivePillKind.NOTIFICATION, result.primary)
        assertEquals(ActivePillKind.MEDIA, result.secondary)
    }

    @Test
    fun `real notifications are disabled by default while media and calls stay enabled`() {
        val defaults = IslandSettings()
        val state = IslandUiState(
            notification = sampleNotification(),
            media = sampleMedia()
        )
        val result = resolvePrimaryAndSecondary(state, defaults)
        assertEquals(ActivePillKind.MEDIA, result.primary)
        assertEquals(ActivePillKind.NONE, result.secondary)

        val simState = IslandUiState(
            notification = sampleNotification().copy(isSimulated = true),
            media = sampleMedia()
        )
        val simResult = resolvePrimaryAndSecondary(simState, defaults)
        assertEquals(ActivePillKind.NOTIFICATION, simResult.primary)
        assertEquals(ActivePillKind.MEDIA, simResult.secondary)
    }

    @Test
    fun `explicit focus swaps primary and secondary`() {
        val state = IslandUiState(
            call = sampleCall(),
            media = sampleMedia(),
            focusedKind = ActivePillKind.MEDIA
        )
        val result = resolvePrimaryAndSecondary(state, IslandSettings())
        assertEquals(ActivePillKind.MEDIA, result.primary)
        assertEquals(ActivePillKind.CALL, result.secondary)
    }

    @Test
    fun `disabled modules and master toggle hide island`() {
        val state = IslandUiState(call = sampleCall(), media = sampleMedia())
        assertEquals(
            ActivePillKind.NONE,
            resolvePrimaryAndSecondary(state, IslandSettings(masterEnabled = false)).primary
        )
        assertEquals(
            ActivePillKind.MEDIA,
            resolvePrimaryAndSecondary(state, IslandSettings(callsEnabled = false)).primary
        )
        assertEquals(
            ActivePillKind.NONE,
            resolvePrimaryAndSecondary(
                state.copy(isLandscapeHidden = true),
                IslandSettings(hideInLandscape = true)
            ).primary
        )
    }

    @Test
    fun `dismissed media key hides that media item`() {
        val media = sampleMedia("Track A")
        val state = IslandUiState(media = media, dismissedMediaKey = media.stableKey)
        assertEquals(ActivePillKind.NONE, resolvePrimaryAndSecondary(state, IslandSettings()).primary)
    }

    @Test
    fun `system events sit between call and media and respect module toggles`() {
        val charging = SystemEventState.Charging(
            levelPercent = 80,
            chargingLabel = "Carga rápida",
            isWireless = false,
            isFastCharging = true
        )
        val bluetooth = SystemEventState.BluetoothConnected(
            deviceName = "Pixel Buds Pro 2",
            batteryPercent = 92,
            deviceKind = BluetoothDeviceKind.HEADPHONES
        )

        val callAndCharging = IslandUiState(call = sampleCall(), systemEvent = charging, media = sampleMedia())
        assertEquals(ActivePillKind.CALL, resolvePrimaryAndSecondary(callAndCharging, IslandSettings()).primary)
        assertEquals(ActivePillKind.SYSTEM_EVENT, resolvePrimaryAndSecondary(callAndCharging, IslandSettings()).secondary)

        val chargingAndMedia = IslandUiState(systemEvent = charging, media = sampleMedia())
        assertEquals(ActivePillKind.SYSTEM_EVENT, resolvePrimaryAndSecondary(chargingAndMedia, IslandSettings()).primary)
        assertEquals(ActivePillKind.MEDIA, resolvePrimaryAndSecondary(chargingAndMedia, IslandSettings()).secondary)
        assertEquals(
            ActivePillKind.MEDIA,
            resolvePrimaryAndSecondary(chargingAndMedia, IslandSettings(chargingEnabled = false)).primary
        )

        val btAndMedia = IslandUiState(systemEvent = bluetooth, media = sampleMedia())
        assertEquals(ActivePillKind.SYSTEM_EVENT, resolvePrimaryAndSecondary(btAndMedia, IslandSettings()).primary)
        assertEquals(
            ActivePillKind.MEDIA,
            resolvePrimaryAndSecondary(btAndMedia, IslandSettings(bluetoothEnabled = false)).primary
        )
    }

    @Test
    fun `transientWasExpanded marks expanded system events and resets cleanly`() {
        IslandStateRepository.clearSimulation()
        IslandStateRepository.simulateBluetooth()
        assertFalse(IslandStateRepository.uiState.value.transientWasExpanded)

        IslandStateRepository.toggleExpanded()
        assertTrue(IslandStateRepository.uiState.value.transientWasExpanded)

        IslandStateRepository.clearSystemEvent()
        assertFalse(IslandStateRepository.uiState.value.transientWasExpanded)
    }

    @Test
    fun `default opacity is 76 percent, default height is 41 dp, and system theme updates revision`() {
        val defaults = IslandSettings()
        assertEquals(0.76f, defaults.islandOpacity, 0.001f)
        assertEquals(41f, defaults.pillHeightDp, 0.001f)
        val beforeRev = IslandStateRepository.uiState.value.themeRevision
        IslandStateRepository.updateSystemTheme(false)
        assertFalse(IslandStateRepository.uiState.value.isSystemDarkTheme)
        assertEquals(beforeRev + 1L, IslandStateRepository.uiState.value.themeRevision)
        IslandStateRepository.updateSystemTheme(true)
        assertTrue(IslandStateRepository.uiState.value.isSystemDarkTheme)
    }
}
