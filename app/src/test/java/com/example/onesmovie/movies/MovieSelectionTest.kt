package com.example.onesmovie.movies

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieSelectionTest {
    private val firstClip = "content://media/external_primary/video/media/1"
    private val secondClip = "content://media/external_primary/video/media/2"
    private val thirdClip = "content://media/external_primary/video/media/3"

    @Test
    fun addsClipsInTheOrderTheyAreSelected() {
        val selection = MovieSelection()
            .toggle(thirdClip)
            .toggle(firstClip)
            .toggle(secondClip)

        assertEquals(listOf(thirdClip, firstClip, secondClip), selection.clipUris)
    }

    @Test
    fun togglingASelectedClipRemovesItFromTheMovie() {
        val selection = MovieSelection(listOf(firstClip, secondClip, thirdClip))

        assertEquals(listOf(firstClip, thirdClip), selection.toggle(secondClip).clipUris)
    }

    @Test
    fun movingAClipChangesTheMovieOrder() {
        val selection = MovieSelection(listOf(firstClip, secondClip, thirdClip))

        val reordered = selection.move(thirdClip, toIndex = 0)

        assertEquals(listOf(thirdClip, firstClip, secondClip), reordered.clipUris)
    }

    @Test
    fun requiresAtLeastTwoClipsBeforeExport() {
        assertFalse(MovieSelection().canExport)
        assertFalse(MovieSelection(listOf(firstClip)).canExport)
        assertTrue(MovieSelection(listOf(firstClip, secondClip)).canExport)
    }
}
