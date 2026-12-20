package com.pixelisland.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.service.notification.StatusBarNotification
import com.pixelisland.app.model.CallState
import com.pixelisland.app.model.IslandAction
import java.util.Locale

enum class CallActionRole {
    ANSWER,
    DECLINE_OR_HANGUP,
    MUTE,
    SPEAKER,
    OTHER
}

/**
 * Pure Kotlin heuristics for identifying voice calls, video conferences, and call action roles.
 * Kept Android-free so it can be unit tested directly on the JVM.
 */
object CallHeuristics {

    val knownCallPackages = setOf(
        "com.google.android.dialer",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "com.google.android.apps.tachyon",
        "com.google.android.apps.meetings",
        "us.zoom.videomeetings",
        "com.microsoft.teams",
        "com.discord",
        "com.slack",
        "com.cisco.webex.meetings"
    )

    val alwaysVideoPackages = setOf(
        "com.google.android.apps.meetings",
        "us.zoom.videomeetings",
        "com.microsoft.teams",
        "com.cisco.webex.meetings"
    )

    private val callCueKeywords = listOf(
        "call", "calling", "incoming", "ongoing", "meeting", "conference",
        "llamada", "llamando", "entrante", "videollamada", "reunión", "reunion",
        "voz", "conferencia", "en curso"
    )

    private val videoCueKeywords = listOf(
        "video", "videollamada", "video call", "meet", "zoom", "teams",
        "meeting", "reunión", "reunion", "screen sharing", "compartiendo pantalla",
        "cámara", "camera"
    )

    private val incomingCueKeywords = listOf(
        "incoming", "entrante", "ringing", "llamando...", "te llama"
    )

    fun isLikelyCallNotification(
        template: String?,
        category: String?,
        packageName: String,
        isOngoing: Boolean,
        title: String,
        text: String
    ): Boolean {
        if (template == "android.app.Notification\$CallStyle") return true
        if (category == Notification.CATEGORY_CALL) return true

        if (isOngoing && packageName in knownCallPackages) {
            val combined = "$title $text".lowercase(Locale.ROOT)
            if (callCueKeywords.any { combined.contains(it) }) return true
        }
        return false
    }

    fun isLikelyVideoCall(
        explicitVideoFlag: Boolean,
        packageName: String,
        title: String,
        text: String
    ): Boolean {
        if (explicitVideoFlag) return true
        if (packageName in alwaysVideoPackages) return true
        val combined = "$title $text".lowercase(Locale.ROOT)
        return videoCueKeywords.any { combined.contains(it) }
    }

    fun isLikelyIncomingCall(
        hasAnswerIntent: Boolean,
        title: String,
        text: String
    ): Boolean {
        if (hasAnswerIntent) return true
        val combined = "$title $text".lowercase(Locale.ROOT)
        return incomingCueKeywords.any { combined.contains(it) }
    }

    fun classifyActionLabel(label: String): CallActionRole {
        val normalized = label.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return CallActionRole.OTHER

        return when {
            listOf("answer", "accept", "contestar", "responder", "aceptar", "atender")
                .any { normalized.contains(it) } -> CallActionRole.ANSWER

            listOf(
                "decline", "reject", "hang up", "hangup", "end call", "end meeting",
                "leave", "colgar", "rechazar", "finalizar", "terminar", "salir"
            ).any { normalized.contains(it) } -> CallActionRole.DECLINE_OR_HANGUP

            listOf("mute", "unmute", "silenciar", "activar audio", "micrófono", "microfono")
                .any { normalized.contains(it) } -> CallActionRole.MUTE

            listOf("speaker", "altavoz", "audio", "hands-free")
                .any { normalized.contains(it) } -> CallActionRole.SPEAKER

            else -> CallActionRole.OTHER
        }
    }
}

object CallNotificationParser {

    fun isCallNotification(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification
        val extras = notification.extras
        val template = extras.getString(Notification.EXTRA_TEMPLATE)
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        return CallHeuristics.isLikelyCallNotification(
            template = template,
            category = notification.category,
            packageName = sbn.packageName,
            isOngoing = sbn.isOngoing,
            title = title,
            text = text
        )
    }

    fun parse(context: Context, sbn: StatusBarNotification): CallState {
        val notification = sbn.notification
        val extras = notification.extras

        val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(Notification.EXTRA_CALL_PERSON)
        }

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val appName = resolveAppName(context, sbn.packageName)

