package com.example.onesmovie.clips

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val compactVideoDate = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss[.SSS]X", Locale.ROOT)

internal suspend fun readImportEditorState(context: Context, sourceUri: String): ImportEditorState =
    withContext(Dispatchers.IO) {
        MediaMetadataRetriever().use { metadata ->
            metadata.setDataSource(context, sourceUri.toUri())
            val duration = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: error("Video duration unavailable")
            val date = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
            ImportEditorState(sourceUri, duration, parseCaptureDate(date))
        }
    }

private fun parseCaptureDate(date: String?): Instant? {
    if (date.isNullOrBlank()) return null
    return try {
        Instant.parse(date)
    } catch (_: DateTimeParseException) {
        try {
            OffsetDateTime.parse(date, compactVideoDate).toInstant()
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
