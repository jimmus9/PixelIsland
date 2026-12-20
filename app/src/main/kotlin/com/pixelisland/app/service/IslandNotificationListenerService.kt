package com.pixelisland.app.service

import android.app.Notification
import android.content.ComponentName
import android.graphics.Bitmap
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.pixelisland.app.data.BluetoothIconCache
import com.pixelisland.app.data.IslandStateRepository
import com.pixelisland.app.model.IslandAction
import com.pixelisland.app.model.NotificationAlert
import com.pixelisland.app.model.SystemEventState
import java.util.Locale

class IslandNotificationListenerService : NotificationListenerService() {

    private var mediaTracker: MediaSessionTracker? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        val component = ComponentName(this, IslandNotificationListenerService::class.java)
        mediaTracker?.stop()
        mediaTracker = MediaSessionTracker(applicationContext, component).also { it.start() }
        scanActiveCalls()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        mediaTracker?.stop()
        mediaTracker = null
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaTracker?.stop()
        mediaTracker = null
    }

    private fun scanActiveCalls() {
        try {
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName != packageName && CallNotificationParser.isCallNotification(sbn)) {
                    val call = CallNotificationParser.parse(applicationContext, sbn)
                    IslandStateRepository.updateCall(call)
                }
            }
        } catch (_: Exception) {
            // Safely ignore if notifications cannot be read right now.
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val notification = sbn.notification

        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        // 0. Capture real physical product photos from Fast Pair & Bluetooth companion apps (sanctioned)
        maybeCaptureBluetoothPhoto(sbn)

        // 1. Calls and video conferences (highest priority)
        if (CallNotificationParser.isCallNotification(sbn)) {
            val call = CallNotificationParser.parse(applicationContext, sbn)
            IslandStateRepository.updateCall(call)
            return
        }

        // 2. Skip media transport notifications (handled directly via MediaSessionManager)
        if (notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return

        // 3. Regular non-ongoing user notifications (optional, disabled by default)
        if (sbn.isOngoing) return
        if (!IslandStateRepository.settings.value.notificationsEnabled) return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()
            ?.trim()
            .orEmpty()

        if (title.isBlank() && text.isBlank()) return

        val actions = notification.actions
            ?.take(2)
            ?.mapNotNull { action ->
                val label = action.title?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val intent = action.actionIntent ?: return@mapNotNull null
                IslandAction(label = label, pendingIntent = intent)
            }
            .orEmpty()

        val alert = NotificationAlert(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = resolveAppName(applicationContext, sbn.packageName),
            title = title.ifBlank { resolveAppName(applicationContext, sbn.packageName) },
            text = text,
            timestamp = sbn.postTime,
            icon = extractNotificationBitmap(applicationContext, notification),
            contentIntent = notification.contentIntent,
            actions = actions,
            isSimulated = false
        )

        IslandStateRepository.postNotification(alert)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        IslandStateRepository.clearCall(sbn.key)
        IslandStateRepository.clearNotification(sbn.key)
    }

    private fun maybeCaptureBluetoothPhoto(sbn: StatusBarNotification) {
        if (sbn.packageName !in companionPackages) return
        val notification = sbn.notification
        val largeIcon = notification.getLargeIcon() ?: return

        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank()) return

        val combined = "$title $text".lowercase(Locale.ROOT)
        val activeBtName = (IslandStateRepository.uiState.value.systemEvent as? SystemEventState.BluetoothConnected)
            ?.deviceName
            ?.lowercase(Locale.ROOT)

        val looksLikeBtDevice = (activeBtName != null && combined.contains(activeBtName)) ||
            btHintKeywords.any { combined.contains(it) } ||
            combined.contains("%")

        if (!looksLikeBtDevice) return

        val bitmap: Bitmap = try {
            val drawable = largeIcon.loadDrawable(applicationContext) ?: return
            drawableToBitmap(drawable, 160)
        } catch (_: Exception) {
            return
        }

        BluetoothIconCache.saveDevicePhoto(applicationContext, title, bitmap)
        IslandStateRepository.updateBluetoothPhoto(title, bitmap)
    }

    companion object {
        private val companionPackages = setOf(
            "com.google.android.gms",
            "com.google.android.apps.wearables.maestro.companion",
            "com.sony.songpal.mdr",
            "com.bose.bosemusic",
            "com.samsung.accessory",
            "com.samsung.android.app.watchmanager",
            "com.jbl.connect",
            "com.beats.android",
            "com.nothing.smartcenter",
            "com.oneplus.twspods",
            "com.google.android.apps.wear.companion"
        )

        private val btHintKeywords = listOf(
            "connected", "conectado", "battery", "batería", "bateria",
            "buds", "headphones", "airpods", "watch", "earbuds",
            "case", "estuche", "left", "right", "izquierdo", "derecho"
        )
    }
}
