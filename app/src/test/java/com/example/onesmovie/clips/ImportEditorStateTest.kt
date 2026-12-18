package com.example.onesmovie.clips

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportEditorStateTest {
    private val sourceUri = "content://picker/video/8"

    @Test
    fun startsAtTheFirstSecondAndLeavesAFullSecondAtTheEndOfTheSlider() {
        val editor = ImportEditorState(
            sourceUri = sourceUri,
            videoDurationMillis = 9_400,
            capturedAt = null,
        )

        assertEquals(ImportClipRange(startMillis = 0, endMillis = 1_000), editor.selectedRange)
        assertEquals(8_400L, editor.latestStartMillis)
    }

    @Test
    fun movingTheSliderChangesTheSelectedRangeAndKeepsTheOriginalVideo() {
        val capturedAt = Instant.parse("2026-01-08T17:50:00Z")
        val editor = ImportEditorState(
            sourceUri = sourceUri,
            videoDurationMillis = 9_400,
            capturedAt = capturedAt,
        )

        val updated = editor.withStart(requestedStartMillis = 2_350)

        assertEquals(ImportClipRange(startMillis = 2_350, endMillis = 3_350), updated.selectedRange)
        assertEquals(sourceUri, updated.sourceUri)
        assertEquals(capturedAt, updated.capturedAt)
    }

    @Test
    fun aVideoShorterThanOneSecondHasNoAdjustableStart() {
        val editor = ImportEditorState(
            sourceUri = sourceUri,
            videoDurationMillis = 640,
            capturedAt = null,
        )

        assertEquals(ImportClipRange(startMillis = 0, endMillis = 640), editor.selectedRange)
        assertEquals(0L, editor.latestStartMillis)
    }
}
