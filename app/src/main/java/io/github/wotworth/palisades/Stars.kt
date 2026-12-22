package io.github.wotworth.palisades

import java.io.InputStream
import java.time.Instant
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** One star of the catalogue: right ascension and declination (degrees, J2000), visual magnitude, B-V colour index. */
class Star(val ra: Double, val dec: Double, val mag: Float, val bv: Float)

/** Where a star stands in the sky: azimuth (degrees clockwise from north) and apparent elevation (with refraction). */
data class StarPos(val azimuth: Double, val elevation: Double)

/**
 * SKY-01 (Chris, 22 Dec: "have the stars represent the true constellations from this perspective"): the
 * stars of the Yale Bright Star Catalogue (5th edition, public domain; tools/stars/make_stars.py keeps those
 * bright enough to matter) as seen from the viewpoint at any moment. Precession from J2000 to the date (Meeus,
 * Astronomical Algorithms, 21.2 to 21.4), sidereal time (12.4), and the same refraction as the Sun. Good to
 * about a hundredth of a degree, far finer than a tile pixel. Nutation, aberration and proper motion (all
 * under a hundredth of a degree here, for the stars that matter) are left out.
 */
object Stars {
    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI

    /** Reads the catalogue: one star a line, `ra,dec,vmag,bv` in degrees and magnitudes; lines starting with # are notes. */
    fun parse(input: InputStream): List<Star> = input.bufferedReader().useLines { lines ->
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { l ->
            val p = l.split(',')
            Star(p[0].toDouble(), p[1].toDouble(), p[2].toFloat(), p.getOrNull(3)?.toFloatOrNull() ?: 0.6f)
        }.toList()
    }

    /** The sky's turning at [at]: everything [position] needs that is the same for every star. */
    class Frame(at: Instant, lat: Double, lon: Double) {
        internal val sinLat = sin(rad(lat))
        internal val cosLat = cos(rad(lat))
        internal val zeta: Double
        internal val z: Double
        internal val cosTheta: Double
        internal val sinTheta: Double
        /** Local sidereal time, degrees. */
        internal val lst: Double

        init {
            val jd = at.toEpochMilli() / 86_400_000.0 + 2440587.5
            val t = (jd - 2451545.0) / 36525.0
            zeta = rad((2306.2181 * t + 0.30188 * t * t + 0.017998 * t * t * t) / 3600.0)
            z = rad((2306.2181 * t + 1.09468 * t * t + 0.018203 * t * t * t) / 3600.0)
            val theta = rad((2004.3109 * t - 0.42665 * t * t - 0.041833 * t * t * t) / 3600.0)
            cosTheta = cos(theta); sinTheta = sin(theta)
            val gmst = 280.46061837 + 360.98564736629 * (jd - 2451545.0) + 0.000387933 * t * t - t * t * t / 38710000.0
            lst = (gmst + lon).mod(360.0)
        }
    }

    fun frame(at: Instant): Frame = Frame(at, PalisadesTokens.Viewpoint.LAT, PalisadesTokens.Viewpoint.LON)

    /** Where [s] stands in the sky at [f]'s moment. */
    fun position(s: Star, f: Frame): StarPos {
        // Precession to the date.
        val a0 = rad(s.ra); val d0 = rad(s.dec)
        val cd0 = cos(d0); val sd0 = sin(d0)
        val az0 = a0 + f.zeta
        val a = cd0 * sin(az0)
        val b = f.cosTheta * cd0 * cos(az0) - f.sinTheta * sd0
        val c = f.sinTheta * cd0 * cos(az0) + f.cosTheta * sd0
        val ra = atan2(a, b) + f.z
        val dec = asin(c.coerceIn(-1.0, 1.0))
        // To the horizon.
        val h = rad(f.lst) - ra
        val sd = sin(dec); val cdec = cos(dec)
        val alt = deg(asin((f.sinLat * sd + f.cosLat * cdec * cos(h)).coerceIn(-1.0, 1.0)))
        val azN = deg(atan2(-cdec * sin(h), sd * f.cosLat - cdec * cos(h) * f.sinLat)).mod(360.0)
        return StarPos(azN, alt + Sun.refraction(alt))
    }
}
