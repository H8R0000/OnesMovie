package com.example.onesmovie.clips

import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ImportedClipSaveTest {
    @get:Rule
    val files = TemporaryFolder()

    private val range = ImportClipRange(startMillis = 2_300, endMillis = 3_300)

    @Test
    fun publishesOnlyTheExportedSegmentWithTheOriginalCaptureDate() = runBlocking {
        val original = files.newFile("original.mp4").apply { writeText("original video") }
        val cache = files.newFolder("cache")
        val sourceUri = original.toURI().toString()
        val capturedAt = Instant.parse("2026-01-08T17:50:00Z")
        var published: Pair<String, Instant?>? = null

        saveImportedClip(
            sourceUri = sourceUri,
            range = range,
            capturedAt = capturedAt,
            cacheDirectory = cache,
            export = { source, selectedRange, output ->
                assertEquals(sourceUri, source)
                assertEquals(range, selectedRange)
                assertEquals(cache, output.parentFile)
                output.writeText("exported second")
            },
            publish = { output, date -> published = output.readText() to date },
        )

        assertEquals("exported second" to capturedAt, published)
        assertEquals("original video", original.readText())
        assertEquals(emptyList<String>(), cache.list()?.toList())
    }

    @Test
    fun discardsPartialExportWithoutPublishingWhenExportFails() = runBlocking {
        val original = files.newFile("original.mp4").apply { writeText("original video") }
        val cache = files.newFolder("cache")
        val failure = IOException("Export failed")
        var published = false

        val result = runCatching {
            saveImportedClip(
                sourceUri = original.toURI().toString(),
                range = range,
                capturedAt = null,
                cacheDirectory = cache,
                export = { _, _, output ->
                    output.writeText("partial export")
                    throw failure
                },
                publish = { _, _ -> published = true },
            )
        }

        assertEquals(failure.javaClass, result.exceptionOrNull()?.javaClass)
        assertEquals(failure.message, result.exceptionOrNull()?.message)
        assertFalse(published)
        assertEquals("original video", original.readText())
        assertEquals(emptyList<String>(), cache.list()?.toList())
    }

    @Test
    fun discardsTemporaryClipWhenPublishingFails() = runBlocking {
        val cache = files.newFolder("cache")
        val failure = IOException("Publishing failed")

        val result = runCatching {
            saveImportedClip(
                sourceUri = "content://picker/video/8",
                range = range,
                capturedAt = null,
                cacheDirectory = cache,
                export = { _, _, output -> output.writeText("exported second") },
                publish = { _, _ -> throw failure },
            )
        }

        assertEquals(failure.javaClass, result.exceptionOrNull()?.javaClass)
        assertEquals(failure.message, result.exceptionOrNull()?.message)
        assertEquals(emptyList<String>(), cache.list()?.toList())
    }

    @Test
    fun discardsPartialExportWhenCancelled() = runBlocking {
        val cache = files.newFolder("cache")
        val cancellation = CancellationException("Import cancelled")
        var published = false

        val result = runCatching {
            saveImportedClip(
                sourceUri = "content://picker/video/8",
                range = range,
                capturedAt = null,
                cacheDirectory = cache,
                export = { _, _, output ->
                    output.writeText("partial export")
                    throw cancellation
                },
                publish = { _, _ -> published = true },
            )
        }

        assertEquals(cancellation.javaClass, result.exceptionOrNull()?.javaClass)
        assertEquals(cancellation.message, result.exceptionOrNull()?.message)
        assertFalse(published)
        assertEquals(emptyList<String>(), cache.list()?.toList())
    }
}
