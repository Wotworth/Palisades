package io.github.wotworth.palisades

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/** The Sun as seen: azimuth (degrees clockwise from north), apparent elevation (with refraction), semi-diameter. */
data class SunPos(val azimuth: Double, val elevation: Double, val geometric: Double, val semiDiameter: Double)

/**
 * SUN-01: the NOAA solar calculator's equations (after Jean Meeus, Astronomical Algorithms), with
 * NOAA's atmospheric refraction. Good to well under 0.1 degree and a minute for this century.
 */
object Sun {
    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI

    fun position(at: Instant, lat: Double, lon: Double): SunPos {
        val jd = at.toEpochMilli() / 86_400_000.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0
        val l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)).mod(360.0)
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val c = sin(rad(m)) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(rad(2 * m)) * (0.019993 - 0.000101 * t) + sin(rad(3 * m)) * 0.000289
        val trueLong = l0 + c
        val trueAnom = m + c
        val radius = 1.000001018 * (1 - e * e) / (1 + e * cos(rad(trueAnom)))
        val omega = 125.04 - 1934.136 * t
        val lambda = trueLong - 0.00569 - 0.00478 * sin(rad(omega))
        val eps0 = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val eps = eps0 + 0.00256 * cos(rad(omega))
        val decl = deg(asin(sin(rad(eps)) * sin(rad(lambda))))
        val y = tan(rad(eps / 2)).pow(2)
        val eqTime = 4 * deg(
            y * sin(2 * rad(l0)) - 2 * e * sin(rad(m)) + 4 * e * y * sin(rad(m)) * cos(2 * rad(l0)) -
                0.5 * y * y * sin(4 * rad(l0)) - 1.25 * e * e * sin(2 * rad(m)),
        )
        val minutesUtc = ((jd + 0.5) - floor(jd + 0.5)) * 1440.0
        val trueSolar = (minutesUtc + eqTime + 4 * lon).mod(1440.0)
        val hourAngle = if (trueSolar / 4 < 0) trueSolar / 4 + 180 else trueSolar / 4 - 180
        val cosZen = (sin(rad(lat)) * sin(rad(decl)) + cos(rad(lat)) * cos(rad(decl)) * cos(rad(hourAngle))).coerceIn(-1.0, 1.0)
        val zenith = deg(acos(cosZen))
        val azDen = cos(rad(lat)) * sin(rad(zenith))
        val az = if (abs(azDen) > 1e-9) {
            val a = ((sin(rad(lat)) * cos(rad(zenith))) - sin(rad(decl))) / azDen
            val ac = deg(acos(a.coerceIn(-1.0, 1.0)))
            if (hourAngle > 0) (ac + 180).mod(360.0) else (540 - ac).mod(360.0)
        } else if (lat > 0) 180.0 else 0.0
        val geometric = 90.0 - zenith
        return SunPos(az, geometric + refraction(geometric), geometric, PalisadesTokens.Sun.SEMI_DIAMETER_AU_DEG / radius)
    }

    /** NOAA's refraction correction, degrees, for a geometric elevation in degrees. */
    fun refraction(el: Double): Double {
        if (el > 85.0) return 0.0
        val te = tan(rad(el))
        val arcsec = when {
            el > 5.0 -> 58.1 / te - 0.07 / te.pow(3) + 0.000086 / te.pow(5)
            el > -0.575 -> 1735.0 + el * (-518.2 + el * (103.4 + el * (-12.79 + el * 0.711)))
            else -> -20.774 / te
        }
        return arcsec / 3600.0
    }

    /**
     * The apparent elevation of the Sun's top edge: the edge's geometric elevation plus the refraction
     * at that elevation (refraction is what lifts the edge into view at sunset).
     */
    fun topEdge(p: SunPos): Double {
        val g = p.geometric + p.semiDiameter
        return g + refraction(g)
    }
}

/** One minute of today's path. */
data class PathPoint(val at: Instant, val azimuth: Double, val elevation: Double)

/**
 * SUN-02 / SUN-03: the afternoon for one date at the viewpoint: the path at 1-minute steps from solar
 * noon to official sunset, official sunset (top edge at the flat horizon, apparent), and when and where
 * the Sun's top edge drops below the terrain horizon ("behind the Palisades").
 */
