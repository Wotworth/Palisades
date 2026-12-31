package io.github.wotworth.palisades.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.wotworth.palisades.Horizon
import io.github.wotworth.palisades.PalisadesTokens
import io.github.wotworth.palisades.PalisadesTokens.Natural as N
import io.github.wotworth.palisades.SeasonLook
import io.github.wotworth.palisades.Shade
import io.github.wotworth.palisades.Star
import io.github.wotworth.palisades.Stars
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * Version 2's picture, worked out sample by sample (Chris, 13 Dec: natural colours that still look right
 * when zoomed in). The land is drawn at its true scale from the terrain data: every tree, rock rib, ledge
 * and trunk has its size in metres, most of them smaller than a pixel, and each pixel is the average of
 * SUPERSAMPLE x SUPERSAMPLE samples, the way a camera's pixel averages what falls on it. That is what keeps
 * the picture from turning into flat shapes when it is enlarged.
 */

private class SkyNow(val top: C3, val mid: C3, val hor: C3, val warm: C3, val warmth: Float)

/** The sky's colours with the Sun at [el] degrees, blended between the keyframes in [N.SKY]. */
private fun skyNow(el: Double): SkyNow {
    val keys = N.SKY
    val i = keys.indexOfLast { it.el <= el }.coerceIn(0, keys.size - 2)
    val a = keys[i]; val b = keys[i + 1]
    val f = smooth01(((el - a.el) / (b.el - a.el)).toFloat())
    return SkyNow(lerp(c3(a.top), c3(b.top), f), lerp(c3(a.mid), c3(b.mid), f), lerp(c3(a.horizon), c3(b.horizon), f),
        lerp(c3(a.warm), c3(b.warm), f), a.warmth + (b.warmth - a.warmth) * f)
}

/**
 * Distance along the skyline: for each azimuth, how far away the cliffs are (smoothed a little) and how
 * many metres of skyline lie between it and the start of the terrain file. Fixed to the azimuth, so the
 * trees and the rock stand in the same places in every picture.
 */
private class Along(hz: Horizon) {
    private val step = 0.05
    private val from = hz.from
    private val n = ((hz.to - hz.from) / step).toInt() + 1
    private val dist = FloatArray(n)
    private val u = FloatArray(n)

    init {
        for (k in 0 until n) {
            val a = from + k * step
            var d = 0.0
            for (j in -4..4) d += max(hz.distanceAt(a + j * 0.25), N.NEAR_LIMIT_M)
            dist[k] = (d / 9.0).toFloat()
            if (k > 0) u[k] = u[k - 1] + (0.5 * (dist[k - 1] + dist[k]) * Math.toRadians(step)).toFloat()
        }
    }

    fun dist(az: Double): Float {
        val x = ((az - from) / step).coerceIn(0.0, n - 1.001)
        val i = x.toInt(); val f = (x - i).toFloat()
        return dist[i] + (dist[i + 1] - dist[i]) * f
    }

    fun u(az: Double): Float {
        val x = (az - from) / step
        if (x <= 0) return (x * step * Math.toRadians(1.0) * dist[0]).toFloat()
        if (x >= n - 1) return u[n - 1] + ((x - (n - 1)) * Math.toRadians(step) * dist[n - 1]).toFloat()
        val i = x.toInt(); val f = (x - i).toFloat()
        return u[i] + (u[i + 1] - u[i]) * f
    }
}

private const val SIN55 = 0.8192f
private const val COS55 = 0.5736f
private const val RIM = 0
private const val LEDGE = 1
private const val SLOPE = 2
private val SHADOW_TAPS = floatArrayOf(1.6f, 4.5f, 11f, 26f)

/**
 * Mockups only (Chris, 20 Dec: the contours "aren't entirely consistent" with what he sees): the trees and
 * buildings above the terrain skyline as measured by USGS lidar, degrees by azimuth (tools/horizon/canopy.csv).
 * Null in the app.
 */
@Volatile internal var mockCanopy: io.github.wotworth.palisades.Horizon? = null

/**
 * GFX-08, TER-07 (Chris, 20 Dec: "Keep the rock fall like this"): the rock fall of 12 May 2012 just south of
 * State Line Lookout, drawn in version 2 (PalisadesTokens.RockFall). The switch is for the mockups' with and
 * without pictures; the app always draws it.
 */
@Volatile internal var drawRockFall: Boolean = true
/** SKY-01: the stars (assets/stars.csv), read once by [TileEngine.render]; empty until then, or if it can't be read. */
@Volatile internal var starCatalog: List<Star> = emptyList()
@Volatile internal var starsRead = false
/** LIT-01: the hills' shadow on the cliffs (assets/shade.csv), read once by [TileEngine.render]; null until then, or if it can't be read. */
@Volatile internal var shadeTable: Shade? = null
@Volatile internal var shadeRead = false

/**
 * LIT-01: the morning Sun's light on the land, 0..1, with the Sun at [sunEl] degrees and azimuth [sunAz] (with the shade
 * table; in the afternoon, from WEST_FROM_AZ on, the old ramp to DIRECT_FULL_EL). [full] counts the morning's ramp as done:
 * a glide's "lit" cliffs are drawn so, and each glide picture scales them by [sunriseGain].
 */
internal fun directAt(sunEl: Double, sunAz: Double, full: Boolean = false): Float {
    val aft = smooth01((sunEl / N.DIRECT_FULL_EL).toFloat())
    val mor = if (full) 1f else smooth01(((sunEl - N.DIRECT_MORNING_FROM_EL) / (N.DIRECT_MORNING_FULL_EL - N.DIRECT_MORNING_FROM_EL)).toFloat())
    return mor + (aft - mor) * smooth01(((sunAz - N.WEST_FROM_AZ) / N.WEST_SPAN_AZ).toFloat())
}

/** LIT-01, for a glide: the share of the full morning light (see [directAt]) the Sun gives at [sunEl], [sunAz]. */
fun sunriseGain(sunEl: Double, sunAz: Double): Float = directAt(sunEl, sunAz).let { d -> directAt(sunEl, sunAz, true).let { f -> if (f > 1e-4f) (d / f).coerceIn(0f, 1f) else 0f } }

/** SKY-01: the faintest star showing with the Sun at [sunEl] degrees (PalisadesTokens.Stars.TWILIGHT_SUN_EL and _MAG). */
internal fun faintestShowing(sunEl: Double): Float {
    val st = PalisadesTokens.Stars
    val e = st.TWILIGHT_SUN_EL; val m = st.TWILIGHT_MAG
    if (sunEl >= e[0]) return -9f
    for (i in 1 until e.size) if (sunEl >= e[i]) return m[i - 1] + (m[i] - m[i - 1]) * ((e[i - 1] - sunEl) / (e[i - 1] - e[i])).toFloat()
    return st.MAG_LIMIT
}
/** Mockups only: the sky drawn pure magenta, so a test can trace the land's outline exactly. */
@Volatile internal var mockKeySky: Boolean = false
private val RF = PalisadesTokens.RockFall
private val FALL_AZ = RF.AZIMUTH
private val SCAR_HALF_M = RF.SCAR_HALF_M
private val CONE_TOP_M = RF.CONE_TOP_M
private val CONE_TOE_M = RF.CONE_TOE_M
private val COLUMN_M = RF.COLUMN_M
private val SCAR_TONES = RF.TONES.map { c -> floatArrayOf((c shr 16 and 0xFF) / 255f, (c shr 8 and 0xFF) / 255f, (c and 0xFF) / 255f) }.toTypedArray()

/**
 * Works out the natural picture for one moment: [skyImage] (the whole tile) and [frontImage] (the cliffs,
 * their trees and the river, see-through where the sky shows), each [w] x [h] pixels at [px] pixels an epx.
 */
