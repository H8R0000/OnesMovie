package com.example.onesmovie.clips

import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal suspend fun saveImportedClip(
    sourceUri: String,
    range: ImportClipRange,
    capturedAt: Instant?,
    cacheDirectory: File,
    export: suspend (sourceUri: String, range: ImportClipRange, output: File) -> Unit,
    publish: suspend (output: File, capturedAt: Instant?) -> Unit,
) = withContext(Dispatchers.IO) {
    val output = File.createTempFile("import-", ".mp4", cacheDirectory)
    try {
        export(sourceUri, range, output)
        ensureActive()
        publish(output, capturedAt)
    } finally {
        output.delete()
    }
}
