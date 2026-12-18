package com.example.onesmovie.clips

import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportedClipExportTest {
    @Test
    fun exportsTheSelectedSecondWithAudioAndPreservesTheSource() = runBlocking(Dispatchers.IO) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val directory = createTempDirectory(context.cacheDir.toPath(), "import-export-").toFile()
        try {
            // The synthetic H.264/AAC asset contains one second each of red, green, and blue.
            val original = instrumentation.context.assets.open("import-color-bars.mp4").use { it.readBytes() }
            val source = File(directory, "source.mp4").apply { writeBytes(original) }
            val output = File.createTempFile("clip-", ".mp4", directory)

            withTimeout(20_000L.milliseconds) {
                exportImportedClip(
                    context = context,
                    sourceUri = Uri.fromFile(source).toString(),
                    range = ImportClipRange(startMillis = 1_000, endMillis = 2_000),
                    output = output,
                )
            }

            assertArrayEquals("The source video changed", original, source.readBytes())
            assertTrue("The exporter did not write the selected clip", output.length() > 0)

            MediaMetadataRetriever().use { metadata ->
                metadata.setDataSource(output.absolutePath)
                val durationMillis = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: error("The exported MP4 has no valid duration")
                assertTrue(
                    "Expected about 1,000 ms, got $durationMillis ms",
                    durationMillis in 900L..1_100L,
                )
                assertEquals("yes", metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                assertGreenFrame(metadata, atMicros = 100_000)
                assertGreenFrame(metadata, atMicros = 900_000)
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun assertGreenFrame(metadata: MediaMetadataRetriever, atMicros: Long) {
        val frame = requireNotNull(
            metadata.getFrameAtTime(atMicros, MediaMetadataRetriever.OPTION_CLOSEST),
        ) { "No output frame near $atMicros µs" }
        try {
            val center = frame.getPixel(frame.width / 2, frame.height / 2)
            assertTrue(
                "Expected a green frame from the second segment near $atMicros µs",
                Color.green(center) > (maxOf(Color.red(center), Color.blue(center)) + 70),
            )
        } finally {
            frame.recycle()
        }
    }
}
