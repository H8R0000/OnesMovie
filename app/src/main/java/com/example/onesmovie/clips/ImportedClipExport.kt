package com.example.onesmovie.clips

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.Mp4TimestampData
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.InAppMp4Muxer
import androidx.media3.transformer.Transformer
import com.example.onesmovie.media.awaitExport
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun clippedImportMediaItem(sourceUri: String, range: ImportClipRange): MediaItem {
    val clipping = MediaItem.ClippingConfiguration.Builder()
        .setStartPositionMs(range.startMillis)
        .setEndPositionMs(range.endMillis)
        .build()
    return MediaItem.Builder()
        .setUri(sourceUri)
        .setClippingConfiguration(clipping)
        .build()
}

@androidx.annotation.OptIn(UnstableApi::class)
internal suspend fun exportImportedClip(
    context: Context,
    sourceUri: String,
    range: ImportClipRange,
    output: File,
    capturedAt: Instant? = null,
) = withContext(Dispatchers.Main.immediate) {
    val editedItem = EditedMediaItem.Builder(clippedImportMediaItem(sourceUri, range)).build()
    val transformer = Transformer.Builder(context.applicationContext).apply {
        if (capturedAt != null) {
            val creationTime = Mp4TimestampData.unixTimeToMp4TimeSeconds(capturedAt.toEpochMilli())
            val modificationTime = Mp4TimestampData.unixTimeToMp4TimeSeconds(System.currentTimeMillis())
            setMuxerFactory(
                InAppMp4Muxer.Factory { entries ->
                    entries.removeAll { it is Mp4TimestampData }
                    entries.add(Mp4TimestampData(creationTime, modificationTime))
                },
            )
        }
    }.build()

    transformer.awaitExport { transformer.start(editedItem, output.absolutePath) }
}
