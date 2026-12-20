package com.pixelisland.app

import android.app.Notification
import com.pixelisland.app.service.CallActionRole
import com.pixelisland.app.service.CallHeuristics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallClassifierTest {

    @Test
    fun `detects call style template and category call`() {
        assertTrue(
            CallHeuristics.isLikelyCallNotification(
                template = "android.app.Notification\$CallStyle",
                category = null,
                packageName = "com.example.voip",
                isOngoing = true,
                title = "Alice",
                text = ""
            )
        )
        assertTrue(
            CallHeuristics.isLikelyCallNotification(
                template = null,
                category = Notification.CATEGORY_CALL,
                packageName = "com.google.android.dialer",
                isOngoing = true,
                title = "Bob",
                text = "Ongoing"
            )
        )
    }

    @Test
    fun `detects ongoing video conference from Meet and Zoom`() {
        assertTrue(
            CallHeuristics.isLikelyCallNotification(
                template = null,
                category = null,
                packageName = "com.google.android.apps.meetings",
                isOngoing = true,
                title = "Daily Standup",
                text = "Reunión en curso"
            )
        )
        assertTrue(
            CallHeuristics.isLikelyVideoCall(
                explicitVideoFlag = false,
                packageName = "us.zoom.videomeetings",
                title = "Team Sync",
                text = "Tap to return"
            )
        )
        assertTrue(
            CallHeuristics.isLikelyVideoCall(
                explicitVideoFlag = false,
                packageName = "com.whatsapp",
                title = "Sofía",
                text = "Videollamada en curso"
            )
        )
    }

    @Test
    fun `does not misclassify regular WhatsApp chat message as call`() {
        assertFalse(
            CallHeuristics.isLikelyCallNotification(
                template = null,
                category = Notification.CATEGORY_MESSAGE,
                packageName = "com.whatsapp",
                isOngoing = false,
                title = "Daniel",
                text = "¿Vamos a cenar?"
            )
        )
    }

    @Test
    fun `classifies Spanish and English call action labels`() {
        assertEquals(CallActionRole.ANSWER, CallHeuristics.classifyActionLabel("Contestar"))
        assertEquals(CallActionRole.ANSWER, CallHeuristics.classifyActionLabel("Answer"))
        assertEquals(CallActionRole.DECLINE_OR_HANGUP, CallHeuristics.classifyActionLabel("Colgar"))
        assertEquals(CallActionRole.DECLINE_OR_HANGUP, CallHeuristics.classifyActionLabel("Hang up"))
        assertEquals(CallActionRole.DECLINE_OR_HANGUP, CallHeuristics.classifyActionLabel("Leave meeting"))
        assertEquals(CallActionRole.MUTE, CallHeuristics.classifyActionLabel("Silenciar"))
        assertEquals(CallActionRole.MUTE, CallHeuristics.classifyActionLabel("Mute"))
        assertEquals(CallActionRole.SPEAKER, CallHeuristics.classifyActionLabel("Altavoz"))
        assertEquals(CallActionRole.SPEAKER, CallHeuristics.classifyActionLabel("Speaker"))
    }
}
