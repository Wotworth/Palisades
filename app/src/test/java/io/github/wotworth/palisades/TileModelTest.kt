package io.github.wotworth.palisades

import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** PH1-02: when the tile changes, and what it shows. */
class TileModelTest {
    private val zone = TileModel.zone
    private val date = LocalDate.of(2026, 12, 11)
    private val day = Fixtures.day(2026, 12, 11)
    /** Version 1 (the tile colour), whose rules the first tests check; [v2] is version 2, the default. */
    private val on = TileSettings(palette = Palette.ACCENT)
    private val v2 = TileSettings()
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

    /** ANI-01: a glide is one step. After a missed quarter hour (the phone asleep) the picture just changes, in both looks. */
    @Test fun noGlideAfterAMissedQuarter() {
        for (s in listOf(on, v2)) {
            val a = TileModel.next(null, at(15, 0, 20), day, s)
            // A late look still glides: 22 minutes on.
            assertEquals("$s", a.dotAt, TileModel.next(a, at(15, 22, 0), day, s).glideFrom)
            // The 3:15 look never ran: at 3:30 the Sun is two steps on.
            val late = TileModel.next(a, at(15, 30, 5), day, s)
            assertTrue("$s", late.slot.endsWith("-62")); assertNotNull(late.dotAt)
            assertNull("no glide across a gap: $s", late.glideFrom); assertNull(late.glideFromVersion)
            // From there the next step glides again.
            assertEquals("$s", late.dotAt, TileModel.next(late, at(15, 45, 1), day, s).glideFrom)
        }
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

    // ---- GFX-08, PH1-02 for version 2 (Chris, 13 Dec): natural colours are the default, redrawn every
    // 15 minutes from first light until dark, and once for the night.

    @Test fun naturalIsTheDefault() {
        assertEquals(Palette.NATURAL, TileSettings().palette)
        assertEquals(Palette.NATURAL, TileSettings().look().palette)
        assertEquals(PalisadesTokens.Natural.SKY.first().el, PalisadesTokens.Natural.NIGHT_EL, 0.0)
    }

    @Test fun naturalSlotsThroughTheDay() {
        assertEquals("night-12", TileModel.slot(at(3, 0), day, v2))      // SKY-01: night has quarter hours too
        assertEquals("sky-24", TileModel.slot(at(6, 10), day, v2))       // dawn: the Sun about 11 degrees down
        assertEquals("sky-40", TileModel.slot(at(10, 5), day, v2))
        assertEquals("sky-60", TileModel.slot(at(15, 7), day, v2))
        assertEquals("dusk-64", TileModel.slot(day.behindCliffs.plusSeconds(1), day, v2))   // 4:01 PM
        assertEquals("dusk-69", TileModel.slot(at(17, 20), day, v2))     // the Sun about 9 degrees down
        assertEquals("night-76", TileModel.slot(at(19, 0), day, v2))
        assertEquals("day", TileModel.slot(at(15, 7), day, v2.copy(live = false)))
    }

    /** Every look of one day, from just after midnight to just after the next. */
    private fun looks(d: SunDay, s: TileSettings, quarterAtNight: Boolean = false): List<Instant> {
        val end = d.date.plusDays(1).atStartOfDay(zone).toInstant()
        var t = d.date.atStartOfDay(zone).toInstant().plusSeconds(60)
        val out = mutableListOf<Instant>()
        while (t.isBefore(end)) { t = TileModel.nextUpdate(t, d, s, quarterAtNight); out += t }
        return out
    }

    @Test fun naturalUpdatesFromFirstLightUntilDark() {
        val looks = looks(day, v2)
        // First light: the minute the Sun comes within 18 degrees of the horizon, 5:32 AM on 11 Dec.
        val first = looks.first()
        assertTrue(first.isBefore(day.solarNoon))
        assertEquals(-18.0, day.pos(first).elevation, 0.2)
        // From then every quarter hour of the clock, and once just after the Sun goes behind the cliffs, until dark.
        val dark = looks.first { it.isAfter(day.solarNoon) && day.pos(it).elevation < -18.0 }
        val lit = looks.filter { !it.isAfter(dark) }
        lit.zipWithNext().forEach { (a, b) -> assertTrue("$a to $b", Duration.between(a, b).seconds in 1..900) }
        // LIT-01: while the morning light comes down the cliffs, every 3 minutes, from the minute it starts.
        // (and the look that ends it, on the next 3 minutes after the light has reached the river).
        val odd = lit.drop(1).filterNot { it.atZone(zone).minute % 15 == 0 || it == day.behindCliffs.plusSeconds(PalisadesTokens.Live.AFTER_BEHIND_S) || TileModel.rising(it, day) }
        assertTrue("$odd", odd.size <= 1 && odd.all { TileModel.rising(it.minusSeconds(PalisadesTokens.Live.RISE_UPDATE_MINUTES * 60), day) })
        val rise = lit.filter { TileModel.rising(it, day) }
        rise.zipWithNext().forEach { (a, b) -> assertTrue("$a to $b", Duration.between(a, b).seconds <= PalisadesTokens.Live.RISE_UPDATE_MINUTES * 60) }
        assertTrue("the light's first minute", !TileModel.rising(rise.first().minusSeconds(60), day))
        assertTrue(day.behindCliffs.plusSeconds(PalisadesTokens.Live.AFTER_BEHIND_S) in lit)
        assertTrue("dark by the quarter hour after the Sun is 18 degrees down", day.pos(dark.minusSeconds(900)).elevation >= -18.0)
        // SKY-01: while the tile is on screen, the night's stars turn every quarter hour too.
        val seenLooks = looks(day, v2, quarterAtNight = true)
        assertTrue(seenLooks.zipWithNext().all { (a, b) -> Duration.between(a, b).seconds in 1..900 })
        // Without the launcher's "seen" (background looks), night is one look: nothing more until just after midnight.
        assertEquals(dark, looks[looks.size - 2])
        assertEquals(LocalDateTime.of(2026, 12, 12, 0, 1).atZone(zone).toInstant(), looks.last())
        // And every look before midnight shows something new.
        var state: TileState? = null
        val versions = looks.dropLast(1).map { t -> TileModel.next(state, t, day, v2).also { state = it }.version }
        assertEquals(versions.size, versions.toSet().size)

        val june = Fixtures.day(2027, 6, 21)
        val summer = looks(june, v2)
        val time = java.time.format.DateTimeFormatter.ofPattern("h:mm a")
        fun line(d: SunDay, l: List<Instant>) = "${d.date}: ${l.size} looks, first light ${time.format(l.first().atZone(zone))}, dark ${time.format(l[l.size - 2].atZone(zone))}"
        println("NATURAL-UPDATES ${line(day, looks)}; ${line(june, summer)}; version 1: ${looks(day, on).size} and ${looks(june, on).size}")
        assertEquals(64, looks.size)     // LIT-01: 10 more, every 3 minutes while the light comes down the cliffs; 5:32 AM, the quarter hours 5:45 AM to 6:15 PM (51), 4:01:29 PM, 12:01 AM
        assertEquals(90, summer.size)    // LIT-01: 9 more; 3:16 AM, the quarter hours 3:30 AM to 10:45 PM (78), 8:07:36 PM, 12:01 AM
    }

    @Test fun naturalGlidesOnlyWhileTheSunMoves() {
        val a = TileModel.next(null, at(15, 0, 20), day, v2)
        assertEquals("sky-60", a.slot); assertEquals(at(15, 0, 20).toEpochMilli(), a.dotAt); assertNull(a.glideFrom)
        assertTrue(TileModel.next(a, at(15, 9), day, v2) === a)
        val b = TileModel.next(a, at(15, 15, 5), day, v2)
        assertEquals(a.dotAt, b.glideFrom)
        assertEquals("the glide starts from the picture shown before", a.version, b.glideFromVersion)
        // Behind the cliffs: the set marker, no glide. Dusk goes on changing every quarter hour, without one.
        val c = TileModel.next(b, day.behindCliffs.plusSeconds(30), day, v2)
        assertEquals("dusk-64", c.slot); assertNotNull(c.dotAt); assertNull(c.glideFrom)
        val d = TileModel.next(c, at(16, 15, 2), day, v2)
        assertEquals("dusk-65", d.slot); assertNull(d.glideFrom); assertTrue(c.version != d.version)
        // SKY-01: night changes each quarter hour too (the stars turn), at its own moment.
        val e = TileModel.next(d, at(19, 0), day, v2)
        assertEquals("night-76", e.slot); assertEquals(at(19, 0).toEpochMilli(), e.dotAt)
        assertTrue(TileModel.next(e, at(19, 10), day, v2) === e)
        assertEquals("night-90", TileModel.next(e, at(22, 30), day, v2).slot)
        // Changing the look starts afresh: no glide from the other look's picture.
        val f = TileModel.next(a, at(15, 15, 5), day, on)
        assertEquals("dot-61", f.slot); assertNull(f.glideFrom)
        assertTrue(f.version != b.version)
    }

    @Test fun naturalScenesByState() {
        val (jun, dec, eq) = TileModel.referenceDays(date, Fixtures.horizon)
        fun scene(now: Instant, s: TileSettings = v2) = TileModel.scene(TileModel.next(null, now, day, s), day, jun, dec, eq, 0xFF10893E, at(12, 0))
        // Morning: lit as the Sun is then; the crossing still a ring (the Sun hasn't gone behind yet today).
        val morning = scene(at(9, 30))
        assertEquals(at(9, 30), morning.now); assertTrue(morning.live && morning.sunUp(morning.now))
        // Dusk: lit as then, with the set marker.
        val dusk = scene(at(16, 45))
        assertEquals(at(16, 45), dusk.now); assertTrue(dusk.live && !dusk.sunUp(dusk.now))
        // Night: a moment well inside it, the ring before dawn and the set marker after dusk.
        val am = scene(at(2, 0)); val pm = scene(at(20, 0))
        assertTrue(am.sunUp(am.now)); assertTrue(!pm.sunUp(pm.now))
        assertTrue(day.pos(am.now).elevation < -18.0 && day.pos(pm.now).elevation < -18.0)
        assertEquals(date, TileModel.dateAt(am.now)); assertEquals(date, TileModel.dateAt(pm.now))
        // Live updates off: a morning light with no Sun, the ring; the same whenever it is drawn.
        val still = scene(at(15, 0), v2.copy(live = false))
        assertTrue(!still.live && still.sunUp(still.now))
        assertEquals(day.solarNoon.minusSeconds(9000), still.now)
        assertEquals(still.now, scene(at(21, 0), v2.copy(live = false)).now)
    }

    /**
     * Chris, 21 Dec (the tile jumped after hours away): a state's version is the same in every process. Android restarts
     * the app while it isn't in use; the version used to come from Kotlin's hashCode, whose value for the look's
     * switches changes with each process on Android (this JVM happens to give the same one each run). So a fixed state
     * has a fixed version.
     */
    @Test fun versionIsTheSameInEveryProcess() {
        val s = TileState(date, "sky-60", at(15, 0).toEpochMilli(), null, v2, 0L)
        assertEquals(VERSION_SKY_60, s.version)
        assertEquals(VERSION_SKY_60_V1, s.copy(settings = on).version)
        assertTrue(s.copy(glideFromVersion = 1L).version != s.version)
        assertTrue(s.copy(settings = v2.copy(direction = Direction.B)).version != s.version)
    }

    /** The moments of a 30-picture glide of [hours] from [from] to [to], eased as the app eases it. */
    private fun moments(from: Instant, to: Instant): List<Instant> {
        val hours = (to.toEpochMilli() - from.toEpochMilli()) / 3_600_000.0
        return TileModel.glideMoments(from, to, (1..30).map { TileModel.glideEase(it / 30f, hours) }, day)
    }

    /**
     * Chris, 21 Dec, with SKY-01 (22 Dec): a glide into the night spends most of its pictures on dusk, and its last few
     * on the stars turning, however long the night has been.
     */
    @Test fun glideIntoTheNightSpendsItsPicturesOnDusk() {
        val to = at(23, 45)
        val m = moments(at(13, 0), to)
        assertEquals(to, m.last())
        assertTrue("in order", m.zipWithNext().all { (a, b) -> !b.isBefore(a) })
        val el = m.map { day.pos(it).elevation }
        val night = el.count { it < PalisadesTokens.Natural.NIGHT_EL }
        val dusk = el.count { it >= PalisadesTokens.Natural.NIGHT_EL && it < PalisadesTokens.Animation.GLIDE_TWILIGHT_TOP_EL }
        assertTrue("a few pictures of the turning stars: $el", night in 3..10)
        assertTrue("most in dusk: $el", dusk >= 12)
    }

    /** Chris, 22 Dec: on waking, the stars turn, then the sky lightens for sunrise. */
    @Test fun glideFromTheNightTurnsTheStarsThenDawn() {
        val m = moments(LocalDateTime.of(2026, 12, 11, 0, 1).atZone(zone).toInstant(), at(7, 1))
        val el = m.map { day.pos(it).elevation }
        val night = el.count { it < PalisadesTokens.Natural.NIGHT_EL }
        assertTrue("the stars first: $el", el.first() < PalisadesTokens.Natural.NIGHT_EL && night in 5..15)
        assertTrue("then the dawn: $el", el.count { it >= PalisadesTokens.Natural.NIGHT_EL } >= 15)
        assertTrue("in order", el.zipWithNext().all { (a, b) -> b >= a - 1e-6 || a < -30 })
    }

    private companion object {
        const val VERSION_SKY_60 = 4142997119L
        const val VERSION_SKY_60_V1 = 1197656446L
    }
}
