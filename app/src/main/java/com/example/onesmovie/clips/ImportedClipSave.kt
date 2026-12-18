package com.example.onesmovie.clips

import com.example.onesmovie.media.exportAndPublishVideo
import java.io.File
import java.time.Instant

internal suspend fun saveImportedClip(
    sourceUri: String,
    range: ImportClipRange,
    capturedAt: Instant?,
    cacheDirectory: File,
    export: suspend (sourceUri: String, range: ImportClipRange, output: File) -> Unit,
    publish: suspend (output: File, capturedAt: Instant?) -> Unit,
) = exportAndPublishVideo(
    cacheDirectory = cacheDirectory,
    tempPrefix = "import-",
    export = { output -> export(sourceUri, range, output) },
    publish = { output -> publish(output, capturedAt) },
)