class SunDay(val date: LocalDate, val horizon: Horizon, val treeLine: Double = PalisadesTokens.Terrain.TREE_LINE_DEG, val lat: Double = PalisadesTokens.Viewpoint.LAT, val lon: Double = PalisadesTokens.Viewpoint.LON, val zone: ZoneId = ZoneId.of(PalisadesTokens.Viewpoint.ZONE)) {
    fun pos(at: Instant) = Sun.position(at, lat, lon)

    /** TER-07: what hides the Sun: the terrain horizon plus the tree line on top of it. */
    fun skyline(az: Double) = horizon.angleAt(az) + treeLine

    /** Solar noon: the highest point, found by golden-section search over the local day's 10:00 to 15:00. */
    val solarNoon: Instant = run {
        var a = date.atTime(10, 0).atZone(zone).toInstant().epochSecond.toDouble()
        var b = date.atTime(15, 0).atZone(zone).toInstant().epochSecond.toDouble()
        val g = (Math.sqrt(5.0) - 1) / 2
        while (b - a > 1) {
            val c = b - g * (b - a); val d = a + g * (b - a)
            if (pos(sec(c)).geometric > pos(sec(d)).geometric) b = d else a = c
        }
        sec((a + b) / 2)
    }

    /** Official sunrise (Chris, 22 Dec, for the morning's text line): the top edge's apparent elevation reaches 0. */
    val sunrise: Instant = run {
        val f = { t: Double -> Sun.topEdge(pos(sec(t))) }
        var b = solarNoon.epochSecond.toDouble()
        var a = b
        while (f(a) >= 0) { b = a; a -= 60.0; require(b - a < 13 * 3600 && solarNoon.epochSecond - a < 13 * 3600) { "no sunrise on $date" } }
        while (b - a > PalisadesTokens.Sun.ROOT_TOLERANCE_S) { val m = (a + b) / 2; if (f(m) < 0) a = m else b = m }
        sec((a + b) / 2)
    }

    /** Official sunset: the top edge's apparent elevation reaches 0 (the flat horizon). */
    val sunset: Instant = findAfterNoon { p -> Sun.topEdge(p) - 0.0 }

    /** Behind the Palisades: the top edge's apparent elevation reaches the skyline (terrain and tree line) at its azimuth. */
    val behindCliffs: Instant = findAfterNoon { p -> Sun.topEdge(p) - skyline(p.azimuth) }

    val sunsetPos: SunPos get() = pos(sunset)
    val behindPos: SunPos get() = pos(behindCliffs)

    /** The Sun's centre crosses the cliff line (where the drawn arc meets it), a minute or two before [behindCliffs]. */
    val centreCrossing: Instant = findAfterNoon { p -> p.elevation - skyline(p.azimuth) }

    /** Minutes the Sun disappears behind the cliffs before official sunset. */
    val minutesEarly: Double get() = (sunset.epochSecond - behindCliffs.epochSecond) / 60.0

    /** The path every [PalisadesTokens.Sun.STEP_MIN] minutes from [from] to [to], both included. */
    fun path(from: Instant, to: Instant): List<PathPoint> {
        val out = ArrayList<PathPoint>()
        var t = from
        while (t.isBefore(to)) {
            val p = pos(t); out += PathPoint(t, p.azimuth, p.elevation)
            t = t.plusSeconds(PalisadesTokens.Sun.STEP_MIN * 60)
        }
        val p = pos(to); out += PathPoint(to, p.azimuth, p.elevation)
        return out
    }

    private fun sec(s: Double): Instant = Instant.ofEpochMilli(Math.round(s * 1000))

    /** The first time after solar noon at which [f] turns negative (bisection after a minute scan). */
    private fun findAfterNoon(f: (SunPos) -> Double): Instant {
        var a = solarNoon.epochSecond.toDouble()
        if (f(pos(sec(a))) < 0) return solarNoon
        var b = a
        while (true) {
            b += 60.0
            if (f(pos(sec(b))) < 0) break
            a = b
            require(b - solarNoon.epochSecond < 12 * 3600) { "no crossing on $date" }
        }
        while (b - a > PalisadesTokens.Sun.ROOT_TOLERANCE_S) {
            val m = (a + b) / 2
            if (f(pos(sec(m))) < 0) b = m else a = m
        }
        return sec((a + b) / 2)
    }
}
