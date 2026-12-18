package com.example.onesmovie.clips

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class Clip(val uri: Uri, val addedAt: Instant, val durationMillis: Long)

class ClipRepository(private val resolver: ContentResolver) {
    private val videos = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val albumPath = "${Environment.DIRECTORY_MOVIES}/OnesMovie/"

    suspend fun loadClips(): List<Clip> = withContext(Dispatchers.IO) {
        val id = MediaStore.Video.Media._ID
        val date = MediaStore.Video.Media.DATE_ADDED
        val duration = MediaStore.Video.Media.DURATION
        val path = MediaStore.Video.Media.RELATIVE_PATH
        val pending = MediaStore.Video.Media.IS_PENDING

        val cursor = resolver.query(
            videos,
            arrayOf(id, date, duration),
            "$path = ? AND $pending = 0",
            arrayOf(albumPath),
            "$date DESC, $id DESC",
        ) ?: throw IOException("MediaStore query failed")

        cursor.use {
            buildList {
                while (it.moveToNext()) {
                    add(
                        Clip(
                            uri = ContentUris.withAppendedId(videos, it.getLong(0)),
                            addedAt = Instant.ofEpochSecond(it.getLong(1)),
                            durationMillis = it.getLong(2),
                        ),
                    )
                }
            }
        }
    }

    suspend fun saveClip(recording: File): Uri = publishVideo(recording, albumPath, "OnesMovie")

    internal suspend fun saveMovie(movie: File): Uri =
        publishVideo(movie, "${Environment.DIRECTORY_MOVIES}/OnesMovie Films/", "OnesMovie_Film")

    private suspend fun publishVideo(video: File, path: String, name: String): Uri = withContext(Dispatchers.IO) {
        if (video.length() == 0L) throw IOException("Empty video")
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "${name}_${UUID.randomUUID()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, path)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(videos, values) ?: throw IOException("Cannot create video")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot open video")
            output.use { destination ->
                video.inputStream().use { source -> source.copyTo(destination) }
            }
            ensureActive()
            val published = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            if (resolver.update(uri, published, null, null) != 1) {
                throw IOException("Cannot publish video")
            }
            uri
        } catch (failure: Exception) {
            try {
                resolver.delete(uri, null, null)
            } catch (cleanupFailure: Exception) {
                failure.addSuppressed(cleanupFailure)
            }
            throw failure
        }
    }
}
