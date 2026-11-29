package com.omertv.box

import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.util.concurrent.atomic.AtomicBoolean

enum class EngineMode {
    NONE,
    EXOPLAYER,
    LIBVLC
}

data class PlayerState(
    val activeEngine: EngineMode = EngineMode.NONE,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null,
    val currentUrl: String? = null
)

class PlayerEngine(
    private val context: Context,
    private val onStateChanged: (PlayerState) -> Unit
) {
    private var exoPlayer: ExoPlayer? = null
    private var exoPlayerView: PlayerView? = null

    private var libVlc: LibVLC? = null
    private var vlcMediaPlayer: MediaPlayer? = null
    private var vlcHostLayout: FrameLayout? = null

    private var container: FrameLayout? = null
    private var currentUrl: String? = null
    private var activeEngine: EngineMode = EngineMode.NONE
    private val fallbackTriggered = AtomicBoolean(false)

    private var isPlaying = false
    private var isBuffering = false
    private var errorMessage: String? = null

    private val exoListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    isBuffering = true
                    errorMessage = null
                    publishState()
                }
                Player.STATE_READY -> {
                    isBuffering = false
                    errorMessage = null
                    publishState()
                }
                Player.STATE_ENDED -> {
                    isBuffering = false
                    isPlaying = false
                    publishState()
                }
                Player.STATE_IDLE -> {
                    isBuffering = false
                    publishState()
                }
            }
        }

        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            if (playing) {
                isBuffering = false
                errorMessage = null
            }
            publishState()
        }

        override fun onPlayerError(error: PlaybackException) {
            isBuffering = false
            val url = currentUrl
            if (url != null && fallbackTriggered.compareAndSet(false, true)) {
                switchToLibVlc(url)
            } else {
                isPlaying = false
                errorMessage = error.localizedMessage ?: "Yayın oynatılamadı"
                publishState()
            }
        }
    }

    private val vlcEventListener = MediaPlayer.EventListener { event ->
        when (event.type) {
            MediaPlayer.
