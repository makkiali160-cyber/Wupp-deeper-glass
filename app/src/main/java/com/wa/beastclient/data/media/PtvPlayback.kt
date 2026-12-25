package com.wa.beastclient.data.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * One shared ExoPlayer for inline video notes. List rows never build their own decoder: only the
 * note the user tapped becomes active, and its player is released the moment the note scrolls
 * away, the app goes to the background, or the screen locks.
 */
object PtvPlayback {
    data class State(
        val path: String? = null,
        val player: ExoPlayer? = null,
        val isPlaying: Boolean = false
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun toggle(context: Context, file: File) {
        val path = file.absolutePath
        val current = _state.value
        val active = current.player
        if (current.path == path && active != null) {
            when {
                active.isPlaying -> active.pause()
                active.playbackState == Player.STATE_ENDED -> {
                    active.seekTo(0L)
                    active.play()
                }
                else -> active.play()
            }
            return
        }
        stop()
        if (!file.exists() || file.length() <= 0L) return
        val ctx = context.applicationContext
        runCatching { VoiceNotePlaybackManager.stop(ctx) }
        runCatching { StickerSoundPlayer.stop() }
        val player = runCatching {
            ExoPlayer.Builder(ctx, DefaultRenderersFactory(ctx).setEnableDecoderFallback(true))
                .build()
                .apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(C.USAGE_MEDIA)
                            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                            .build(),
                        true
                    )
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                    prepare()
                    playWhenReady = true
                }
        }.getOrNull() ?: return
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (_state.value.player === player) {
                    _state.value = _state.value.copy(isPlaying = isPlaying)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (_state.value.player !== player) return
                if (playbackState == Player.STATE_ENDED) {
                    _state.value = _state.value.copy(isPlaying = false)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (_state.value.player === player) stop()
            }
        })
        _state.value = State(path = path, player = player, isPlaying = false)
    }

    /** Stops and releases the shared player. Safe to call from any thread. */
    fun stop() {
        val old = _state.value.player
        _state.value = State()
        if (old != null) {
            runCatching { old.stop() }
            runCatching { old.release() }
        }
    }
}
