package com.pixelisland.app

import com.pixelisland.app.service.MediaSessionDecision
import com.pixelisland.app.service.MediaSessionLifecyclePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaLifecyclePolicyTest {

    @Test
    fun `cold-opened paused app is ignored without showing island`() {
        val policy = MediaSessionLifecyclePolicy()
        val decision = policy.onPlaybackObserved(
            packageName = "com.spotify.music",
            isPlaying = false,
            isPaused = true
        )
        assertEquals(MediaSessionDecision.IGNORE, decision)
    }

    @Test
    fun `active playback shows immediately and pause after playback triggers timeout`() {
        val policy = MediaSessionLifecyclePolicy()
        assertEquals(
            MediaSessionDecision.SHOW_ACTIVE,
            policy.onPlaybackObserved("com.spotify.music", isPlaying = true, isPaused = false)
        )
        assertEquals(
            MediaSessionDecision.SHOW_PAUSED_WITH_TIMEOUT,
            policy.onPlaybackObserved("com.spotify.music", isPlaying = false, isPaused = true)
        )
    }

    @Test
    fun `after pause timeout expires subsequent paused updates stay ignored`() {
        val policy = MediaSessionLifecyclePolicy()
        policy.onPlaybackObserved("com.spotify.music", isPlaying = true, isPaused = false)
        policy.onPlaybackObserved("com.spotify.music", isPlaying = false, isPaused = true)
        policy.onPauseTimeoutExpired("com.spotify.music")

        assertEquals(
            MediaSessionDecision.IGNORE,
            policy.onPlaybackObserved("com.spotify.music", isPlaying = false, isPaused = true)
        )
    }

    @Test
    fun `stopped or destroyed session hides immediately and resets package history`() {
        val policy = MediaSessionLifecyclePolicy()
        policy.onPlaybackObserved("com.spotify.music", isPlaying = true, isPaused = false)
        assertEquals(
            MediaSessionDecision.HIDE_IMMEDIATELY,
            policy.onPlaybackObserved("com.spotify.music", isPlaying = false, isPaused = false)
        )
        assertEquals(
            MediaSessionDecision.IGNORE,
            policy.onPlaybackObserved("com.spotify.music", isPlaying = false, isPaused = true)
        )

        policy.onPlaybackObserved("com.spotify.music", isPlaying = true, isPaused = false)
        policy.onSessionDestroyed("com.spotify.music")
        assertEquals(
            MediaSessionDecision.IGNORE,
            policy.onPlaybackObserved("com.spotify.music", isPlaying = false, isPaused = true)
        )
    }
}
