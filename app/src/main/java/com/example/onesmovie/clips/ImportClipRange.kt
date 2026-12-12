package com.example.onesmovie.clips

internal data class ImportClipRange(val startMillis: Long, val endMillis: Long)

internal fun selectImportClipRange(
    videoDurationMillis: Long,
    requestedStartMillis: Long,
): ImportClipRange {
    require(videoDurationMillis > 0) { "Video duration must be positive" }
    val clipDurationMillis = minOf(videoDurationMillis, 1_000L)
    val latestStartMillis = videoDurationMillis - clipDurationMillis
    val startMillis = requestedStartMillis.coerceIn(0L, latestStartMillis)
    return ImportClipRange(startMillis, startMillis + clipDurationMillis)
}
