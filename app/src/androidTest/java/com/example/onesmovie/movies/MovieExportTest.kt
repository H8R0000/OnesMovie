package com.example.onesmovie.movies

import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.onesmovie.clips.ClipRepository
import com.example.onesmovie.clips.ImportClipRange
import com.example.onesmovie.clips.exportImportedClip
import java.io.File
import java.nio.ByteBuffer
import kotlin.io.path.createTempDirectory
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MovieExportTest {
    @Test
    fun publishesAnOrderedMovieFromSilentAndAudibleClipsWithoutChangingTheClips() =
        runBlocking(Dispatchers.IO) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val resolver = context.contentResolver
            val repository = ClipRepository(resolver)
            val directory = createTempDirectory(context.cacheDir.toPath(), "movie-export-").toFile()
            var published: Uri? = null
            try {
                val source = File(directory, "source.mp4")
                instrumentation.context.assets.open("import-color-bars.mp4").use { input ->
                    source.outputStream().use { input.copyTo(it) }
                }
                val redWithAudio = File(directory, "red-audio.mp4")
                val red = File(directory, "red.mp4")
                val blue = File(directory, "blue.mp4")
                val sourceUri = Uri.fromFile(source).toString()
                withTimeout(30.seconds) {
                    exportImportedClip(context, sourceUri, ImportClipRange(0, 1_000), redWithAudio)
                    exportImportedClip(context, sourceUri, ImportClipRange(2_000, 3_000), blue)
                }
                copyVideoTrack(redWithAudio, red)
                val redBytes = red.readBytes()
                val blueBytes = blue.readBytes()
                val redUri = Uri.fromFile(red).toString()
                val blueUri = Uri.fromFile(blue).toString()
                val selection = MovieSelection().toggle(blueUri).toggle(redUri).move(redUri, 0)

                val movie = withTimeout(30.seconds) {
                    saveMovie(
                        selection = selection,
                        cacheDirectory = directory,
                        export = { clips, output -> exportMovie(context, clips, output) },
                        publish = { output -> repository.saveMovie(output).also { published = it } },
                    )
                }

                assertArrayEquals(redBytes, red.readBytes())
                assertArrayEquals(blueBytes, blue.readBytes())
                assertFalse(repository.loadClips().any { it.uri == movie })
                resolver.query(
                    movie,
                    arrayOf(MediaStore.Video.Media.IS_PENDING, MediaStore.Video.Media.MIME_TYPE),
                    null,
                    null,
                    null,
                ).use { cursor ->
                    val row = requireNotNull(cursor)
                    assertTrue("The movie is missing from MediaStore", row.moveToFirst())
                    assertEquals(0, row.getInt(0))
                    assertEquals("video/mp4", row.getString(1))
                }
                MediaMetadataRetriever().use { metadata ->
                    metadata.setDataSource(context, movie)
                    val duration = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: error("No duration in the exported MP4")
                    assertTrue("Expected about two seconds, got $duration ms", duration in 1_850L..2_150L)
                    assertEquals("yes", metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                    val firstFrame = centerColor(metadata, 400_000)
                    val secondFrame = centerColor(metadata, 1_400_000)
                    assertTrue(Color.red(firstFrame) > (Color.blue(firstFrame) + 70))
                    assertTrue(Color.blue(secondFrame) > (Color.red(secondFrame) + 70))
                }
            } finally {
                published?.let { resolver.delete(it, null, null) }
                directory.deleteRecursively()
            }
        }

    private fun centerColor(metadata: MediaMetadataRetriever, timeMicros: Long): Int {
        val frame = requireNotNull(metadata.getFrameAtTime(timeMicros, MediaMetadataRetriever.OPTION_CLOSEST))
        return try {
            frame.getPixel(frame.width / 2, frame.height / 2)
        } finally {
            frame.recycle()
        }
    }

    private fun copyVideoTrack(source: File, output: File) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(source.absolutePath)
            val track = (0 until extractor.trackCount).first { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            }
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                val destination = muxer.addTrack(format)
                muxer.start()
                val buffer = ByteBuffer.allocate(1024 * 1024)
                val sample = MediaCodec.BufferInfo()
                var size = extractor.readSampleData(buffer, 0)
                while (size >= 0) {
                    sample.set(0, size, extractor.sampleTime, extractor.sampleFlags)
                    muxer.writeSampleData(destination, buffer, sample)
                    extractor.advance()
                    buffer.clear()
                    size = extractor.readSampleData(buffer, 0)
                }
                muxer.stop()
            } finally {
                muxer.release()
            }
        } finally {
            extractor.release()
        }
    }
}
