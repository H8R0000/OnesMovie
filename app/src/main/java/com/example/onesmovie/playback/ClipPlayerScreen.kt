package com.example.onesmovie.playback

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.onesmovie.R

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun ClipPlayerScreen(
    mediaItem: MediaItem,
    modifier: Modifier,
    autoPlay: Boolean = true,
) {
    val context = LocalContext.current
    var player by remember(mediaItem) { mutableStateOf<ExoPlayer?>(null) }
    var position by remember(mediaItem) { mutableLongStateOf(0L) }
    var shouldPlay by remember(mediaItem) { mutableStateOf(autoPlay) }
    var error by remember(mediaItem) { mutableIntStateOf(0) }

    LifecycleStartEffect(mediaItem) {
        error = 0
        val current = ExoPlayer.Builder(context).build()
        val listener = object : Player.Listener {
            override fun onPlayerError(failure: PlaybackException) {
                error = when (failure.errorCode) {
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                    PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
                    -> R.string.clip_unavailable
                    else -> R.string.clip_playback_failed
                }
            }
        }
        current.addListener(listener)
        current.setMediaItem(mediaItem, position)
        current.playWhenReady = shouldPlay
        current.prepare()
        player = current

        onStopOrDispose {
            position = current.currentPosition
            shouldPlay = current.playWhenReady
            player = null
            current.release()
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        val current = player
        if (error != 0) {
            Text(stringResource(error), modifier = Modifier.padding(24.dp))
        } else if (current != null) {
            AndroidView(
                factory = { PlayerView(it) },
                update = { it.player = current },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
