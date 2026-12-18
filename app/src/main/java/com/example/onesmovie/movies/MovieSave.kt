package com.example.onesmovie.movies

import com.example.onesmovie.media.exportAndPublishVideo
import java.io.File

internal suspend fun <T> saveMovie(
    selection: MovieSelection,
    cacheDirectory: File,
    export: suspend (clipUris: List<String>, output: File) -> Unit,
    publish: suspend (output: File) -> T,
): T {
    require(selection.canExport) { "A movie needs at least two clips" }
    return exportAndPublishVideo(
        cacheDirectory = cacheDirectory,
        tempPrefix = "movie-",
        export = { output -> export(selection.clipUris, output) },
        publish = publish,
    )
}
