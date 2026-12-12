package com.example.onesmovie.clips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ImportClipRangeTest {
    @Test
    fun selectsOneSecondAtTheChosenStart() {
        val range = selectImportClipRange(videoDurationMillis = 8_000, requestedStartMillis = 2_300)

        assertEquals(ImportClipRange(startMillis = 2_300, endMillis = 3_300), range)
    }

    @Test
    fun keepsAFullSecondWhenTheChosenStartIsTooCloseToTheEnd() {
        val range = selectImportClipRange(videoDurationMillis = 8_000, requestedStartMillis = 7_800)

        assertEquals(ImportClipRange(startMillis = 7_000, endMillis = 8_000), range)
    }

    @Test
    fun selectsTheWholeVideoWhenItIsShorterThanASecond() {
        val range = selectImportClipRange(videoDurationMillis = 650, requestedStartMillis = 200)

        assertEquals(ImportClipRange(startMillis = 0, endMillis = 650), range)
    }

    @Test
    fun startsAtZeroWhenTheChosenStartIsNegative() {
        val range = selectImportClipRange(videoDurationMillis = 8_000, requestedStartMillis = -100)

        assertEquals(ImportClipRange(startMillis = 0, endMillis = 1_000), range)
    }

    @Test
    fun rejectsVideoWithoutAPositiveDuration() {
        assertThrows(IllegalArgumentException::class.java) {
            selectImportClipRange(videoDurationMillis = 0, requestedStartMillis = 0)
        }
    }
}
