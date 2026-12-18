package com.example.onesmovie.clips

import java.time.Instant

internal class ImportEditorState(
    val sourceUri: String,
    val videoDurationMillis: Long,
    val capturedAt: Instant?,
    requestedStartMillis: Long = 0L,
) {
    val selectedRange = selectImportClipRange(videoDurationMillis, requestedStartMillis)
    val latestStartMillis = videoDurationMillis - (selectedRange.endMillis - selectedRange.startMillis)

    fun withStart(requestedStartMillis: Long): ImportEditorState =
        ImportEditorState(sourceUri, videoDurationMillis, capturedAt, requestedStartMillis)
}