internal class NaturalRender(
    private val scene: TileScene, look: Look, private val tile: TileSize, private val view: View, private val w: Int, private val h: Int, private val px: Float,
    /** LIT-01, for a glide: 1 draws every spot the hills could shade in sunlight, 0 in their shadow; negative (the default) as it is. */
    private val shadeOverride: Float = -1f,
) {
    private val day = scene.day
    /** With the seasonal touches off (PH1-04) the scene stays in midsummer. */
    private val season: SeasonLook = if (look.seasonal) scene.season else SeasonLook.of(LocalDate.of(day.date.year, 7, 15))
    private val sunPos = day.pos(scene.dotTime)
    val sunAz: Double = sunPos.azimuth
    val sunEl: Double = sunPos.elevation
    private val sx = view.sx.toFloat()
    private val sy = view.sy.toFloat()
    private val yw = view.yWater.toFloat()
    private val sk = skyNow(sunEl)
    private val sunX = view.x(sunAz)
    private val sunY = view.y(sunEl)

    // The light. Everything on the land is its own colour times this.
    private val dayness = smooth01(((sunEl + 6.0) / 12.0).toFloat())
    private val night = smooth01(((-sunEl - 5.0) / 8.0).toFloat())
    private val exposure = N.NIGHT_FLOOR + (1f - N.NIGHT_FLOOR) * smooth01(((sunEl - N.DUSK_END_EL) / N.DUSK_SPAN_EL).toFloat())
    /** 0 with the Sun behind the viewer (morning), 1 with it in front, over the cliffs (afternoon). */
    private val west = smooth01(((sunAz - N.WEST_FROM_AZ) / N.WEST_SPAN_AZ).toFloat())
    /** LIT-01: the hills' shadow on the cliffs, while the Sun is low enough for it to matter. */
    private val shades: Shade? = shadeTable?.takeIf { sunEl < PalisadesTokens.Shade.MAX_EL }
    /**
     * The sunlight's strength. With the hills' shadow drawn, the morning Sun (behind the viewer) lights the cliffs
     * as soon as it reaches them, as in Chris's photo (LIT-01); in the afternoon it ramps up as before.
     */
    private val direct = if (shadeTable == null) smooth01((sunEl / N.DIRECT_FULL_EL).toFloat()) else directAt(sunEl, sunAz, shadeOverride >= 0f)
    /** The light on the river: as [direct], but never counted as full (the river's not part of a glide's shade mix). */
    private val directWater = if (shadeTable == null) direct else directAt(sunEl, sunAz)
    private val sunCol = run {
        val aft = lerp(c3(N.SUNLIGHT_LOW), c3(N.SUNLIGHT_HIGH), smooth01((sunEl / N.LOW_SUN_EL).toFloat()))
        if (shadeTable == null) aft else lerp(lerp(c3(N.SUNLIGHT_SUNRISE), aft, smooth01((sunEl / N.SUNLIGHT_SUNRISE_EL).toFloat())), aft, west)
    }
    private val twilight = 1f - smooth01(((sunEl + 1.0) / 5.0).toFloat())
    /** The sky's own light: by day from all of it, after sunset mostly from the blue overhead (the glow is behind the cliffs). */
    private val ambientCol: C3 = run {
        val a = lerp(sk.top, sk.hor, 0.5f - N.DUSK_BLUE * twilight)
        val m = max(a.r, max(a.g, a.b)).coerceAtLeast(1e-3f)
        lerp(WHITE3, c3(a.r / m, a.g / m, a.b / m), N.AMBIENT_TINT)
    }
    private val ambient: C3 = ambientCol * (N.AMBIENT * exposure)
    private val aR = ambient.r; private val aG = ambient.g; private val aB = ambient.b
    private val dR = sunCol.r * N.DIRECT; private val dG = sunCol.g * N.DIRECT; private val dB = sunCol.b * N.DIRECT
    private val warmH = N.WARM_HEIGHT_DEG * (1f + N.WARM_TWILIGHT_LIFT * twilight)
    private val warmReach = N.WARM_REACH_DEG * (1f + N.WARM_TWILIGHT_WIDEN * twilight)
    private val warmPale = N.WARM_PALE * (1f - 0.8f * twilight)
    private val paleC = c3(N.WARM_PALE_COLOR)
    private val sinEl = sin(Math.toRadians(sunEl)).toFloat()
    private val cosEl = cos(Math.toRadians(sunEl)).toFloat()
    /** The Sun's direction measured from the way the cliff face looks: 0 is straight onto the face. */
    private val dFace = Math.toRadians(sunAz - N.FACE_AZ).toFloat()
    /** Sunlight on the talus slope (leaning back about 35 degrees), and whether trees standing on it catch the Sun. */
    private val slopeDot = SIN55 * sinEl + COS55 * cosEl * cos(dFace)
    private val slopeLit = max(0f, slopeDot) * direct
    private val slopeSun = smooth01((slopeDot + 0.1f) / 0.2f) * direct
    /** Raking light throws each rock rib's shadow on the next: which side they fall, and how long they are. */
    private val shadowSide = if (sin(dFace) >= 0f) 1f else -1f
    private val shadowCot = if (cos(dFace) <= 0f) 99f else cos(dFace) / max(abs(sin(dFace)), 1e-3f)
    /** The glare around the Sun, and its colour. */
    private val glare = N.SUN_GLOW * smooth01(((sunEl + 4.0) / 5.0).toFloat())
    private val glowCol = lerp(c3(N.SUN_LOW), c3(N.SUN_HIGH), smooth01((sunEl / N.SUN_LOW_EL).toFloat()))
    private val sunShines = scene.live && scene.sunUp(scene.dotTime) && scene.dotTime.isBefore(day.behindCliffs)

    /** The Sun's light smeared down the water: strongest with a low Sun in view, lingering through twilight. */
    private val streak = N.WATER_GLOW * smooth01(((sunEl + 7.0) / 6.0).toFloat()) * (1f - 0.6f * smooth01(((sunEl - 12.0) / 20.0).toFloat())) *
        (if (sunShines) 1f else 0.55f) * west
    private val streakCol = lerp(sk.warm, glowCol, smooth01((sunEl / 6.0).toFloat()))
    private val evergreenC = c3(N.EVERGREEN_COLOR)
    private val greenC = lerp(c3(N.SPRING_GREEN), c3(N.SUMMER_GREEN), season.greenDepth)
    private val greenDark = greenC * 0.84f
    private val greenLight = lerp(greenC, c3(N.SPRING_GREEN), 0.2f)
    private val tipC = c3(PalisadesTokens.SeasonColors.SPRING_TIP_GREEN)
    private val pinkC = c3(PalisadesTokens.SeasonColors.BLOSSOM_PINK)
    private val iceAmount = if (look.seasonal) season.ice else 0f
    private val fallC = PalisadesTokens.SeasonColors.FALL.map { c3(it).v }.toLongArray()
    private val snowC = c3(N.SNOW) * N.SNOW_GAIN
    private val rockC = c3(N.ROCK)
    private val rustC = c3(N.ROCK_RUST)
    private val paleRockC = c3(N.ROCK_PALE)
    private val groundC = c3(N.GROUND)
    private val bareC = c3(N.BARE)
    private val trunkC = c3(N.TRUNK)

    // One entry per pixel column, for the sky and the water.
    private val azP = DoubleArray(w)
    private val warmAz = FloatArray(w)
    private val shadow = FloatArray(w)      // how far across the river the cliffs' shadow reaches (0..1 from the far shore)
    private val hazeC = LongArray(w)

    // The land is worked out on a finer grid: ss x ss samples to a pixel.
    private val ss = N.SUPERSAMPLE
    private val ws = w * ss
    private val sub = px * ss                   // samples per epx
    private val degS = sy * sub                 // sample rows per degree
    private val ywS = yw * sub                  // the waterline, in sample rows from the top
    private val landRows = ceil(ywS - 0.5f).toInt().coerceIn(0, h * ss)   // the rows whose middle is above the water

    // One entry per sample column: where it looks, and what stands there. Heights are metres above the river.
    private val mdeg = FloatArray(ws)       // metres per degree at the cliffs
    private val um = FloatArray(ws)         // metres along the skyline
    private val fU = FloatArray(ws)         // metres per sample, across
    private val fV = FloatArray(ws)         // metres per sample, up
    private val ridge = FloatArray(ws)      // the terrain's top, degrees
    private val topDeg = FloatArray(ws)     // the same with the rim's small notches
    private val hR = FloatArray(ws)         // the terrain's top
    private val talus = FloatArray(ws)      // the top of the wooded slope; rock above it
    private val cliffTop = FloatArray(ws)   // the top of the rock; a lip of soil or snow above it
    private val rocky = FloatArray(ws)
    private val butt = FloatArray(ws)       // buttress (1) or gully (0)
    private val bturn = FloatArray(ws)      // how far a buttress's flank turns the face here, radians
    private val backH = FloatArray(ws)      // how much of the woods behind the rim shows above it
    private val canM = FloatArray(ws)       // mockups only: the measured trees above the skyline, metres (-1: none)
    private val fallX = FloatArray(ws) { 99f } // GFX-08: degrees from the 2012 rock fall's centre (99: none)
    private val fanA = FloatArray(ws)       // ...whether the column crosses its boulder fan at all (0..1)
    private val faceA = FloatArray(ws)      // ...and its scar on the rock face (0..1)
    private val snowA = FloatArray(ws)
    private val hazeA = FloatArray(ws)
    private val scat = FloatArray(ws)
    private val rim = FloatArray(ws)
    private val lxA = FloatArray(ws)        // the Sun's direction as this column sees it: to the right...
    private val lzA = FloatArray(ws)        // ...and toward the viewer (negative with the Sun behind the cliffs)
    private val shA = FloatArray(if (shades != null) ws * Shade.ROWS else 0)   // LIT-01: the angle the Sun must clear, up the column

    private fun buttress(u: Float) = 0.6f * vnoise(u / N.BUTTRESS_M, 61) + 0.4f * vnoise(u / (N.BUTTRESS_M * 0.4f), 62)

    init {
        val hz = scene.horizon
        val along = Along(hz)
        val s = season
        val tanSun = tan(Math.toRadians(sunEl.coerceAtLeast(0.2)))
        for (i in 0 until w) {
            val a = view.az((i + 0.5f) / px)
            azP[i] = a
            val dSun = abs(a - sunAz).toFloat()
            warmAz[i] = exp(-(dSun / warmReach) * (dSun / warmReach))
            shadow[i] = if (sunEl <= 0.2) 1f else west * (tan(Math.toRadians(hz.angleAt(a))) / tanSun).coerceIn(0.0, 1.0).pow(1.6).toFloat()
        }
        for (i in 0 until w) hazeC[i] = sky(i, 0.5f, (i + 0.5f) / px, view.y(0.5), 1f).v
        for (c in 0 until ws) {
            val a = view.az((c + 0.5f) / sub)
            val dist = along.dist(a)
            val md = (dist * Math.PI / 180.0).toFloat()
            mdeg[c] = md; um[c] = along.u(a); fU[c] = md / (sx * sub); fV[c] = md / degS
            shades?.column(a, sunAz, shA, c * Shade.ROWS)
            val u = um[c]
            val r = hz.angleAt(a).toFloat()
            ridge[c] = r
            val hr = r * md
            hR[c] = hr
            topDeg[c] = if (r < N.LAND_MIN_DEG) r else r + (1.4f * (vnoise(u / 9f, 63) - 0.5f) + 0.8f * (vnoise(u / 3.1f, 64) - 0.5f)) / md

            // Rock shows on the high cliffs, between gullies; the talus slope below it carries the woods, which
            // climb the gullies as cones.
            val p = buttress(u)
            butt[c] = p
            bturn[c] = atan((buttress(u + 3f) - buttress(u - 3f)) / 6f * N.BUTTRESS_DEPTH_M)
            val rk = smooth01((hr - N.ROCK_FROM_M) / (N.ROCK_FULL_M - N.ROCK_FROM_M)) * (1f - N.CLIFF_BREAKS + N.CLIFF_BREAKS * smooth01((p - 0.2f) / 0.3f)) *
                (0.55f + 0.45f * smooth01((vnoise(u / 270f, 22) - 0.15f) / 0.3f))
            rocky[c] = rk
            val gully = (1f - p) * (1f - p)
            val share = (N.SLOPE_SHARE * (0.85f + 0.3f * vnoise(u / 220f, 23)) + 0.3f * gully).coerceAtMost(0.92f)
            talus[c] = if (rk < 0.03f) hr + 50f else hr * (share + (1f - share) * (1f - rk)) + 8f * (vnoise(u / 16f, 65) - 0.5f) + 3f * (vnoise(u / 4.3f, 69) - 0.5f)
            cliffTop[c] = hr - (0.8f + 3f * vnoise(u / 7f, 66))
            if (drawRockFall) {
                fun window(lo: Double, hi: Double, edge: Double) =
                    (smooth01(((a - lo) / edge).toFloat()) * smooth01(((hi - a) / edge).toFloat()))
                fallX[c] = (a - FALL_AZ).toFloat()
                // Gates only: the shapes themselves are worked out in metres by scar() and fan().
                fanA[c] = if (abs(fallX[c] * md) < CONE_TOE_M + 24f) 1f else 0f
                faceA[c] = if (abs(fallX[c] * md) < SCAR_HALF_M + 8f) 1f else 0f
            }
            val cn = mockCanopy?.angleAt(a)?.toFloat()
            canM[c] = if (cn != null) cn * md else -1f
            backH[c] = if (cn != null) max(cn * md, 1f) * (0.9f + 0.2f * vnoise(u / 6f, 68))
                else N.TREE_M * (0.22f + 0.38f * vnoise(u / 22f, 67) + 0.18f * vnoise(u / 6f, 68))
            snowA[c] = if (s.snow > 0.01f) s.snow * (0.75f + 0.25f * vnoise(u / 150f, 11)) else 0f

            // The air in between: more of it the farther the cliffs, lit warm toward the Sun.
            val dSun = abs(a - sunAz).toFloat()
            hazeA[c] = N.HAZE_MIN + (N.HAZE_MAX - N.HAZE_MIN) * ((dist - N.HAZE_NEAR_M) / (N.HAZE_FAR_M - N.HAZE_NEAR_M)).toFloat().coerceIn(0f, 1f)
            scat[c] = N.SCATTER * west * smooth01(((sunEl + 2.0) / 6.0).toFloat()) * exp(-dSun / N.SCATTER_REACH_DEG)
            rim[c] = N.RIM * west * smooth01(((sunEl + 1.0) / 4.0).toFloat()) * exp(-dSun / N.RIM_REACH_DEG)
            val rel = Math.toRadians(sunAz - a)
            lxA[c] = cosEl * sin(rel).toFloat(); lzA[c] = -cosEl * cos(rel).toFloat()
        }
    }

    // ------------------------------------------------------------------ the sky

    /**
     * The sky's colour looking along pixel column [i] at [el] degrees up; ([xe], [ye]) is that point on the
     * tile, and [glareK] is how much of the Sun's glare to add (none for the water's mirror image, which gets its own).
     */
    private fun sky(i: Int, el: Float, xe: Float, ye: Float, glareK: Float): C3 {
        if (mockKeySky) return c3(1f, 0f, 1f)
        val e = max(el, 0f)
        var c = lerp(lerp(sk.mid, sk.hor, exp(-e / N.SKY_HORIZON_DEG)), sk.top, smooth01(e / N.SKY_TOP_DEG))
        if (e > N.SKY_TOP_DEG) c = c * (1f - 0.1f * smooth01((e - N.SKY_TOP_DEG) / 40f))
        // Toward the Sun the low sky is warm; higher up the warmth pales out to a light yellow.
        val wk = sk.warmth * (N.WARM_ALL + (1f - N.WARM_ALL) * warmAz[i]) * exp(-e / warmH) * N.WARM_GAIN
        if (wk > 0.003f) c = lerp(c, lerp(sk.warm, paleC, warmPale * smooth01(e / N.WARM_PALE_DEG)), min(wk, 1f))
        // The glare around the Sun.
        if (glare * glareK > 0.003f) {
            val dx = (xe - sunX) / tile.w; val dy = (ye - sunY) / tile.w
            val q = sqrt(dx * dx + dy * dy) / N.SUN_GLOW_W
            val g = glare * glareK * (0.55f * exp(-3f * q) + 0.45f * exp(-11f * q))
            if (g > 0.003f) c = screen(c, glowCol, g)
        }
        // At night, the city's glow down the river.
        if (night > 0.01f) {
            val da = ((azP[i] - N.CITY_GLOW_AZ) / N.CITY_GLOW_REACH_DEG).toFloat()
            c = screen(c, c3(N.CITY_GLOW), night * N.CITY_GLOW_ALPHA * exp(-da * da) * exp(-e / N.CITY_GLOW_HEIGHT_DEG))
        }
        return c
    }

    /**
     * SKY-01 (Chris, 22 Dec): the real stars ([starCatalog]) where they stand at [TileScene.dotTime], screened over the
     * sky in [r], [g], [b]. They come out one by one as the sky darkens (the faintest showing follows the Sun's depth),
     * dim near the horizon, and set behind the cliffs (the land is drawn over the sky). In a glide's picture each star
     * trails back to where it stood at the picture before ([TileScene.trailFrom]), so the sky is seen to turn.
     */
    private fun drawStars(r: FloatArray, g: FloatArray, b: FloatArray) {
        val cat = starCatalog
        if (cat.isEmpty() || !scene.live) return
        val st = PalisadesTokens.Stars
        val limit = faintestShowing(sunEl)
        if (limit < -1.5f) return
        val to = scene.dotTime
        val from = scene.trailFrom?.takeIf { it.isBefore(to) }
        // Samples along the trail: enough that the fastest star (15 degrees an hour on the sky) moves TRAIL_STEP_PX between them.
        val hours = if (from == null) 0.0 else (to.toEpochMilli() - from.toEpochMilli()) / 3_600_000.0
        val movePx = hours * 15.0 * max(sx, sy) * px
        val k = if (from == null) 1 else ceil(movePx / st.TRAIL_STEP_PX).toInt().coerceIn(1, st.TRAIL_SAMPLES_MAX)
        val showing = cat.filter { it.mag <= limit + st.FADE_MAG }
        // Only the stars that come near the picture during the trail: looked at every 20 minutes, with room for the
        // 5 degrees the sky turns between looks.
        val checks = if (from == null) listOf(to) else {
            val n = ceil(hours * 3.0).toInt().coerceAtLeast(1)
            (0..n).map { Instant.ofEpochMilli(from.toEpochMilli() + (to.toEpochMilli() - from.toEpochMilli()) * it / n) }
        }
        val margin = if (from == null) 1.0 else 6.0
        val azLo = view.az(0f) - margin; val azHi = view.az(tile.w.toFloat()) + margin
        val elHi = (yw / sy) + margin
        val frames = checks.map { Stars.frame(it) }
        val stars = showing.filter { s -> frames.any { f -> Stars.position(s, f).let { it.azimuth in azLo..azHi && it.elevation in -margin..elHi } } }
        if (stars.isEmpty()) return
        for (q in 0 until k) {
            val head = q == k - 1
            val t = if (k == 1) to else Instant.ofEpochMilli(from!!.toEpochMilli() + (to.toEpochMilli() - from.toEpochMilli()) * q / (k - 1))
            val frame = Stars.frame(t)
            // Along the trail: from a faint tail to the full head, each sample thinned so their overlap adds up to about one.
            val along = if (k == 1) 1f else q / (k - 1f)
            val weight = if (head) 1f else (st.TRAIL_TAIL + (1f - st.TRAIL_TAIL) * along * along) * st.TRAIL_DENSITY
            for (s in stars) {
                val p = Stars.position(s, frame)
                if (p.elevation < -1.0) continue
                val x = view.x(p.azimuth) * px; val y = view.y(p.elevation) * px
                if (x < -4f || x > w + 4f || y < -4f || y > h + 4f) continue
                val fade = smooth01((limit + st.FADE_MAG - s.mag) / st.FADE_MAG)
                val bright = smooth01((st.MAG_LIMIT - s.mag) / st.MAG_LIMIT)
                val a = (st.BRIGHT_FAINT + (st.BRIGHT_MAX - st.BRIGHT_FAINT) * bright) * fade *
                    (1f - exp(-max(p.elevation.toFloat(), 0f) / st.EXTINCTION_DEG)) * weight
                if (a < 0.01f) continue
                val size = st.SIZE_FAINT_PX + (st.SIZE_BRIGHT_PX - st.SIZE_FAINT_PX) * bright
                // Blue-white to orange by the star's colour index.
                val warm = smooth01((s.bv + 0.2f) / 1.8f)
                val cr = 0.8f + 0.2f * warm; val cg = 0.88f + 0.04f * (1f - abs(warm - 0.5f) * 2f); val cb = 1f - 0.35f * warm
                val rad = ceil(size * 2.5f).toInt()
                val x0 = floor(x).toInt(); val y0 = floor(y).toInt()
                for (yy in y0 - rad..y0 + rad) {
                    if (yy < 0 || yy >= h) continue
                    for (xx in x0 - rad..x0 + rad) {
                        if (xx < 0 || xx >= w) continue
                        val dx = xx + 0.5f - x; val dy = yy + 0.5f - y
                        val f = a * exp(-(dx * dx + dy * dy) / (size * size))
                        if (f < 0.004f) continue
                        val n = yy * w + xx
                        // Screen: brightens toward white without ever passing it.
                        r[n] = 1f - (1f - r[n]) * (1f - f * cr)
                        g[n] = 1f - (1f - g[n]) * (1f - f * cg)
                        b[n] = 1f - (1f - b[n]) * (1f - f * cb)
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ the land

    // The land's samples: colour (already multiplied by cover) and cover, from sample row [rTop] down to the water.
    private var rTop = 0
    private var nR = 0
    private var bR = FloatArray(0)
    private var bG = FloatArray(0)
    private var bB = FloatArray(0)
    private var bA = FloatArray(0)
    private var built = false

    /** A surface's colour in this light: [amb] of the sky's light and [sun] of the Sun's. */
    private fun lit(alb: C3, amb: Float, sun: Float): C3 = c3(alb.r * (aR * amb + dR * sun), alb.g * (aG * amb + dG * sun), alb.b * (aB * amb + dB * sun))

    /** How far the rock stands out at [x] metres along and [v] up, 0..1: big buttress ribs carrying finer and finer ones, down to what a sample [f] metres wide can show. */
    private fun relief(x: Float, v: Float, f: Float): Float {
        val t1 = abs(2f * vn(x / 46f, v / 260f, 211) - 1f); val t2 = abs(2f * vn(x / 15f + 7.3f, v / 70f, 212) - 1f)
        var r = 0.4f * sqrt(t1) + 0.3f * sqrt(t2)
        var cl = 0.5f * (1f - smooth01(t1 / 0.3f)) + 0.4f * (1f - smooth01(t2 / 0.42f))
        val k3 = smooth01((5.5f / f - 2f) / 3f); val k4 = smooth01((2.1f / f - 2f) / 3f)
        if (k3 > 0f) {
            val t3 = abs(2f * vn(x / 5.5f + 3.1f, v / 38f, 213) - 1f)
            r += 0.19f * mix01(0.6f, sqrt(t3), k3); cl += 0.3f * k3 * (1f - smooth01(t3 / 0.5f))
        } else r += 0.19f * 0.6f
        if (k4 > 0f) {
            val t4 = abs(2f * vn(x / 2.1f + 1.7f, v / 20f, 214) - 1f)
            r += 0.11f * mix01(0.6f, sqrt(t4), k4); cl += 0.2f * k4 * (1f - smooth01(t4 / 0.5f))
        } else r += 0.11f * 0.6f
        cleft = min(cl, 1f)
        return r
    }
    /** Set by [relief]: how deep in a cleft between ribs the place is, 0..1. */
    private var cleft = 0f

    /** The height of ledge [k] (0 the lowest of three) at [u] metres along column [c]; [gate] is then how plainly it shows there (0: no ledge). */
    private fun ledge(k: Int, c: Int, u: Float): Float {
        gate = smooth01((vnoise(u / 40f + k * 9.1f, 246 + k) - N.LEDGE_GATE) / 0.1f) * smooth01((vnoise(u / 7f, 249 + k) - 0.28f) / 0.15f)
        return hR[c] * (0.52f + 0.15f * k + 0.05f * (vnoise(u / 160f, 240 + k) - 0.5f)) + 2.4f * (hash01(floor(u / 24f + k * 3.3f).toInt(), 243 + k) - 0.5f) + 1.2f * (vnoise(u / 5f, 255 + k) - 0.5f)
    }
    private var gate = 0f

    /** Open scree under the cliffs, in fans down the slope: 0..1 at [v] metres up column [c]. */
    private fun scree(c: Int, u: Float, v: Float): Float {
        if (rocky[c] < 0.05f) return 0f
        val rel = v / max(talus[c], 1f)
        return N.SCREE * rocky[c] * smooth01((fbm2(u / 26f, v / 75f, 261) + 0.02f) / 0.22f) * smooth01((rel - 0.32f) / 0.38f)
    }

    /**
     * LIT-01: how much of the Sun reaches [v] metres up column [c] past the hills behind the viewer, 0..1. Below
     * the skyline by the share of its height (Shade.REL); above it, toward the rim's trees.
     */
    private fun sunHere(c: Int, v: Float): Float {
        if (shades == null) return 1f
        if (shadeOverride >= 0f) return shadeOverride
        return smooth01(((sunEl - shadeAngle(c, v)) / PalisadesTokens.Shade.EDGE_DEG + 0.5).toFloat())
    }

    /** LIT-01: the Sun elevation at which [v] metres up column [c] comes into sunlight (needs [shades]). */
    private fun shadeAngle(c: Int, v: Float): Float {
        val top = hR[c]; val o = c * Shade.ROWS
        val ang = if (v >= top) {
            val t = ((v - top) / PalisadesTokens.Shade.TREE_M).coerceIn(0f, 1f)
            shA[o + 10] + (shA[o + 11] - shA[o + 10]) * t
        } else {
            val rel = v / max(top, 1f); val rs = Shade.REL
            var k = 0
            while (k < 9 && rel > rs[k + 1]) k++
            val t = ((rel - rs[k]) / (rs[k + 1] - rs[k])).coerceIn(0f, 1f)
            shA[o + k] + (shA[o + k + 1] - shA[o + k]) * t
        }
        return ang
    }

    /**
     * LIT-01, for a glide: for each pixel of [frontImage], the Sun elevation at which the land there (or, in the
     * river, the land it mirrors) comes into sunlight. Null without the shade table or with the Sun high.
     */
    fun shadeAngles(): FloatArray? {
        if (shades == null) return null
        val out = FloatArray(w * h)
        for (j in 0 until h) {
            val y = (j + 0.5f) / px
            val e = if (y < yw) (yw - y) / sy else (y - yw) / (sy * N.REFLECT_LEN)
            for (i in 0 until w) {
                val c = min(i * ss + ss / 2, ws - 1)
                out[j * w + i] = shadeAngle(c, e * mdeg[c])
            }
        }
        return out
    }

    /** The rock face at [v] metres up column [c]. */
    private fun rock(c: Int, v: Float): C3 {
        val u = um[c]; val f = fU[c]; val fy = fV[c]; val sn = snowA[c]
        val foot = talus[c]; val topV = cliffTop[c]
        val rel = ((v - foot) / max(topV - foot, 1f)).coerceIn(0f, 1f)
        // The ribs wander a little as they climb.
        val x = u + N.RIB_WANDER_M * (pn(u / 31f, v / 48f, 201) + 0.35f * pn(u / 9f, v / 17f, 202))
        val d = max(0.9f, f)
        val r0 = relief(x, v, f)
        val cl = cleft
        // The 2012 rock fall's scar is set back into the face, column by column.
        val xm = if (faceA[c] > 0f) fallX[c] * mdeg[c] else 0f
        val back = if (faceA[c] > 0f) scarBack(c, xm, v) else 0f
        val fresh = if (faceA[c] > 0f) scarIn else 0f
        val backSlope = if (faceA[c] > 0f) (scarBack(c, xm - d, v) - scarBack(c, xm + d, v)) / (2f * d) else 0f
        val slope = (relief(x + d, v, f) - relief(x - d, v, f)) / (2f * d) * N.RIB_DEPTH_M + backSlope
        val turn = bturn[c] + atan(slope) * 0.85f
        var sun = 0f
        if (direct > 0f) {
            sun = max(0f, 0.985f * cosEl * cos(dFace - turn) + 0.17f * sinEl)
            if (sun > 0f && shadowCot < 5f) {
                var sh = 0f
                for (k in 0 until 4) {
                    val s = SHADOW_TAPS[k]
                    var occ = (relief(x - shadowSide * s, v, f) - r0) * N.RIB_DEPTH_M - s * shadowCot
                    if (back > 0f) occ += back - scarBack(c, xm - shadowSide * s, v)
                    if (occ > 0f) sh = max(sh, smooth01(occ / 0.9f))
                }
                sun *= 1f - 0.9f * sh
            }
            // Little sunlight reaches into the clefts, less the more it rakes across the face.
            sun *= (1f - (0.45f + 0.45f * abs(sin(dFace))) * cl) * direct
        }
        val shd = sunHere(c, v)
        sun *= shd
        // In the clefts and the gullies less of the sky's light arrives; deep in the scar too.
        var amb = (1f - N.ROCK_SHADE * cl) * (0.86f + 0.14f * butt[c]) * (0.9f + 0.16f * r0) * (1f - 0.06f * back)

        // The rock's own colour: grey-brown diabase weathering to rust, dark seep stains, pale fresh scars.
        val weather = fbm(u / 60f, v / 45f, 221)
        var alb = lerp(rockC, rustC, N.RUST * smooth01((weather + 0.08f) / 0.5f))
        val k3 = smooth01((3.3f / f - 2f) / 3f)
        var tone = 1f + 0.12f * k3 * pn(x / 3.3f, v / 55f, 223) + 0.1f * pn(x / 9f, v / 120f, 224) + 0.06f * pn(u / 23f, v / 6.5f, 225) + N.ROCK_TOP_LIGHT * (rel - 0.6f)
        // Darker where the face has weathered longest, and where water seeps down it.
        tone *= 1f - 0.22f * smooth01((fbm2(u / 90f, v / 60f, 229) + 0.05f) / 0.4f)
        val stain = smooth01((pn(x / 6.5f, v / 85f, 226) - 0.1f) / 0.35f) * (0.6f + 0.4f * pn(u / 40f, v / 30f, 227))
        tone *= 1f - N.ROCK_STAIN * max(stain, 0f)
        val scar = smooth01((fbm2(u / 22f, v / 36f, 228) - 0.38f) / 0.2f)
        if (scar > 0f) alb = lerp(alb, paleRockC, 0.4f * scar)
        // The 2012 rock fall: where the columns broke away the rock is fresh, each column its own pale shade (buff,
        // grey, iron-orange), crossed by the joints it split along, with stains just starting down from them.
        if (fresh > 0f) {
            val b = scarBlock
            val t = SCAR_TONES[(hash01(b, 271) * SCAR_TONES.size).toInt().coerceIn(0, SCAR_TONES.size - 1)]
            val joint = abs(((v + 7f * hash01(b, 272)) / (3.2f + 2.4f * hash01(b, 273))) % 1f - 0.5f)
            val crack = 1f - 0.4f * (1f - smooth01(joint / 0.07f)) * smooth01(2f / max(fy, 0.3f) - 1f)
            val streak = 1f - 0.12f * smooth01((pn(xm / 1.3f, v / 18f, 274) - 0.15f) / 0.3f)
            alb = lerp(alb, c3(t[0], t[1], t[2]) * (1.1f + 0.07f * pn(xm / 2.5f, v / 6f, 275)) * crack * streak, 0.92f * fresh)
            tone += (1f - tone) * 0.75f * fresh
        }
        alb = alb * tone

        // Ledges where the columns step: brush on them, or snow; shade under them.
        var on = 0f; var under = 0f
        for (k in 0 until 3) {
            val lev = ledge(k, c, u)
            val below = lev - v
            if (gate <= 0f || below < -fy || below > 7f || fresh > 0.5f) continue
            val th = N.LEDGE_M * (0.35f + 1.3f * vnoise(u / 3.1f, 252 + k))
            val o = (min(v + fy * 0.5f, lev) - max(v - fy * 0.5f, lev - th)) / fy
            if (o > 0f) on = max(on, gate * min(o, 1f) * (0.45f + 0.55f * vnoise(u / 1.9f, 258 + k)))
            if (below > th * 0.5f) under = max(under, gate * (1f - (below - th * 0.5f) / 6.5f))
        }
        amb *= 1f - 0.3f * under
        sun *= 1f - 0.45f * under * smooth01(sinEl * 4f)
        if (sn > 0f) {
            // Snow lodges in the clefts and on every small step.
            val dust = sn * N.SNOW_ON_ROCK * smooth01((fbm2(u / 9f, v / 4f, 231) + 0.25f - 0.5f * r0) / 0.3f)
            if (dust > 0f) alb = lerp(alb, snowC, dust)
        }
        var c = lit(alb, amb, sun)
        if (on > 0f) {
            val brush = if (sn > 0.3f) snowC else lerp(lerp(bareC, greenDark, season.canopy), groundC, 0.3f) * 0.85f
            c = lerp(c, lit(brush, 1.1f, (0.25f + 0.75f * sinEl) * direct * shd * (if (sun > 0f) 1f else 0.3f)), on * N.LEDGE_ALPHA)
        }
        // The lip of soil on top of the rock. No snow on it: lit by the Sun, a snowy lip read as a white
        // dotted line along the whole cliff top (Chris, 13 Dec).
        if (v > topV) {
            val lip = lerp(groundC * 0.75f, greenDark * 0.8f, season.canopy * 0.6f)
            c = lerp(c, lit(lip, 1.1f, (0.3f + 0.7f * sinEl) * direct * shd), smooth01((v - topV) / max(fy, 0.6f)) * (0.3f + 0.7f * smooth01((vnoise(u / 11f, 70) - 0.2f) / 0.3f)))
        }
        return c
    }

    /** The slope's ground under the trees at [v] metres up column [c]: leaf litter or snow, scree, the shore. */
    private fun ground(c: Int, v: Float): C3 {
        val u = um[c]; val sn = snowA[c]
        var alb = groundC * (1f + 0.14f * fbm2(u / 26f, v / 14f, 251) + 0.07f * pn(u / 5f, v / 4f, 254))
        if (season.canopy > 0.05f) alb = lerp(alb, greenDark * 0.7f, 0.55f * season.canopy)
        val sc = scree(c, u, v)
        if (sc > 0f) alb = lerp(alb, rockC * (1.1f + 0.2f * pn(u / 3.2f, v / 2.4f, 256)), sc)
        // The 2012 rock fall's cone of broken rock: no trees, pale and blocky, small fragments near the cliff and big
        // boulders that ran farther at its toe, grooved by the chutes the rocks ran down, lit on its sunward flank.
        val fan = fan(c, v)
        var boulder = 1f
        if (fan > 0f) {
            val xm = fallX[c] * mdeg[c]
            val down = (1f - v / max(talus[c], 1f)).coerceIn(0f, 1f)
            val bs = 0.9f + 2.6f * down
            boulder = smooth01(0.5f + 1.5f * pn(xm / bs, v / (bs * 0.8f), 263))
            val ray = xm / (talus[c] - v + 12f)
            val chute = 1f - 0.22f * smooth01((vnoise(ray * 9f, 267) - 0.55f) / 0.25f) + 0.1f * smooth01((vnoise(ray * 23f, 268) - 0.6f) / 0.3f)
            val lat = (xm / fanHalf).coerceIn(-1f, 1f)
            val flank = 1f + 0.2f * lat * lxSlope + 0.08f * (1f - lat * lat)
            val tone = SCAR_TONES[(hash01(floor(xm / bs).toInt() * 31 + floor(v / bs).toInt(), 269) * SCAR_TONES.size).toInt().coerceIn(0, SCAR_TONES.size - 1)]
            val rockMix = lerp(c3(tone[0], tone[1], tone[2]), rockC, 0.15f + 0.2f * down) * 1.1f
            alb = lerp(alb, rockMix * (0.86f + 0.26f * boulder) * chute * flank, fan)
        }
        // Snow lies whole on open boulders; under the trees less of it shows.
        // Snow lies on the boulders' tops; the gaps between them stay dark.
        if (sn > 0f) alb = lerp(alb, snowC, sn * N.SNOW_ON_SLOPE * (1f - 0.3f * sc * (0.5f + 0.5f * pn(u / 2.6f, v / 2f, 257))) * (1f - 0.45f * fan * (1f - boulder)))
        if (fan > 0f && sn > 0f) alb = alb * (1f - 0.35f * sn * fan * (1f - boulder))
        if (v < N.SHORE_M) {
            val k = 1f - v / N.SHORE_M
            alb = lerp(alb, lerp(c3(N.SHORE), snowC, sn * 0.75f) * (1f + 0.22f * pn(u / 3f, v / 1.2f, 262)), 0.8f * smooth01(k * 1.6f))
            if (v < 0.9f) alb = alb * (0.6f + 0.4f * v / 0.9f)
        }
        // The slope's swells and hollows catch more or less of the light; under the trees it is dappled.
        val swell = pn(u / 45f, v / 30f, 258)
        val sun = (slopeLit * (1f + 0.5f * swell)).coerceIn(0f, 1f) * sunHere(c, v) * (0.7f + 0.3f * smooth01(0.5f + 1.3f * pn(u / 3.6f - v / 7f * lxSlope, v / 8f, 259)))
        val amb = (1f + 0.1f * swell) * (1f - 0.22f * season.canopy)
        return lit(alb, amb, sun * (1f - 0.3f * (1f - max(sc, fan))))
    }

    /**
     * How much of the 2012 rock fall's boulder cone is at [v] metres up column [c] (0..1). A cone from
     * the foot of the scar, spreading down the slope in lobes where the rocks ran farther, with a few islands of
     * trees that stood. Sets [fanHalf], its half-width there.
     */
    private fun fan(c: Int, v: Float): Float {
        if (fanA[c] <= 0f) return 0f
        val xm = fallX[c] * mdeg[c]
        val top = talus[c]
        val down = ((top - v) / max(top, 1f)).coerceIn(0f, 1f)
        val side = if (xm < 0f) 0f else 13.7f
        val lobe = 7f * (vnoise(v / 16f + side, 264) - 0.5f) + 3f * (vnoise(v / 5f + side, 276) - 0.5f)
        fanHalf = CONE_TOP_M + (CONE_TOE_M - CONE_TOP_M) * down.pow(0.75f) + lobe * (0.3f + 0.7f * down)
        val toe = 7f + 6f * vnoise(xm / 9f, 265)
        val island = smooth01((vn(xm / 7f, v / 7f, 277) - 0.78f) / 0.08f) * smooth01(down * 3f - 0.6f)
        return smooth01((fanHalf - abs(xm)) / 2.2f) * smooth01((v - toe) / 3f) * smooth01((top + 3f - v) / 3f) * (1f - island)
    }
    private var fanHalf = 1f

    /**
     * How far the 2012 rock fall's scar is set back into the face at [xm] metres across it and [v] up column [c]
     * (0 outside it). Each column broke at its own height, so the scar's top is stepped and its centre reaches nearly
     * to the cliff top; its sides wander; a column or two still stands inside. Sets [scarIn] (0..1) and [scarBlock].
     */
    private fun scarBack(c: Int, xm: Float, v: Float): Float {
        val b = floor(xm / COLUMN_M + 0.37f).toInt()
        scarBlock = b
        // Its outline: widest at the foot, where it meets the cone, narrowing up the face, wandering, bitten into where
        // side columns broke off lower down.
        val rel = ((v - talus[c]) / max(cliffTop[c] - talus[c], 1f)).coerceIn(0f, 1f)
        val sideSeed = if (xm < 0f) 0f else 7.7f
        val half = SCAR_HALF_M * (0.95f - 0.35f * rel) + 9f * (vnoise(v / 26f + sideSeed, 278) - 0.5f) + 4f * (vnoise(v / 8f + sideSeed, 279) - 0.5f)
        val reach = cliffTop[c] - 1.5f - 22f * (abs(xm) / SCAR_HALF_M).pow(1.8f) - 10f * hash01(b, 280)
        val standing = hash01(b, 281) < 0.14f && abs(xm) < half - 6f
        scarIn = if (standing) 0f else smooth01((half - abs(xm)) / 0.8f) * smooth01((reach - v) / 0.8f) * smooth01((v - talus[c] + 6f) / 4f)
        return scarIn * (0.6f + 1.6f * hash01(b, 282))
    }
    private var scarIn = 0f
    private var scarBlock = 0
    private val lxSlope = sin(dFace)

    // What [woods] found: a colour and how much of the sample it covers.
    private var oR = 0f
    private var oG = 0f
    private var oB = 0f
    private var oA = 0f

    /** The woods behind the rim, seen above it: [dv] metres above the rim in column [c], [bh] the height that shows. */
    private fun woods(c: Int, dv: Float, bh: Float) {
        val u = um[c]; val sn = snowA[c]; val fy = fV[c]
        val up = (dv / bh).coerceIn(0f, 1f)
        val leaf = smooth01((season.canopy * 1.15f - 0.75f * vnoise(u / N.PATCH_M, 3) - 0.07f) / 0.25f)
        val top = ((bh - dv) / max(fy, 0.5f) + 0.5f).coerceIn(0f, 1f)
        // Bare: many rows of trunks and twigs, thinning toward the treetops. In leaf: a closed canopy.
        val grain = vn(u / 1.7f, dv / 11f, 293)
        val aBare = N.BACK_WOODS * (1f - 0.85f * up * up) * (0.6f + 0.8f * grain) * top
        val a = (aBare + (top - aBare) * leaf).coerceIn(0f, 1f)
        val turned = smooth01(season.fallColor * 1.5f - 0.5f * vnoise(u / N.PATCH_M, 5))
        var fol = lerp(greenDark, greenLight, vn(u / 6f, dv / 9f, 294))
        if (turned > 0.01f) fol = lerp(fol, C3(fallC[min((vn(u / 7f, dv / 12f, 295) * 1.3f * fallC.size).toInt(), fallC.size - 1)]) * 0.9f, turned)
        var twig = bareC * (0.8f + 0.25f * grain)
        if (season.tips > 0.01f) twig = lerp(twig, tipC, season.tips * 0.35f * up)
        if (sn > 0f) twig = lerp(twig, snowC, sn * N.SNOW_ON_TREES * 0.7f)
        val alb = lerp(twig, fol, leaf)
        val c3v = lit(alb, 0.8f + 0.2f * up, direct * sunHere(c, hR[c] + dv) * (0.25f + 0.45f * up) * (0.5f + 0.5f * smooth01(lzA[c] * 2f + 0.5f)))
        oR = c3v.r; oG = c3v.g; oB = c3v.b; oA = a
        // Against the Sun the treetops glow.
        if (rim[c] > 0.01f) {
            val g = rim[c] * up * up * 0.8f
            oR = 1f - (1f - min(oR, 1f)) * (1f - min(glowCol.r * g, 1f)); oG = 1f - (1f - min(oG, 1f)) * (1f - min(glowCol.g * g, 1f)); oB = 1f - (1f - min(oB, 1f)) * (1f - min(glowCol.b * g, 1f))
        }
    }

    /** Fills the land's samples: the ground and the rock, then the trees from the farthest to the nearest, then the air in between. */
    private fun build() {
        if (built) return
        built = true
        var topE = 0f
        for (c in 0 until ws) if (ridge[c] >= N.LAND_MIN_DEG) topE = max(topE, topDeg[c] + max(N.TREE_MAX_M, canM[c] * 1.3f) / mdeg[c])
        rTop = (floor(ywS - topE * degS).toInt() - 2).coerceIn(0, landRows)
        nR = landRows - rTop
        val n = ws * nR
        bR = FloatArray(n); bG = FloatArray(n); bB = FloatArray(n); bA = FloatArray(n)
        if (n == 0) return

        for (c in 0 until ws) {
            if (ridge[c] < N.LAND_MIN_DEG) continue
            val md = mdeg[c]; val te = topDeg[c]; val bh = backH[c]; val hr = te * md
            val first = max(rTop, floor(ywS - (te + bh / md) * degS - 1f).toInt())
            val foot = talus[c]
            for (r in first until landRows) {
                val e = (ywS - r - 0.5f) / degS
                val v = e * md
                val cover = ((te - e) * degS + 0.5f).coerceIn(0f, 1f)
                var pr = 0f; var pg = 0f; var pb = 0f; var pa = 0f
                if (cover < 1f && v > hr - 1f && v < hr + bh) {
                    woods(c, max(v - hr, 0f), bh)
                    pr = oR * oA; pg = oG * oA; pb = oB * oA; pa = oA
                }
                if (cover > 0f) {
                    val k = ((v - foot) / 1.2f + 0.5f).coerceIn(0f, 1f)
                    val col = if (k <= 0f) ground(c, v) else if (k >= 1f) rock(c, v) else lerp(ground(c, v), rock(c, v), k)
                    pr = col.r * cover + pr * (1f - cover); pg = col.g * cover + pg * (1f - cover); pb = col.b * cover + pb * (1f - cover); pa = cover + pa * (1f - cover)
                }
                val idx = (r - rTop) * ws + c
                bR[idx] = pr; bG[idx] = pg; bB[idx] = pb; bA[idx] = pa
            }
        }
        plant()

        // The air between here and there, and the sunlight caught in it.
        val gr = glowCol.r; val gg = glowCol.g; val gb = glowCol.b
        for (c in 0 until ws) {
            if (ridge[c] < N.LAND_MIN_DEG) continue
            val hc = C3(hazeC[c / ss]); val hr = hc.r; val hg = hc.g; val hb = hc.b
            val k0 = hazeA[c]; val sc = scat[c]; val r = ridge[c]
            for (row in 0 until nR) {
                val idx = row * ws + c
                val a = bA[idx]
                if (a <= 0f) continue
                val f = ((ywS - (row + rTop) - 0.5f) / degS / r).coerceIn(0f, 1f)
                val k = min(k0 * (1f + N.HAZE_LOW * (1f - f)), 0.92f)
                var cr = bR[idx] + (hr * a - bR[idx]) * k; var cg = bG[idx] + (hg * a - bG[idx]) * k; var cb = bB[idx] + (hb * a - bB[idx]) * k
                if (sc > 0.004f) {
                    val g = sc * (0.3f + 0.7f * f)
                    cr = a - (a - cr) * (1f - min(gr * g, 1f)); cg = a - (a - cg) * (1f - min(gg * g, 1f)); cb = a - (a - cb) * (1f - min(gb * g, 1f))
                }
                bR[idx] = min(cr, a); bG[idx] = min(cg, a); bB[idx] = min(cb, a)
            }
        }
    }

    /** The sample column (and the place within it) that looks at [u] metres along the skyline. */
    private fun colOf(u: Float): Float {
        if (u <= um[0]) return 0.5f + (u - um[0]) / fU[0]
        if (u >= um[ws - 1]) return ws - 0.5f + (u - um[ws - 1]) / fU[ws - 1]
        var lo = 0; var hi = ws - 1
        while (hi - lo > 1) { val m = (lo + hi) ushr 1; if (um[m] <= u) lo = m else hi = m }
        return lo + 0.5f + (u - um[lo]) / (um[hi] - um[lo])
    }

    /** Stands the trees: along the rim, on the rock's ledges, then down the slope row by row, so the nearer cover the farther. */
    private fun plant() {
        val u0 = um[0] - 14f; val u1 = um[ws - 1] + 14f
        val cwR = N.TREE_CELL_W_M * 0.8f
        for (row in 1 downTo 0) for (ix in floor(u0 / cwR).toInt()..floor(u1 / cwR).toInt()) {
            val u = (ix + 0.1f + 0.8f * h2(ix, row, 301)) * cwR
            val cf = colOf(u); val c = cf.toInt().coerceIn(0, ws - 1)
            if (ridge[c] < N.LAND_MIN_DEG) continue
            tree(cf, c, u, hR[c] - 0.5f - 2.5f * h2(ix, row, 302) - 3f * row, ix * 7919 + row * 13 + 5, RIM)
        }
        var maxFoot = 0f
        for (c in 0 until ws) if (ridge[c] >= N.LAND_MIN_DEG) maxFoot = max(maxFoot, min(talus[c], hR[c]))
        val cwL = N.TREE_CELL_W_M * 1.2f
        for (k in 2 downTo 0) for (ix in floor(u0 / cwL).toInt()..floor(u1 / cwL).toInt()) {
            if (h2(ix, k, 305) > N.LEDGE_TREES) continue
            val u = (ix + 0.1f + 0.8f * h2(ix, k, 303)) * cwL
            val cf = colOf(u); val c = cf.toInt().coerceIn(0, ws - 1)
            if (ridge[c] < N.LAND_MIN_DEG) continue
            val vb = ledge(k, c, u) - 0.4f
            if (gate < 0.6f || vb < talus[c] + 4f || vb > cliffTop[c] - 5f || (faceA[c] > 0f && scarBack(c, fallX[c] * mdeg[c], vb + 1f) > 0f)) continue
            tree(cf, c, u, vb, ix * 7919 + k * 104729 + 3, LEDGE)
        }
        val cw = N.TREE_CELL_W_M; val ch = N.TREE_CELL_H_M
        for (iy in ceil(maxFoot / ch).toInt() downTo 0) for (ix in floor(u0 / cw).toInt()..floor(u1 / cw).toInt()) {
            val u = (ix + 0.1f + 0.8f * h2(ix, iy, 311)) * cw
            val cf = colOf(u); val c = cf.toInt().coerceIn(0, ws - 1)
            if (ridge[c] < N.LAND_MIN_DEG) continue
            val vb = (iy + 0.1f + 0.8f * h2(ix, iy, 312)) * ch
            if (vb > min(talus[c], hR[c]) + 1.5f || vb < N.SHORE_M * 0.7f) continue
            // Clearings, and fewer trees on the open scree.
            val thin = 0.06f + 0.85f * scree(c, u, vb) + 0.3f * smooth01((fbm2(u / 60f, vb / 34f, 314) - 0.3f) / 0.3f)
            if (h2(ix, iy, 313) < thin) continue
            // The 2012 rock fall swept its fan clear of trees.
            // The 2012 rock fall swept its cone clear, and broke many of the trees along its edges.
            if (fanA[c] > 0f) {
                val fv = fan(c, vb)
                val edge = smooth01((fanHalf + 12f - abs(fallX[c] * mdeg[c])) / 10f) * smooth01((vb - 6f) / 6f)
                if (h2(ix, iy, 316) < fv * 1.3f + 0.45f * edge * (1f - fv)) continue
            }
            tree(cf, c, u, vb, ix * 7919 + iy * 104729, SLOPE)
        }
    }

    /** Paints one tree whose foot is at sample column [cf] (in column [c]), [vb] metres up: [where] says on the rim, a ledge or the slope. */
    private fun tree(cf: Float, c: Int, u: Float, vb: Float, key: Int, where: Int) {
        val s = season
        val fx = fU[c]; val fy = fV[c]
        val t1 = h2(key, 1, 321); val t2 = h2(key, 2, 321); val t3 = h2(key, 3, 321); val t4 = h2(key, 4, 321); val t5 = h2(key, 5, 321); val t6 = h2(key, 6, 321)
        var hgt = N.TREE_M + N.TREE_VARY_M * (2f * t1 - 1f)
        if (where == LEDGE) hgt *= 0.5f
        // Along the rim the woods stand taller in some stretches than in others.
        if (where == RIM) hgt *= 0.72f + 0.5f * vnoise(u / 55f, 332)
        // Mockups: the rim's trees as tall as the lidar measured there.
        val measured = where == RIM && canM[c] >= 0f
        if (measured) hgt = canM[c] * (0.82f + 0.3f * t1)
        // Smaller trees under the rock, where the soil is thin.
        if (where == SLOPE && rocky[c] > 0.05f) hgt *= 1f - 0.3f * rocky[c] * smooth01((vb - (talus[c] - 16f)) / 16f)
        hgt = min(hgt, if (measured) max(N.TREE_MAX_M, canM[c] * 1.3f) else N.TREE_MAX_M)
        val sn = snowA[c]
        // Evergreens stand in groups on the slope, and along the cliff's edge.
        val stand = smooth01((fbm2(u / 140f, vb / 70f, 331) - 0.12f) / 0.2f)
        val ever = t4 < N.EVERGREEN_SHARE * (if (where == SLOPE) 0.06f + 2f * stand else 0.9f)
        // Trees on the slope's swells catch more of the Sun than those in its hollows.
        val sunVis = (if (where == RIM) direct else slopeSun * (1f + 0.3f * pn(u / 45f, vb / 30f, 258)).coerceIn(0f, 1.3f)) * sunHere(c, vb + hgt * 0.6f)
        val lx = lxA[c]; val lz = lzA[c]; val ly = sinEl
        val rimK = if (where == RIM) rim[c] else 0f
        val rBase = ywS - 0.5f - vb / fy
        val r0 = max(floor(rBase - hgt / fy - 1f).toInt(), rTop)
        val r1 = min(ceil(rBase).toInt(), landRows - 1)
        if (r1 < r0) return
        val gr = glowCol.r; val gg = glowCol.g; val gb = glowCol.b
        val lean = (t6 - 0.5f) * 0.16f

        if (ever) {
            // A dark spire in tiers, snow on the tiers' tops.
            val hb = hgt * 0.14f
            val rx = hgt * (0.16f + 0.08f * t2)
            val tiers = 4f + 3f * t3
            val alb = evergreenC * (0.85f + 0.3f * t5)
            val x0 = max(floor(cf - rx / fx - 1f).toInt(), 0); val x1 = min(ceil(cf + rx / fx + 1f).toInt(), ws - 1)
            for (r in r0..r1) {
                val dy = (rBase - r) * fy
                if (dy < -fy) continue
                val row = (r - rTop) * ws
                val t = (dy - hb) / (hgt - hb)
                for (cc in x0..x1) {
                    if (where == RIM && r > ywS - 0.5f - topDeg[cc] * degS) continue
                    val dx = (cc + 0.5f - cf) * fx - lean * dy
                    var a: Float; var cr: Float; var cg: Float; var cb: Float
                    if (t < 0f) {
                        val half = N.TRUNK_M * 0.8f
                        val o = min(dx + fx * 0.5f, half) - max(dx - fx * 0.5f, -half)
                        if (o <= 0f) continue
                        a = min(o / fx, 1f) * (if (dy < 0f) max(0f, 1f + dy / fy) else 1f)
                        cr = trunkC.r * (aR * 0.8f); cg = trunkC.g * (aG * 0.8f); cb = trunkC.b * (aB * 0.8f)
                    } else {
                        if (t > 1f) continue
                        val fr = t * tiers - floor(t * tiers)
                        val rw = rx * (1f - t).pow(0.85f) * (1f - 0.42f * fr) + 0.25f
                        a = ((rw - abs(dx)) / fx + 0.5f).coerceIn(0f, 1f) * ((1f - t) * (hgt - hb) / fy + 0.3f).coerceIn(0f, 1f)
                        if (a <= 0f) continue
                        val nx = (dx / rw).coerceIn(-1f, 1f)
                        val nz = sqrt(1f - nx * nx)
                        val sun = max(0f, 0.9f * (nx * lx + nz * lz) + 0.4f * ly) * sunVis
                        val amb = (0.62f + 0.38f * t) * (0.8f + 0.2f * (1f - fr))
                        var ar = alb.r; var ag = alb.g; var ab = alb.b
                        if (sn > 0f) {
                            val k = sn * N.SNOW_ON_EVERGREEN * (1f - fr) * (1f - fr) * (0.5f + 0.5f * (1f - abs(nx)))
                            ar += (snowC.r - ar) * k; ag += (snowC.g - ag) * k; ab += (snowC.b - ab) * k
                        }
                        cr = ar * (aR * amb + dR * sun); cg = ag * (aG * amb + dG * sun); cb = ab * (aB * amb + dB * sun)
                        if (rimK > 0.01f) {
                            val g = rimK * abs(nx) * abs(nx) * 0.7f
                            cr = 1f - (1f - min(cr, 1f)) * (1f - min(gr * g, 1f)); cg = 1f - (1f - min(cg, 1f)) * (1f - min(gg * g, 1f)); cb = 1f - (1f - min(cb, 1f)) * (1f - min(gb * g, 1f))
                        }
                    }
                    val i = row + cc
                    val k = 1f - a
                    bR[i] = cr * a + bR[i] * k; bG[i] = cg * a + bG[i] * k; bB[i] = cb * a + bB[i] * k; bA[i] = a + bA[i] * k
                }
            }
            return
        }

        // A broadleaf tree: a trunk and a crown, bare (a haze of twigs you can see through) or in leaf.
        val patch = vn(u / N.PATCH_M, vb / 45f, 3)
        val leafT = smooth01((s.canopy * 1.15f - 0.75f * patch - 0.15f * t5) / 0.25f)
        val rx = hgt * N.CROWN_WIDE * (0.8f + 0.4f * t2)
        val ry = hgt * 0.34f * (0.9f + 0.2f * t3)
        val hc = hgt - ry
        val tw = N.TRUNK_M * (0.7f + 0.6f * t4) * hgt / N.TREE_M
        val trunkTop = hc + 0.5f * ry
        // Its colours: its own green, its fall colour when it has turned, bud green and blossom in spring.
        var leafC = lerp(greenDark, greenLight, (t3 + 0.5f * pn(u / 110f, vb / 60f, 334)).coerceIn(0f, 1f)) * (1f + 0.13f * pn(u / 70f, vb / 50f, 333))
        if (s.fallColor > 0.01f) {
            val turned = smooth01(s.fallColor * 1.5f - 0.5f * vn(u / N.PATCH_M, vb / 45f, 5) - 0.25f * (t6 - 0.5f))
            if (turned > 0.01f) {
                // Stands of one kind turn one colour together; the rest each their own.
                val pick = if (h2(key, 9, 321) < 0.5f) vn(u / 60f, vb / 40f, 335) * 1.3f else h2(key, 7, 321)
                leafC = lerp(leafC, C3(fallC[min((pick * fallC.size).toInt(), fallC.size - 1)]) * (0.86f + 0.16f * t2), turned)
            }
        }
        if (s.tips > 0.01f) leafC = lerp(leafC, tipC, s.tips * 0.6f)
        val tint = (t5 - 0.5f) * 0.1f
        var twigC = c3(bareC.r * (0.9f + 0.25f * t2 + tint), bareC.g * (0.9f + 0.25f * t2), bareC.b * (0.9f + 0.25f * t2 - tint))
        var twigA = N.TWIG_ALPHA * (0.75f + 0.5f * t1)
        if (s.tips > 0.01f) { twigC = lerp(twigC, tipC, s.tips * 0.45f * (0.5f + 0.5f * t3)); twigA *= 1f + 0.4f * s.tips }
        val blossoms = s.blossom > 0.01f && h2(key, 8, 321) < PalisadesTokens.Decorations.BLOSSOM_SHARE * 0.3f
        if (blossoms) { twigC = lerp(twigC, lerp(pinkC, WHITE3, 0.25f), s.blossom * 0.85f); twigA = max(twigA, 0.3f + 0.45f * s.blossom); leafC = lerp(leafC, pinkC, s.blossom * 0.6f) }
        if (sn > 0f) { twigC = lerp(twigC, snowC, sn * N.SNOW_ON_TREES); twigA *= 1f + 0.3f * sn }
        val lR = leafC.r; val lG = leafC.g; val lB = leafC.b
        val tR = twigC.r; val tG = twigC.g; val tB = twigC.b
        val trunkSun = sunVis * max(0f, 0.25f + 0.6f * lz - 0.3f * abs(lx))
        val kR = trunkC.r * (aR * 0.85f + dR * trunkSun); val kG = trunkC.g * (aG * 0.85f + dG * trunkSun); val kB = trunkC.b * (aB * 0.85f + dB * trunkSun)
        val soft = max(max(fx / rx, fy / ry), 0.14f)
        val ox = t1 * 37f; val oy = t2 * 53f
        val back = N.TRANSMIT * max(0f, -lz) * direct * (if (where == RIM) 1f else 0.25f * slopeSun)
        val x0 = max(floor(cf - (rx * 1.25f + abs(lean) * hgt) / fx - 1f).toInt(), 0); val x1 = min(ceil(cf + (rx * 1.25f + abs(lean) * hgt) / fx + 1f).toInt(), ws - 1)
        for (r in r0..r1) {
            val dy = (rBase - r) * fy
            if (dy < -fy) continue
            val row = (r - rTop) * ws
            val ny = (dy - hc) / ry
            val up = (0.5f + 0.5f * ny).coerceIn(0f, 1f)
            for (cc in x0..x1) {
                if (where == RIM && r > ywS - 0.5f - topDeg[cc] * degS) continue
                val dx = (cc + 0.5f - cf) * fx - lean * dy
                // The trunk, tapering upward.
                var aT = 0f
                if (dy < trunkTop) {
                    val half = tw * (1f - 0.55f * max(dy, 0f) / hgt)
                    val o = min(dx + fx * 0.5f, half) - max(dx - fx * 0.5f, -half)
                    if (o > 0f) aT = min(o / fx, 1f) * (if (dy < 0f) max(0f, 1f + dy / fy) else 1f)
                }
                // The crown.
                var aC = 0f; var cr = 0f; var cg = 0f; var cb = 0f
                val nx = dx / rx
                val q2 = nx * nx + ny * ny
                if (q2 < 1.9f) {
                    val wob = vn(dx * 0.3f + ox, dy * 0.3f + oy, 341)
                    val q = sqrt(q2) * (0.82f + 0.36f * wob)
                    if (q < 1f + soft) {
                        val clump = vn(dx * 0.62f + oy, dy * 0.62f + ox, 342)
                        val inside = max(0f, 1f - q * q)
                        val aLeaf = ((1f - q) / soft + 0.5f).coerceIn(0f, 1f)
                        val aBare = min(twigA * sqrt(inside) * (0.4f + 1.2f * clump), 0.95f)
                        aC = aBare + (aLeaf - aBare) * leafT
                        if (aC > 0f) {
                            val nz = sqrt(max(0f, 1f - min(q2, 1f)))
                            val d = nx * lx + ny * ly + nz * lz
                            // Leaves: lit like a rounded mass, darker underneath, glowing at the edge with the Sun behind.
                            val ambL = (0.42f + 0.58f * up) * (0.78f + 0.44f * clump)
                            val sunL = max(0f, d) * sunVis * (0.6f + 0.8f * clump) * smooth01((ny + 1.05f) / 1.1f) + back * (1f - nz) * (0.5f + 0.5f * up)
                            // Twigs: a haze lit all the way through.
                            val ambT = 0.85f + 0.15f * up
                            val sunT = (0.3f + 0.7f * (0.5f + 0.5f * d).coerceIn(0f, 1f)) * sunVis
                            val rT = tR * (aR * ambT + dR * sunT); val gT = tG * (aG * ambT + dG * sunT); val bT = tB * (aB * ambT + dB * sunT)
                            val rL = lR * (aR * ambL + dR * sunL); val gL = lG * (aG * ambL + dG * sunL); val bL = lB * (aB * ambL + dB * sunL)
                            cr = rT + (rL - rT) * leafT; cg = gT + (gL - gT) * leafT; cb = bT + (bL - bT) * leafT
                            if (rimK > 0.01f) {
                                val g = rimK * (1f - nz) * (0.35f + 0.65f * up)
                                cr = 1f - (1f - min(cr, 1f)) * (1f - min(gr * g, 1f)); cg = 1f - (1f - min(cg, 1f)) * (1f - min(gg * g, 1f)); cb = 1f - (1f - min(cb, 1f)) * (1f - min(gb * g, 1f))
                            }
                        }
                    }
                }
                val a = aC + aT * (1f - aC)
                if (a <= 0f) continue
                val pr = cr * aC + kR * aT * (1f - aC); val pg = cg * aC + kG * aT * (1f - aC); val pb = cb * aC + kB * aT * (1f - aC)
                val i = row + cc
                val k = 1f - a
                bR[i] = pr + bR[i] * k; bG[i] = pg + bG[i] * k; bB[i] = pb + bB[i] * k; bA[i] = a + bA[i] * k
            }
        }
    }

    // ------------------------------------------------------------------ the river

    /** The river at ([xe], [d] epx below the far shore), seen along pixel column [i]: the sky and the cliffs mirrored in ruffled water. */
    private fun waterAt(i: Int, xe: Float, d: Float): C3 {
        val band = tile.h - yw
        val rr = (d / band).coerceIn(0f, 1f)
        // Ripples break up the mirror image, more toward the viewer.
        val rip = 0.5f * pn(xe / (4f + 10f * rr), d / (0.4f + 1.2f * rr), 51)
        val rip2 = 0.5f * pn(xe / 1.5f, d / 0.35f, 52)
        val em = max((d + (rip * 2f + rip2 * 0.7f) * (0.2f + 2f * rr)) / (sy * N.REFLECT_LEN), 0f)
        val xs = xe + pn(xe / 7f, d / 0.9f, 53) * (0.25f + 2.2f * rr)
        val i2 = (xs * px).toInt().coerceIn(0, w - 1)
        // The cliffs' image, drawn out lengthwise as ruffled water does: two places a little apart in height, blended.
        var lr = 0f; var lg = 0f; var lb = 0f; var la = 0f
        val cs = (xs * sub).toInt().coerceIn(0, ws - 2)
        for (t in 0 until 2) {
            val row = floor(ywS - em * (1f + 0.14f * t) * degS).toInt() - t - rTop
            if (row < 0 || row >= nR) continue
            val a0 = row * ws + cs; val a1 = min(row + 1, nR - 1) * ws + cs
            lr += 0.125f * (bR[a0] + bR[a0 + 1] + bR[a1] + bR[a1 + 1]); lg += 0.125f * (bG[a0] + bG[a0 + 1] + bG[a1] + bG[a1 + 1])
            lb += 0.125f * (bB[a0] + bB[a0 + 1] + bB[a1] + bB[a1 + 1]); la += 0.125f * (bA[a0] + bA[a0 + 1] + bA[a1] + bA[a1 + 1])
        }
        val k = N.REFLECT_ALPHA * (1f - 0.45f * rr)
        val image = la * k
        // Ruffled water nearer the viewer mirrors the sky from higher up, which is deeper in colour.
        val sk0 = sky(i2, em * (1f + N.WATER_SKY_LIFT * rr) + 1.2f, xe, 0f, 0f)
        var c = c3((sk0.r * (1f - image) + lr * k) * N.WATER_REFLECT, (sk0.g * (1f - image) + lg * k) * N.WATER_REFLECT, (sk0.b * (1f - image) + lb * k) * N.WATER_REFLECT)

        // Sunlit water and the cliffs' shadow on it; the river's own colour shows more toward the viewer.
        val lit = directWater * (1f - west + west * smooth01((rr - shadow[i]) / 0.3f))
        val body = lerp(c3(N.WATER_NIGHT), c3(N.WATER_BODY) * ambientCol, exposure) * (1f + 0.3f * lit)
        c = lerp(c, body, mix01(N.WATER_FAR_BODY, N.WATER_NEAR_BODY, rr))
        c = c * (1f - N.WATER_SHADOW * west * dayness * (1f - lit))
        val lane = 0.7f * pn(xe / 50f + 7f, d / (0.45f + 0.9f * rr), 54) + 0.45f * pn(xe / 9f, d / (0.25f + 0.5f * rr), 57)
        c = c * (1f + N.WATER_LANES * lane)
        if (d < 0.8f) c = c * (0.8f + 0.2f * d / 0.8f)

        // SEA-01: ice in midwinter: thin plates drifting in bands, more of them along the far shore; white in the Sun, blue in shade.
        if (iceAmount > 0.02f) {
            val m = 0.5f + 0.6f * fbm(xe / (3.5f + 5f * rr), d / (0.3f + 0.9f * rr), 58)
            val plate = max(smooth01((m - (0.5f + 0.6f * rr + 0.3f * (1f - iceAmount))) / 0.13f), iceAmount * smooth01((1.1f - d) / 0.9f) * (0.6f + 0.4f * vn(xe / 5f, d * 2f, 61)))
            if (plate > 0f) c = lerp(c, c3(N.ICE) * (ambient * 1.5f + sunCol * (N.DIRECT * 0.75f * lit)) * (0.84f + 0.2f * vn(xe / 2.2f, d / 0.6f, 62)), plate * 0.82f)
        }

        // The Sun's light (or the afterglow) smeared down the ruffled water, cut by the cliffs' image near the far shore.
        val dx = xe - sunX
        if (streak > 0.003f) {
            val wd = N.STREAK_W0 + N.STREAK_W * d
            val g = streak * exp(-(dx * dx) / (wd * wd)) * (0.75f + 0.5f * lane + 0.6f * rip2) * (1f - 0.75f * image)
            if (g > 0.003f) c = screen(c, streakCol, g)
        }
        // The glitter path, only where the Sun itself reaches the water: soft glints, finer toward the far shore.
        if (sunShines && lit > 0.02f) {
            val spread = N.GLITTER_SPREAD0 + N.GLITTER_SPREAD * d
            val reach = max(0.4f, exp(-max(0f, sunEl.toFloat() * sy * N.REFLECT_LEN - d) / (band * 0.9f)))
            // A high Sun's glitter lies nearer the viewer than the tile shows.
            val g = exp(-(dx * dx) / (spread * spread)) * lit * reach * smooth01(((24.0 - sunEl) / 12.0).toFloat())
            if (g > 0.01f) {
                c = screen(c, glowCol, N.GLITTER_SHEEN * g)
                val rowF = 2f * band * ln(1f + 1.515f * d / band)
                val rowI = floor(rowF).toInt()
                val rrRow = ((exp((rowI + 0.5f) / (2f * band)) - 1f) / 1.515f).coerceIn(0f, 1f)
                val cellW = 0.7f + 2.2f * rrRow
                val xc = xe / cellW + h2(rowI, 0, 59) * 7f
                val cellI = floor(xc).toInt()
                if (h2(cellI, rowI, 55) < g * N.GLITTER_DENSITY * (0.45f + 0.55f * rr)) {
                    val gx = (xc - cellI - 0.5f) / (0.2f + 0.22f * h2(cellI, rowI, 60)); val gy = (rowF - rowI - 0.5f) / 0.34f
                    val glint = exp(-(gx * gx + gy * gy))
                    if (glint > 0.02f) c = screen(c, lerp(glowCol, WHITE3, 0.6f), (0.55f + 0.45f * h2(cellI, rowI, 56)) * glint)
                }
            }
        }
        // Darker toward the bottom, where the text sits.
        val scrim = smooth01((d - (band - N.TEXT_SCRIM_EPX)) / N.TEXT_SCRIM_EPX)
        c = c * (1f - N.TEXT_SCRIM * scrim)
        return c3(min(c.r, 1f), min(c.g, 1f), min(c.b, 1f))
    }

    /** The river's colour over pixel ([i], [j]): the average of WATER_SAMPLES x WATER_SAMPLES samples, those below the waterline. */
    private fun water(i: Int, j: Int): C3 {
        val n = N.WATER_SAMPLES
        var r = 0f; var g = 0f; var b = 0f; var k = 0
        for (q in 0 until n) {
            val d = (j + (q + 0.5f) / n) / px - yw
            if (d <= 0f) continue
            for (p in 0 until n) {
                val c = waterAt(i, (i + (p + 0.5f) / n) / px, d)
                r += c.r; g += c.g; b += c.b; k++
            }
        }
        if (k == 0) return waterAt(i, (i + 0.5f) / px, 0.01f)
        return c3(r / k, g / k, b / k)
    }

    // ------------------------------------------------------------------ the pictures

    /** One pixel from a colour already multiplied by its cover [a], with a grain of dither to hide the steps in smooth skies. */
    private fun pack(r: Float, g: Float, b: Float, a: Float, i: Int, j: Int): Int {
        if (a <= 0.002f) return 0
        val k = 255f / a
        val dth = if (N.GRAIN) hash01(i * 4099 + j * 131, 99) else 0.5f
        val ri = min((min(r * k, 255f) + dth).toInt(), 255)
        val gi = min((min(g * k, 255f) + dth).toInt(), 255)
        val bi = min((min(b * k, 255f) + dth).toInt(), 255)
        return ((min(a, 1f) * 255f + 0.5f).toInt() shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    fun skyImage(): ImageBitmap {
        val n = w * h
        val r = FloatArray(n); val g = FloatArray(n); val b = FloatArray(n)
        for (j in 0 until h) {
            val ye = (j + 0.5f) / px
            val el = (yw - ye) / sy
            for (i in 0 until w) {
                val xe = (i + 0.5f) / px
                val c = sky(i, el, xe, min(ye, yw), 1f)
                val k = j * w + i
                r[k] = min(c.r, 1f); g[k] = min(c.g, 1f); b[k] = min(c.b, 1f)
            }
        }
        drawStars(r, g, b)
        val out = IntArray(n)
        for (j in 0 until h) for (i in 0 until w) { val k = j * w + i; out[k] = pack(r[k], g[k], b[k], 1f, i, j) }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    fun frontImage(): ImageBitmap {
        build()
        val n = w * h
        var fr = FloatArray(n); var fg = FloatArray(n); var fb = FloatArray(n); var fa = FloatArray(n)
        val inv = 1f / (ss * ss)
        for (j in 0 until h) {
            val rA = j * ss
            val nLand = (min(rA + ss, landRows) - rA).coerceIn(0, ss)
            val wWater = 1f - nLand.toFloat() / ss
            for (i in 0 until w) {
                var r = 0f; var g = 0f; var b = 0f; var a = 0f
                for (rr in rA until rA + nLand) {
                    val row = rr - rTop
                    if (row < 0) continue
                    var idx = row * ws + i * ss
                    for (k in 0 until ss) { r += bR[idx]; g += bG[idx]; b += bB[idx]; a += bA[idx]; idx++ }
                }
                r *= inv; g *= inv; b *= inv; a *= inv
                if (wWater > 0f) {
                    val c = water(i, j)
                    r += c.r * wWater; g += c.g * wWater; b += c.b * wWater; a += wWater
                }
                val o = j * w + i
                fr[o] = r; fg[o] = g; fb[o] = b; fa[o] = a
            }
        }
        // A lens is never perfectly sharp: each pixel takes a little from its neighbours, which is what makes
        // an enlarged photograph look smooth rather than made of squares.
        val k = N.LENS_SOFT
        if (k > 0f) {
            val m = 1f - 2f * k
            for (pass in 0 until 2) {
                val tr = FloatArray(n); val tg = FloatArray(n); val tb = FloatArray(n); val ta = FloatArray(n)
                for (j in 0 until h) for (i in 0 until w) {
                    val o = j * w + i
                    val p = if (pass == 0) j * w + max(i - 1, 0) else max(j - 1, 0) * w + i
                    val q = if (pass == 0) j * w + min(i + 1, w - 1) else min(j + 1, h - 1) * w + i
                    tr[o] = fr[o] * m + (fr[p] + fr[q]) * k; tg[o] = fg[o] * m + (fg[p] + fg[q]) * k
                    tb[o] = fb[o] * m + (fb[p] + fb[q]) * k; ta[o] = fa[o] * m + (fa[p] + fa[q]) * k
                }
                fr = tr; fg = tg; fb = tb; fa = ta
            }
        }
        val out = IntArray(n)
        for (j in 0 until h) for (i in 0 until w) { val o = j * w + i; out[o] = pack(fr[o], fg[o], fb[o], fa[o], i, j) }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** The low sky's colour toward the Sun now (for the leaves' haze and the marks). */
    fun horizonColor(): Color = C3(hazeC[w / 2]).let { Color(min(it.r, 1f), min(it.g, 1f), min(it.b, 1f)) }
    fun sunColor(): Color = glowCol.let { Color(min(it.r, 1f), min(it.g, 1f), min(it.b, 1f)) }
    /** How much of the day's light is left on the scene (1 by day, toward 0 at night). */
    val light: Float get() = exposure
}
