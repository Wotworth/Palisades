package io.github.wotworth.palisades

import io.github.wotworth.palisades.ui.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** PH1-02: when the tile changes, and what it shows. */
class TileModelTest {
    private val zone = TileModel.zone
    private val date = LocalDate.of(2026, 12, 11)
    private val day = Fixtures.day(2026, 12, 11)
    private val on = TileSettings()
    private fun at(h: Int, m: Int, s: Int = 0): Instant = LocalDateTime.of(2026, 12, 11, h, m, s).atZone(zone).toInstant()

    @Test fun slotsThroughTheDay() {
        assertEquals("before", TileModel.slot(at(9, 0), day, on))
        assertEquals("before", TileModel.slot(day.solarNoon.minusSeconds(1), day, on))
        assertEquals("dot-60", TileModel.slot(at(15, 7), day, on))       // 15:00–15:15 is quarter 60
        assertEquals("dot-63", TileModel.slot(at(15, 59), day, on))
        assertEquals("set", TileModel.slot(day.behindCliffs.plusSeconds(1), day, on))
        assertEquals("day", TileModel.slot(at(15, 7), day, on.copy(live = false)))
    }

    @Test fun lastHoursStartsThreeHoursBeforeTheCliffs() {
        val b = on.copy(direction = Direction.B)
        assertEquals("before", TileModel.slot(day.behindCliffs.minus(3, ChronoUnit.HOURS).minusSeconds(60), day, b))
        assertTrue(TileModel.slot(day.behindCliffs.minus(3, ChronoUnit.HOURS).plusSeconds(60), day, b).startsWith("dot-"))
    }

    @Test fun nextUpdates() {
        // Morning: wait for the path's start (solar noon for d).
        assertEquals(day.solarNoon, TileModel.nextUpdate(at(9, 0), day, on))
        // Afternoon: the next quarter hour of the clock.
        assertEquals(at(15, 15), TileModel.nextUpdate(at(15, 7, 30), day, on))
        assertEquals(at(15, 30), TileModel.nextUpdate(at(15, 15), day, on))
        // The last quarter before the cliffs: just after the Sun goes behind them (4:00:59 PM + 30 s).
        val behind = day.behindCliffs.plusSeconds(PalisadesTokens.Live.AFTER_BEHIND_S)
        assertEquals(behind, TileModel.nextUpdate(at(16, 0, 10), day, on))
        // Then nothing until just after midnight.
        val midnight = LocalDateTime.of(2026, 12, 12, 0, 1).atZone(zone).toInstant()
        assertEquals(midnight, TileModel.nextUpdate(behind, day, on))
        assertEquals(midnight, TileModel.nextUpdate(at(15, 7), day, on.copy(live = false)))
    }

    @Test fun updatesStopAfterTheCliffs() {
        // From noon to the cliffs: about one update a quarter hour, then one for the set marker, then midnight.
        var t = at(0, 1)
        val looks = mutableListOf<Instant>()
        while (t.isBefore(LocalDateTime.of(2026, 12, 12, 0, 0).atZone(zone).toInstant())) {
            t = TileModel.nextUpdate(t, day, on); looks += t
        }
        val afternoon = looks.filter { it.isAfter(day.solarNoon) && !it.isAfter(day.behindCliffs.plusSeconds(60)) }
        // 12:00 to 4:00 PM: 17 quarter hours, plus the set marker at 4:01:29.
        assertEquals(18, afternoon.size)
        assertEquals(LocalDateTime.of(2026, 12, 12, 0, 1).atZone(zone).toInstant(), looks.last())
        assertEquals(20, looks.size)  // noon, those 18, midnight
    }

    @Test fun dotGlidesFromTheLastQuarter() {
        val a = TileModel.next(null, at(15, 0, 20), day, on)
        assertEquals("dot-60", a.slot); assertEquals(at(15, 0, 20).toEpochMilli(), a.dotAt); assertNull(a.glideFrom)
        // The same quarter hour: unchanged (the launcher isn't told).
        assertTrue(TileModel.next(a, at(15, 9), day, on) === a)
        val b = TileModel.next(a, at(15, 15, 5), day, on)
        assertEquals(a.dotAt, b.glideFrom); assertEquals(at(15, 15, 5).toEpochMilli(), b.dotAt)
        // Gone behind the cliffs: no dot, no glide.
        val c = TileModel.next(b, day.behindCliffs.plusSeconds(30), day, on)
        assertEquals("set", c.slot); assertNull(c.dotAt); assertNull(c.glideFrom)
        // A new design doesn't glide from the old one's dot.
        val d = TileModel.next(a, at(15, 15, 5), day, on.copy(direction = Direction.A))
        assertNull(d.glideFrom)
        // A new day starts afresh.
        val next = Fixtures.day(2026, 12, 12)
        val e = TileModel.next(b, LocalDateTime.of(2026, 12, 12, 0, 1).atZone(zone).toInstant(), next, on)
        assertEquals(LocalDate.of(2026, 12, 12), e.date); assertEquals("before", e.slot)
    }

    @Test fun settingsChangeTheVersion() {
        val a = TileModel.next(null, at(15, 0), day, on)
        val b = TileModel.next(a, at(15, 1), day, on.copy(seasonal = false))
        assertTrue(a.version != b.version)
        assertEquals(date, b.date)
    }

    @Test fun scenesByState() {
        val (jun, dec, eq) = TileModel.referenceDays(date, Fixtures.horizon)
        val dot = TileModel.next(null, at(15, 0), day, on)
        assertTrue(TileModel.scene(dot, day, jun, dec, eq, 0xFF0050EF, at(15, 0)).let { it.live && it.sunUp(it.now) })
        val set = TileModel.next(dot, at(17, 0), day, on)
        assertTrue(TileModel.scene(set, day, jun, dec, eq, 0xFF0050EF, at(17, 0)).let { it.live && !it.sunUp(it.now) })
        val before = TileModel.next(null, at(9, 0), day, on)
        assertTrue(!TileModel.scene(before, day, jun, dec, eq, 0xFF0050EF, at(9, 0)).live)
    }
}
