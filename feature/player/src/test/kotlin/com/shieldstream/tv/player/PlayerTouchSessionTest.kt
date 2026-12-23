package com.shieldstream.tv.player

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Fork táctil: los botones de unos auriculares pasan por la MediaSession y también respetan el candado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerTouchSessionTest {
    private val player = mockk<ExoPlayer>(relaxed = true) {
        every { duration } returns 600_000L
        every { currentPosition } returns 100_000L
    }
    private val session = mockk<MediaSession>(relaxed = true)
    private val controller = mockk<MediaSession.ControllerInfo>(relaxed = true)
    private val touch = PlayerTouch(true, ApplicationProvider.getApplicationContext<Context>(), mockk(relaxed = true)).apply {
        bridge = PlayerTouchBridge(
            player = { player }, scrubMs = { null }, setScrubMs = {}, resumeAfterScrub = { false }, setResumeAfterScrub = {},
            controlsVisible = { false }, setControlsVisible = {}, showControls = {}, tracksOpen = { false }, setTracksOpen = {},
            syncOpen = { false }, feedback = {}, focusPlayer = {}, onBack = {}, setVideoFit = {},
        )
    }

    private fun button(code: Int) = touch.sessionCallback.onMediaButtonEvent(
        session, controller,
        Intent(Intent.ACTION_MEDIA_BUTTON).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code)),
    )

    private fun command(command: Int) = touch.sessionCallback.onPlayerCommandRequest(session, controller, command)

    @Test
    fun `con el candado puesto los auriculares no hacen nada`() {
        touch.locked = true
        assertTrue(button(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        assertTrue(button(KeyEvent.KEYCODE_MEDIA_PREVIOUS))
        assertEquals(SessionError.ERROR_PERMISSION_DENIED, command(Player.COMMAND_PLAY_PAUSE))
        assertEquals(SessionError.ERROR_PERMISSION_DENIED, command(Player.COMMAND_SEEK_TO_PREVIOUS))
        verify(exactly = 0) { player.seekTo(any<Long>()) }
        assertEquals(4, touch.lockHint)
    }

    @Test
    fun `sin candado anterior y siguiente son diez segundos y el resto sigue su curso`() {
        assertTrue(button(KeyEvent.KEYCODE_MEDIA_PREVIOUS))
        assertEquals(SessionResult.RESULT_INFO_SKIPPED, command(Player.COMMAND_SEEK_TO_NEXT))
        verify(exactly = 1) { player.seekTo(90_000L) }
        verify(exactly = 1) { player.seekTo(110_000L) }
        assertFalse(button(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        assertEquals(SessionResult.RESULT_SUCCESS, command(Player.COMMAND_PLAY_PAUSE))
    }

    @Test
    fun `avanzar hasta el final se queda unos segundos antes y no da el video por visto`() {
        every { player.currentPosition } returns 594_000L
        assertTrue(button(KeyEvent.KEYCODE_MEDIA_NEXT))
        verify(exactly = 1) { player.seekTo(595_000L) }

        var scrub: Long? = 100_000L
        val b = touch.bridge
        touch.bridge = PlayerTouchBridge(
            player = b.player, scrubMs = { scrub }, setScrubMs = { scrub = it }, resumeAfterScrub = b.resumeAfterScrub,
            setResumeAfterScrub = b.setResumeAfterScrub, controlsVisible = b.controlsVisible, setControlsVisible = b.setControlsVisible,
            showControls = b.showControls, tracksOpen = b.tracksOpen, setTracksOpen = b.setTracksOpen, syncOpen = b.syncOpen,
            feedback = b.feedback, focusPlayer = b.focusPlayer, onBack = b.onBack, setVideoFit = b.setVideoFit,
        )
        touch.seekBarSeek(1f, done = false)
        assertEquals(595_000L, scrub)
        touch.seekBarSeek(0.5f, done = false)
        assertEquals(300_000L, scrub)
    }
}
