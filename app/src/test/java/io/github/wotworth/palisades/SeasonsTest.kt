package io.github.wotworth.palisades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** SEA-02 / SEA-04: stages blend by day of year and wrap at New Year. */
class SeasonsTest {
    @Test fun bareInWinterFullInSummer() {
        assertEquals(0f, SeasonLook.of(LocalDate.of(2027, 1, 15)).canopy, 1e-6f)
        assertEquals(1f, SeasonLook.of(LocalDate.of(2027, 7, 15)).canopy, 1e-6f)
    }

    @Test fun leafOutBlendsGradually() {
        val a = SeasonLook.of(LocalDate.of(2027, 5, 1)).canopy
        val b = SeasonLook.of(LocalDate.of(2027, 5, 8)).canopy
        assertTrue(a in 0.1f..0.9f && b > a)
    }

    @Test fun wrapsAcrossNewYear() {
        val dec31 = SeasonLook.of(LocalDate.of(2026, 12, 31)).snow
        val jan1 = SeasonLook.of(LocalDate.of(2027, 1, 1)).snow
        assertTrue(dec31 > 0.5f && kotlin.math.abs(dec31 - jan1) < 0.05f)
    }

    @Test fun peakColourLateOctober() {
        assertEquals(1f, SeasonLook.of(LocalDate.of(2027, 10, 24)).fallColor, 1e-6f)
    }
}
