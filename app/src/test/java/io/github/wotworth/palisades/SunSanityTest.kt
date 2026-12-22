package io.github.wotworth.palisades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * PH0-03: the sanity checks. Asserts the solstice numbers Chris expects and writes every mockup
 * date's numbers to docs/reports/PH-0-numbers.md.
 */
class SunSanityTest {
    private val h = Fixtures.horizon
    private val t = DateTimeFormatter.ofPattern("h:mm:ss a")

    @Test fun solsticeSunsetAzimuths() {
        val dec = Fixtures.day(2026, 12, 21); val jun = Fixtures.day(2027, 6, 21)
        assertEquals(238.0, dec.sunsetPos.azimuth, 2.0)
        assertEquals(302.0, jun.sunsetPos.azimuth, 2.0)
    }

    /** Chris, 22 Dec (the morning's text line): sunrise at the viewpoint, 22 Dec 2026, about 7:17 AM as published for New York. */
    @Test fun sunriseInDecember() {
        val d = Fixtures.day(2026, 12, 22)
        val local = d.sunrise.atZone(java.time.ZoneId.of("America/New_York")).toLocalTime()
        assertTrue("sunrise $local", local.isAfter(java.time.LocalTime.of(7, 14)) && local.isBefore(java.time.LocalTime.of(7, 20)))
        assertEquals("the top edge at the flat horizon", 0.0, Sun.topEdge(d.pos(d.sunrise)), 0.01)
    }

    /**
     * Chris, 22 Dec, his 3: the ring waits until the Sun comes into the picture. On the wide tile in December that is
     * early afternoon, after noon and before the Sun goes behind the cliffs.
     */
    @Test fun sunEntersTheWideTileAfterNoon() {
        val d = Fixtures.day(2026, 12, 22)
        val (jun, dec, eq) = TileModel.referenceDays(d.date, h)
        val scene = io.github.wotworth.palisades.ui.TileScene(d, d.solarNoon, h, jun, dec, eq)
        val view = io.github.wotworth.palisades.ui.viewFor(scene, TileSettings().look(), io.github.wotworth.palisades.ui.TileSize.WIDE)
        val enters = io.github.wotworth.palisades.ui.sunEnters(d, view, io.github.wotworth.palisades.ui.TileSize.WIDE)
        assertTrue("$enters", enters.isAfter(d.solarNoon) && enters.isBefore(d.behindCliffs))
        println("SUN-ENTERS wide, 22 Dec: ${t.format(enters.atZone(java.time.ZoneId.of("America/New_York")))}")
    }

    @Test fun solsticeNoonElevations() {
        val dec = Fixtures.day(2026, 12, 21); val jun = Fixtures.day(2027, 6, 21)
        assertEquals(25.6, dec.pos(dec.solarNoon).elevation, 1.0)
        assertEquals(72.5, jun.pos(jun.solarNoon).elevation, 1.0)
    }

    @Test fun refractionAtHorizonIsAboutHalfADegree() {
        assertEquals(0.57, Sun.refraction(-0.57), 0.03)
        assertEquals(0.0, Sun.refraction(86.0), 1e-9)
    }

    @Test fun behindCliffsComesBeforeSunsetEveryDayOfTheYear() {
        var d = LocalDate.of(2027, 1, 1)
        while (d.year == 2027) {
            val s = SunDay(d, h)
            assertTrue("$d", s.behindCliffs.isBefore(s.sunset))
            assertTrue("$d", s.centreCrossing.isBefore(s.behindCliffs))
            assertTrue("$d ${s.minutesEarly}", s.minutesEarly in 10.0..60.0)
            d = d.plusDays(7)
        }
    }

    @Test fun writeNumbers() {
        val dates = listOf(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 21), LocalDate.of(2027, 3, 20), LocalDate.of(2027, 6, 21), LocalDate.of(2027, 9, 23))
        val sb = StringBuilder()
        sb.appendLine("# PH-0 numbers (written by SunSanityTest)")
        sb.appendLine()
        sb.appendLine("Viewpoint ${PalisadesTokens.Viewpoint.LAT}, ${PalisadesTokens.Viewpoint.LON}, eye ${PalisadesTokens.Viewpoint.EYE_M} m above the river. Times Eastern (EST/EDT).")
        sb.appendLine()
        sb.appendLine("| Date | Solar noon | Noon elevation | Official sunset | Sunset azimuth | Behind the Palisades (cliffs + 0.5° trees) | Azimuth there | Terrain angle there (trees not included) | Minutes earlier |")
        sb.appendLine("|---|---|---|---|---|---|---|---|---|")
        for (d in dates) {
            val s = SunDay(d, h)
            val z = s.zone
            val b = s.behindPos
            sb.appendLine("| $d | ${t.format(s.solarNoon.atZone(z))} | ${"%.2f".format(s.pos(s.solarNoon).elevation)}° | ${t.format(s.sunset.atZone(z))} | ${"%.2f".format(s.sunsetPos.azimuth)}° | " +
                "${t.format(s.behindCliffs.atZone(z))} | ${"%.2f".format(b.azimuth)}° | ${"%.2f".format(h.angleAt(b.azimuth))}° | ${"%.1f".format(s.minutesEarly)} |")
        }
        sb.appendLine()
        sb.appendLine("Through 2027 (every day): minutes earlier than official sunset, range and where.")
        var d = LocalDate.of(2027, 1, 1); var lo = 99.0; var hi = 0.0; var loD = d; var hiD = d
        while (d.year == 2027) {
            val m = SunDay(d, h).minutesEarly
            if (m < lo) { lo = m; loD = d }; if (m > hi) { hi = m; hiD = d }
            d = d.plusDays(1)
        }
        sb.appendLine()
        sb.appendLine("- Fewest: ${"%.1f".format(lo)} min on $loD; most: ${"%.1f".format(hi)} min on $hiD.")
        val out = File(Fixtures.root, "docs/reports/PH-0-numbers.md")
        out.parentFile.mkdirs(); out.writeText(sb.toString())
    }

    /** Instants for the independent cross-check (tools/horizon/xcheck_sun.py, astropy): UTC, azimuth, geometric elevation. */
    @Test fun writeCrossCheckPoints() {
        val sb = StringBuilder()
        for (d in listOf(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 21), LocalDate.of(2027, 3, 20), LocalDate.of(2027, 6, 21), LocalDate.of(2027, 9, 23))) {
            val s = SunDay(d, h)
            for (at in listOf(s.solarNoon, s.solarNoon.plusSeconds(7200), s.behindCliffs, s.sunset)) {
                val p = s.pos(at)
                sb.appendLine("$at ${p.azimuth} ${p.geometric}")
            }
        }
        File(Fixtures.root, "app/build/xcheck.txt").writeText(sb.toString())
    }
}