        val callerName = person?.name?.toString()?.takeIf { it.isNotBlank() }
            ?: rawTitle.takeIf { it.isNotBlank() }
            ?: appName

        val explicitVideoFlag = extras.getBoolean(Notification.EXTRA_CALL_IS_VIDEO, false)
        val isVideo = CallHeuristics.isLikelyVideoCall(
            explicitVideoFlag = explicitVideoFlag,
            packageName = sbn.packageName,
            title = "$callerName $rawTitle",
            text = rawText
        )

        var answerAction: IslandAction? = null
        var declineOrHangupAction: IslandAction? = null
        var muteAction: IslandAction? = null
        var speakerAction: IslandAction? = null

        val extraAnswer = getPendingIntentExtra(extras, Notification.EXTRA_ANSWER_INTENT)
        if (extraAnswer != null) {
            answerAction = IslandAction(label = "Contestar", pendingIntent = extraAnswer, isPositive = true)
        }
        val extraDecline = getPendingIntentExtra(extras, Notification.EXTRA_DECLINE_INTENT)
        val extraHangUp = getPendingIntentExtra(extras, Notification.EXTRA_HANG_UP_INTENT)
        val endIntent = extraDecline ?: extraHangUp
        if (endIntent != null) {
            declineOrHangupAction = IslandAction(
                label = if (extraDecline != null) "Rechazar" else "Colgar",
                pendingIntent = endIntent,
                isDestructive = true
            )
        }

        notification.actions?.forEach { action ->
            val label = action.title?.toString().orEmpty()
            val intent = action.actionIntent ?: return@forEach
            when (CallHeuristics.classifyActionLabel(label)) {
                CallActionRole.ANSWER -> if (answerAction == null) {
                    answerAction = IslandAction(label = label, pendingIntent = intent, isPositive = true)
                }
                CallActionRole.DECLINE_OR_HANGUP -> if (declineOrHangupAction == null) {
                    declineOrHangupAction = IslandAction(label = label, pendingIntent = intent, isDestructive = true)
                }
                CallActionRole.MUTE -> if (muteAction == null) {
                    muteAction = IslandAction(label = label, pendingIntent = intent)
                }
                CallActionRole.SPEAKER -> if (speakerAction == null) {
                    speakerAction = IslandAction(label = label, pendingIntent = intent)
                }
                CallActionRole.OTHER -> Unit
            }
        }

        val isIncoming = CallHeuristics.isLikelyIncomingCall(
            hasAnswerIntent = answerAction != null,
            title = rawTitle,
            text = rawText
        )

        val avatar = extractNotificationBitmap(context, notification)
        val subtitle = rawText.ifBlank {
            when {
                isIncoming && isVideo -> "Videollamada entrante"
                isIncoming -> "Llamada entrante"
                isVideo -> "Videollamada en curso"
                else -> "Llamada en curso"
            }
        }

        val whenMillis = if (notification.`when` > 0L) notification.`when` else System.currentTimeMillis()

        return CallState(
            key = sbn.key,
            callerName = callerName,
            subtitle = subtitle,
            appName = appName,
            packageName = sbn.packageName,
            isVideoCall = isVideo,
            isIncoming = isIncoming,
            startTimeMillis = whenMillis,
            avatar = avatar,
            contentIntent = notification.contentIntent,
            answerAction = answerAction,
            declineOrHangupAction = declineOrHangupAction,
            muteAction = muteAction,
            speakerAction = speakerAction,
            isSimulated = false
        )
    }

    private fun getPendingIntentExtra(extras: android.os.Bundle, key: String): PendingIntent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(key, PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(key)
        }
    }
}

fun resolveAppName(context: Context, packageName: String): String {
    return try {
        val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(appInfo).toString()
    } catch (_: Exception) {
        packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}

fun extractNotificationBitmap(context: Context, notification: Notification): Bitmap? {
    return try {
        val largeIcon = notification.getLargeIcon()?.loadDrawable(context)
        if (largeIcon != null) {
            return drawableToBitmap(largeIcon, 128)
        }
        val smallIcon = notification.smallIcon?.loadDrawable(context)
        if (smallIcon != null) {
            return drawableToBitmap(smallIcon, 96)
        }
        null
    } catch (_: Exception) {
        null
    }
}

fun drawableToBitmap(drawable: Drawable, maxSizePx: Int): Bitmap {
    val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
    val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}
