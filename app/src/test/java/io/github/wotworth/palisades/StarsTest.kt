package io.github.wotworth.palisades

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * SKY-01: where the stars stand, checked against astropy 8.0 (ICRS to AltAz at the viewpoint, no refraction;
 * the app adds the Sun's NOAA refraction to the geometric elevation). astropy also applies nutation and aberration,
 * which the app leaves out: they move a star by well under 0.05 degrees, a third of a tile pixel.
 */
class StarsTest {
    private val cases = listOf(
        Triple("Deneb", "2026-12-23T01:00:00Z", doubleArrayOf(310.35798, 45.28034, 304.2704, 32.6529)),
        Triple("Vega", "2026-12-23T01:00:00Z", doubleArrayOf(279.23473, 38.78369, 313.3058, 10.3062)),
        Triple("Altair", "2026-12-23T01:00:00Z", doubleArrayOf(297.69583, 8.86832, 279.8110, 2.3465)),
        Triple("Fomalhaut", "2026-12-23T01:00:00Z", doubleArrayOf(344.41269, -29.62224, 220.5927, 6.7454)),
        Triple("Deneb", "2026-12-22T10:30:00Z", doubleArrayOf(310.35798, 45.28034, 29.3412, 4.9198)),
        Triple("Vega", "2026-12-22T10:30:00Z", doubleArrayOf(279.23473, 38.78369, 51.2777, 15.0966)),
        Triple("Betelgeuse", "2026-12-22T10:30:00Z", doubleArrayOf(88.79294, 7.40706, 272.6479, 8.2819)),
        Triple("Altair", "2026-06-21T04:00:00Z", doubleArrayOf(297.69583, 8.86832, 118.3465, 40.6399)),
        Triple("Vega", "2026-06-21T04:00:00Z", doubleArrayOf(279.23473, 38.78369, 88.9323, 71.5336)),
    )

    @Test fun matchesAstropy() {
        for ((name, at, v) in cases) {
            val p = Stars.position(Star(v[0], v[1], 1f, 0f), Stars.frame(Instant.parse(at)))
            val az = ((p.azimuth - v[2] + 540) % 360) - 180
            assertEquals("$name at $at: azimuth", 0.0, az * Math.cos(Math.toRadians(v[3])), 0.05)
            assertEquals("$name at $at: elevation", v[3] + Sun.refraction(v[3]), p.elevation, 0.05)
        }
    }
}
