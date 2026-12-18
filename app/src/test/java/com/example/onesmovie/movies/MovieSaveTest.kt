package com.example.onesmovie.movies

import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class MovieSaveTest {
    private val first = "content://media/external_primary/video/media/1"
    private val second = "content://media/external_primary/video/media/2"
    private val ordered = MovieSelection().toggle(first).toggle(second).move(second, 0)

    @Test
    fun exportsInSelectedOrderAndReturnsThePublishedMovie() {
        val cache = createTempDirectory().toFile()
        try {
            val result = runBlocking {
                saveMovie(
                    selection = ordered,
                    cacheDirectory = cache,
                    export = { clips, output ->
                        assertEquals(listOf(second, first), clips)
                        output.writeText("movie")
                    },
                ) { output ->
                    assertEquals("movie", output.readText())
                    "content://media/external_primary/video/media/3"
                }
            }

            assertEquals("content://media/external_primary/video/media/3", result)
            assertEquals(emptyList<String>(), cache.list()?.toList())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun rejectsOneClipBeforeCreatingAnExportFile() {
        val cache = createTempDirectory().toFile()
        try {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    saveMovie(
                        selection = MovieSelection().toggle(first),
                        cacheDirectory = cache,
                        export = { _, _ -> error("Single clip must not be exported") },
                    ) { error("Single clip must not be published") }
                }
            }

            assertEquals(emptyList<String>(), cache.list()?.toList())
        } finally {
            cache.deleteRecursively()
        }
    }

    @Test
    fun removesPartialExportOnFailureOrCancellationWithoutPublishingIt() {
        val cache = createTempDirectory().toFile()
        val previousMovie = cache.resolve("previous.mp4").apply { writeText("previous") }
        try {
            listOf(IOException("Export failed"), CancellationException("Export cancelled")).forEach { failure ->
                var published = false
                val thrown = runCatching {
                    runBlocking {
                        saveMovie(
                            selection = ordered,
                            cacheDirectory = cache,
                            export = { _, output ->
                                output.writeText("partial")
                                throw failure
                            },
                        ) { published = true }
                    }
                }.exceptionOrNull()

                assertEquals(failure.javaClass, thrown?.javaClass)
                assertEquals(failure.message, thrown?.message)
                assertFalse(published)
                assertEquals(listOf(previousMovie.name), cache.list()?.toList())
                assertEquals("previous", previousMovie.readText())
            }
        } finally {
            cache.deleteRecursively()
        }
    }
}
