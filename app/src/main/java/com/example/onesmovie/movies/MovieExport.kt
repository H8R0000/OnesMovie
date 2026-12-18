package com.example.onesmovie.movies

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.Transformer
import com.example.onesmovie.media.awaitExport
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@androidx.annotation.OptIn(UnstableApi::class)
internal suspend fun exportMovie(
    context: Context,
    clipUris: List<String>,
    output: File,
) = withContext(Dispatchers.Main.immediate) {
    val clips = clipUris.map { uri ->
        val stereo = ChannelMixingAudioProcessor().apply {
            for (channels in 1..6) {
                putChannelMixingMatrix(ChannelMixingMatrix.createForConstantPower(channels, 2))
            }
        }
        EditedMediaItem.Builder(MediaItem.fromUri(uri))
            .setEffects(Effects(listOf(ToInt16PcmAudioProcessor(), stereo), emptyList()))
            .build()
    }
    val sequence = EditedMediaItemSequence.withAudioAndVideoFrom(clips)
    val composition = Composition.Builder(sequence)
        .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
        .build()
    val transformer = Transformer.Builder(context.applicationContext)
        .setAudioMimeType(MimeTypes.AUDIO_AAC)
        .setVideoMimeType(MimeTypes.VIDEO_H264)
        .build()
    transformer.awaitExport { transformer.start(composition, output.absolutePath) }
}
