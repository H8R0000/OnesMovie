package com.example.onesmovie.media

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal suspend fun <T> exportAndPublishVideo(
    cacheDirectory: File,
    tempPrefix: String,
    export: suspend (File) -> Unit,
    publish: suspend (File) -> T,
): T = withContext(Dispatchers.IO) {
    val output = File.createTempFile(tempPrefix, ".mp4", cacheDirectory)
    try {
        export(output)
        ensureActive()
        publish(output)
    } finally {
        output.delete()
    }
}
