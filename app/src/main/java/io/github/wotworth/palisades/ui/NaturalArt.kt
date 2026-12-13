package io.github.wotworth.palisades.ui

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import io.github.wotworth.palisades.PalisadesTokens
import io.github.wotworth.palisades.PalisadesTokens.Colors as K
import io.github.wotworth.palisades.PalisadesTokens.Decorations as Dec
import io.github.wotworth.palisades.PalisadesTokens.Natural as N
import io.github.wotworth.palisades.PalisadesTokens.Strokes as St
import io.github.wotworth.palisades.SeasonLook
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Version 2 of the tile picture: natural colours (Chris, 13 Dec). Version 1 (TileArt.kt) paints the
 * scene in shades of the tile colour; this one paints what you would see from the Hastings shore. The
 * sky, the cliffs and the river are worked out pixel by pixel from the Sun's place in the sky, then the
 * paths, the Sun, the marks and the text are drawn over them as in version 1. The layers are the same
 * as version 1's (Layer), so the launcher's glide can use either.
 */

/** A colour as three numbers packed in a Long (21 bits each, 1.0 = 2^19), so the per-pixel maths makes no garbage. */
@JvmInline
internal value class C3(val v: Long) {
    val r: Float get() = ((v ushr 42) and MASK).toFloat() / ONE
    val g: Float get() = ((v ushr 21) and MASK).toFloat() / ONE
    val b: Float get() = (v and MASK).toFloat() / ONE
    operator fun times(k: Float) = c3(r * k, g * k, b * k)
    operator fun times(o: C3) = c3(r * o.r, g * o.g, b * o.b)
    operator fun plus(o: C3) = c3(r + o.r, g + o.g, b + o.b)
}

private const val MASK = 0x1FFFFFL
private const val ONE = 524288f
private fun ch(x: Float): Long = (min(max(x, 0f), 3.9f) * ONE).toLong()
internal fun c3(r: Float, g: Float, b: Float) = C3((ch(r) shl 42) or (ch(g) shl 21) or ch(b))
internal fun c3(argb: Long) = c3(((argb shr 16) and 0xFF) / 255f, ((argb shr 8) and 0xFF) / 255f, (argb and 0xFF) / 255f)
internal fun lerp(a: C3, b: C3, t: Float) = c3(a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t)
/** Adds light the way light adds, without clipping: 1 - (1 - a)(1 - b k). */
internal fun screen(a: C3, b: C3, k: Float) = c3(
    1f - (1f - min(a.r, 1f)) * (1f - min(b.r * k, 1f)), 1f - (1f - min(a.g, 1f)) * (1f - min(b.g * k, 1f)), 1f - (1f - min(a.b, 1f)) * (1f - min(b.b * k, 1f)),
)
private val WHITE = c3(1f, 1f, 1f)

/** Smooth value noise in [0, 1) over a plane; fixed for a given [salt]. */
private fun n2(x: Float, y: Float, salt: Int): Float {
    val ix = floor(x).toInt(); val iy = floor(y).toInt()
    val fx = x - ix; val fy = y - iy
    val tx = fx * fx * (3 - 2 * fx); val ty = fy * fy * (3 - 2 * fy)
    val a = hash01(ix * 7919 + iy * 104729, salt); val b = hash01((ix + 1) * 7919 + iy * 104729, salt)
    val c = hash01(ix * 7919 + (iy + 1) * 104729, salt); val d = hash01((ix + 1) * 7919 + (iy + 1) * 104729, salt)
    val top = a + (b - a) * tx
    return top + (c + (d - c) * tx - top) * ty
}

/** Three layers of [n2], for softer, less regular shapes. */
private fun fbm(x: Float, y: Float, salt: Int) =
    0.5f * n2(x, y, salt) + 0.3f * n2(x * 2.03f + 17.3f, y * 2.11f + 5.1f, salt) + 0.2f * n2(x * 4.1f + 31.7f, y * 4.3f + 11.9f, salt)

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

private const val SIN55 = 0.8192f
private const val COS55 = 0.5736f
private const val SIN60 = 0.8660f
private const val COS60 = 0.5f

/**
 * Works out the natural picture for one moment: [skyImage] (the whole tile) and [frontImage] (the cliffs,
 * their trees and the river, see-through where the sky shows), each [w] x [h] pixels at [px] pixels an epx.
 */
internal class NaturalRender(private val scene: TileScene, look: Look, private val tile: TileSize, private val view: View, private val w: Int, private val h: Int, private val px: Float) {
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
    private val exposure = N.NIGHT_FLOOR + (1f - N.NIGHT_FLOOR) * smooth01(((sunEl + 9.0) / 13.0).toFloat())
    private val direct = smooth01((sunEl / N.DIRECT_FULL_EL).toFloat())
    private val sunCol = lerp(c3(N.SUNLIGHT_LOW), c3(N.SUNLIGHT_HIGH), smooth01((sunEl / N.LOW_SUN_EL).toFloat()))
    /** 0 with the Sun behind the viewer (morning), 1 with it in front, over the cliffs (afternoon). */
    private val west = smooth01(((sunAz - N.WEST_FROM_AZ) / N.WEST_SPAN_AZ).toFloat())
    private val ambientCol: C3 = run {
        val a = lerp(sk.top, sk.hor, 0.5f)
        val m = max(a.r, max(a.g, a.b)).coerceAtLeast(1e-3f)
        lerp(WHITE, c3(a.r / m, a.g / m, a.b / m), N.AMBIENT_TINT)
    }
    private val ambient: C3 = ambientCol * (N.AMBIENT * exposure)
    private val twilight = 1f - smooth01(((sunEl + 1.0) / 5.0).toFloat())
    private val warmH = N.WARM_HEIGHT_DEG * (1f + N.WARM_TWILIGHT_LIFT * twilight)
    private val warmReach = N.WARM_REACH_DEG * (1f + N.WARM_TWILIGHT_WIDEN * twilight)
    private val warmPale = N.WARM_PALE * (1f - 0.8f * twilight)
    private val paleC = c3(N.WARM_PALE_COLOR)
    private val sinEl = sin(Math.toRadians(sunEl)).toFloat()
    private val cosEl = cos(Math.toRadians(sunEl)).toFloat()
    private val dFace = Math.toRadians(sunAz - N.FACE_AZ).toFloat()
    /** Sunlight on the talus slope (leaning back about 35 degrees) and on the treetops. */
    private val slopeLit = max(0f, SIN55 * sinEl + COS55 * cosEl * cos(dFace)) * direct
    private val topLit = max(0f, SIN60 * sinEl + COS60 * cosEl * cos(dFace)) * direct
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
    private val greenDark = greenC * 0.86f
    private val greenLight = lerp(greenC, c3(N.SPRING_GREEN), 0.16f)
    private val tipC = c3(PalisadesTokens.SeasonColors.SPRING_TIP_GREEN)
    private val pinkC = c3(PalisadesTokens.SeasonColors.BLOSSOM_PINK)
    private val iceAmount = if (look.seasonal) season.ice else 0f
    private val fallC = PalisadesTokens.SeasonColors.FALL.map { c3(it).v }.toLongArray()
    private val snowC = c3(N.SNOW) * N.SNOW_GAIN
    private val rockC = c3(N.ROCK)
    private val rustC = c3(N.ROCK_RUST)
    private val groundC = c3(N.GROUND)
    private val bareC = c3(N.BARE)

    // One entry per pixel column: where it looks, and what stands there.
    private val az = DoubleArray(w)
    private val ue = FloatArray(w)          // epx along the horizon, pinned to the azimuth (so nothing shifts from day to day)
    private val strip = IntArray(w)
    private val ridge = FloatArray(w)       // the terrain's top, degrees
    private val top = FloatArray(w)         // the treetops, degrees
    private val edge = FloatArray(w)        // the top of the wooded slope, degrees
    private val rocky = FloatArray(w)
    private val leafA = FloatArray(w)
    private val snowA = FloatArray(w)
    private val hazeA = FloatArray(w)
    private val scat = FloatArray(w)
    private val rim = FloatArray(w)
    private val butt = FloatArray(w)        // buttress (1) or gully (0)
    private val faceTurn = FloatArray(w)        // how far the face turns from its mean direction here, radians
    private val shadow = FloatArray(w)      // how far across the river the cliffs' shadow reaches (0..1 from the far shore)
    private val warmAz = FloatArray(w)
    private val treeBody = LongArray(w)
    private val treeTip = LongArray(w)
    private val woodBody = LongArray(w)
    private val hazeC = LongArray(w)

    init {
        val s = season
        val c = PalisadesTokens.SeasonColors
        fun buttress(x: Float) = 0.6f * vnoise(x / N.BUTTRESS_EPX, 61) + 0.4f * vnoise(x / (N.BUTTRESS_EPX * 0.4f), 62)
        val tanSun = Math.tan(Math.toRadians(sunEl.coerceAtLeast(0.2))).toFloat()
        for (i in 0 until w) {
            val a = view.az((i + 0.5f) / px)
            az[i] = a
            val u = (a * view.sx).toFloat()
            ue[i] = u
            strip[i] = floor(u / N.STRIP_EPX).toInt()
            val r = scene.horizon.angleAt(a).toFloat()
            val dist = scene.horizon.distanceAt(a)
            ridge[i] = r
            val dSun = abs(a - sunAz).toFloat()
            warmAz[i] = exp(-(dSun / warmReach) * (dSun / warmReach))

            // The forest: the same patches leaf out, turn and drop their leaves together as in version 1.
            val uP = u / Dec.PATCH_EPX
            val leaf = smooth01((s.canopy - 0.75f * vnoise(uP, 3)) / 0.25f)
            val turn = smooth01(s.fallColor * 1.5f - 0.5f * vnoise(uP, 5))
            val sn = if (s.snow > 0.01f) s.snow * (0.75f + 0.25f * vnoise(uP * 1.7f, 11)) else 0f
            leafA[i] = leaf; snowA[i] = sn
            // Each crown on the ridge is one tree, with its own green and its own fall colour.
            val id = floor(u / N.CROWN_W + 0.3f * vnoise(u / 4f, 74)).toInt()
            val turned = smooth01(turn - 0.25f * (hash01(id, 76) - 0.5f) * (if (turn > 0.01f) 1f else 0f))
            val fall = C3(fallC[min((hash01(id, 72) * fallC.size).toInt(), fallC.size - 1)])
            val foliage = lerp(lerp(greenDark, greenLight, hash01(id, 73)), fall, turned)
            val wood = lerp(bareC, foliage, leaf)
            val tone = 1f + (vnoise(u / Dec.CROWN_EPX, 6) - 0.5f) * 2f * Dec.STRIP_TONE_JITTER + (hash01(strip[i], 4) - 0.5f) * Dec.STRIP_TONE_JITTER
            val body = wood * tone
            var tip = lerp(body, WHITE, Dec.TIP_LIGHTEN)
            if (s.tips > 0.01f) tip = lerp(tip, c3(c.SPRING_TIP_GREEN), s.tips * (0.55f + 0.45f * hash01(strip[i], 8)))
            if (s.blossom > 0.01f) {
                val pink = smooth01((vnoise(u / Dec.CROWN_EPX * 0.6f, 9) - (1f - Dec.BLOSSOM_SHARE)) / 0.08f)
                if (pink > 0f) tip = lerp(tip, c3(c.BLOSSOM_PINK), s.blossom * pink * (0.7f + 0.3f * hash01(strip[i], 10)))
            }
            treeBody[i] = body.v; treeTip[i] = tip.v; woodBody[i] = wood.v

            // The treetops: crowns, and a bristly edge while the trees are bare. Farther trees stand smaller.
            val treeDeg = (PalisadesTokens.Terrain.TREE_LINE_DEG * (N.TREE_REF_M / dist).coerceIn(0.4, 1.2)).toFloat()
            val crown = 0.6f + 0.4f * (0.65f * vnoise(u / Dec.CROWN_EPX, 1) + 0.35f * vnoise(u / (Dec.CROWN_EPX * 0.45f), 41))
            val bristle = (hash01(strip[i], 2) - 0.5f) * mix01(0.42f, 0.1f, leaf)
            top[i] = if (r < N.LAND_MIN_DEG) r else r + treeDeg * (crown + bristle).coerceAtLeast(0.25f)

            // Rock shows on the high cliffs, between wooded gullies; the talus slope below it carries the woods.
            // Buttresses stand out between gullies; the woods climb the gullies as talus cones.
            val p = buttress(u)
            butt[i] = p
            faceTurn[i] = Math.toRadians(N.BUTTRESS_TURN_DEG.toDouble()).toFloat() * ((buttress(u + 0.4f) - buttress(u - 0.4f)) / 0.13f).coerceIn(-1f, 1f)
            val rk = smooth01((r - N.ROCK_FROM_DEG) / (N.ROCK_FULL_DEG - N.ROCK_FROM_DEG)) * (0.25f + 0.75f * smooth01((p - 0.22f) / 0.3f)) *
                (0.55f + 0.45f * smooth01((vnoise(u / 21f, 22) - 0.15f) / 0.3f))
            rocky[i] = rk
            val gully = (1f - p) * (1f - p)
            val share = (N.SLOPE_SHARE * (0.85f + 0.3f * vnoise(u / 17f, 23)) + 0.3f * gully).coerceAtMost(0.92f)
            edge[i] = r * (share + (1f - share) * (1f - rk))

            // The air in between: more of it the farther the cliffs, lit warm toward the Sun.
            hazeA[i] = N.HAZE_MIN + (N.HAZE_MAX - N.HAZE_MIN) * ((dist - N.HAZE_NEAR_M) / (N.HAZE_FAR_M - N.HAZE_NEAR_M)).toFloat().coerceIn(0f, 1f)
            scat[i] = N.SCATTER * west * smooth01(((sunEl + 2.0) / 6.0).toFloat()) * exp(-dSun / N.SCATTER_REACH_DEG)
            rim[i] = N.RIM * west * smooth01(((sunEl + 1.0) / 4.0).toFloat()) * exp(-dSun / N.RIM_REACH_DEG)
            shadow[i] = if (sunEl <= 0.2) 1f else west * Math.pow((Math.tan(Math.toRadians(r.toDouble())) / tanSun).coerceIn(0.0, 1.0), 1.6).toFloat()
        }
        for (i in 0 until w) hazeC[i] = sky(i, 0.5f, (i + 0.5f) / px, view.y(0.5), 1f).v
    }

    /**
     * The sky's colour looking along column [i] at [el] degrees up; ([xe], [ye]) is that point on the tile,
     * and [glareK] is how much of the Sun's glare to add (none for the water's mirror image, which gets its own).
     */
    private fun sky(i: Int, el: Float, xe: Float, ye: Float, glareK: Float): C3 {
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
            val da = ((az[i] - N.CITY_GLOW_AZ) / N.CITY_GLOW_REACH_DEG).toFloat()
            c = screen(c, c3(N.CITY_GLOW), night * N.CITY_GLOW_ALPHA * exp(-da * da) * exp(-e / N.CITY_GLOW_HEIGHT_DEG))
        }
        return c
    }

    /** A star, if one stands at this pixel: a fixed scatter of faint points and a few bright ones. */
    private fun star(c: C3, xe: Float, ye: Float, el: Float): C3 {
        val cs = N.STAR_CELL_EPX
        val cx = floor(xe / cs).toInt(); val cy = floor(ye / cs).toInt()
        val k = cx * 7919 + cy * 104729
        if (hash01(k, 95) < 0.4f) return c
        val mag = hash01(k, 93)
        val b = (0.12f + 0.88f * mag * mag * mag * mag * mag) * N.STAR_BRIGHT * night * (1f - exp(-max(el, 0f) / 3.5f))
        if (b < 0.02f) return c
        val x0 = (cx + 0.15f + 0.7f * hash01(k, 91)) * cs; val y0 = (cy + 0.15f + 0.7f * hash01(k, 92)) * cs
        val dx = (xe - x0) * px; val dy = (ye - y0) * px
        val size = 0.55f + 0.5f * mag
        val f = exp(-(dx * dx + dy * dy) / (size * size))
        if (f < 0.02f) return c
        val warmth = hash01(k, 94)
        return screen(c, c3(0.85f + 0.15f * warmth, 0.9f, 1f - 0.2f * warmth), b * f)
    }

    private var la = 0f
    private var wId = 0
    private var wD = 0f
    private var wX = 0f
    private var wY = 0f

    /** The tree crown nearest to (x, y), in crown widths and heights: [wId] names it, [wD] is 0 at its middle and about 0.7 at its edge, ([wX], [wY]) its middle. */
    private fun crownAt(x: Float, y: Float, salt: Int) {
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        var best = 9f
        for (dy in -1..1) for (dx in -1..1) {
            val k = (ix + dx) * 7919 + (iy + dy) * 104729
            val cx = ix + dx + 0.15f + 0.7f * hash01(k, salt); val cy = iy + dy + 0.15f + 0.7f * hash01(k, salt + 1)
            val d = (x - cx) * (x - cx) + (y - cy) * (y - cy)
            if (d < best) { best = d; wId = k; wX = cx; wY = cy }
        }
        wD = sqrt(best)
    }

    /**
     * The land's colour along column [i] at [e] degrees up, and in [la] how much of the pixel it covers
     * (the bare trees on the ridge let the sky through). [key] scatters the fine speckle.
     */
    private fun land(i: Int, e: Float, key: Int): C3 {
        val r = ridge[i]
        if (r < N.LAND_MIN_DEG || e >= top[i]) { la = 0f; return WHITE }
        val u = ue[i]; val v = e * sy
        val aa = 1f / (px * sy)
        val sn = snowA[i]
        val f = (e / r).coerceIn(0f, 1f)
        var leaf = leafA[i]
        var albedo: C3
        var nl: Float
        var alpha = 1f
        var rel = 0f
        if (e > r) {
            // The trees on the ridge, against the sky: a bristly, see-through fringe while bare, solid crowns in leaf,
            // with a dark evergreen here and there.
            rel = (e - r) / (top[i] - r).coerceAtLeast(1e-3f)
            val ever = N.EVERGREEN * smooth01((vnoise(u / 2.2f, 48) - 0.8f) / 0.05f) * (1f - 0.7f * leaf)
            val speck = hash01(strip[i] * 8191 + key, 43)
            val thin = (1f - 0.8f * smooth01((rel - 0.1f) / 0.9f)) * (0.75f + 0.25f * speck)
            alpha = mix01(mix01(thin, 1f, leaf), 1f, ever) * ((top[i] - e) / aa).coerceIn(0f, 1f)
            albedo = lerp(C3(treeBody[i]) * (0.82f + 0.18f * rel), C3(treeTip[i]), smooth01((rel - 0.45f) / 0.3f))
            albedo = lerp(albedo, evergreenC, ever)
            if (sn > 0f) {
                albedo = lerp(albedo, snowC, sn * N.SNOW_ON_TREES * (0.45f + 0.55f * rel) * (1f - 0.5f * leaf))
                if (rel < 0.25f) albedo = lerp(albedo, snowC, sn * 0.8f * (1f - rel / 0.25f) * (1f - ever))
            }
            nl = topLit * (0.5f + 0.5f * rel)
        } else {
            // Woods or rock? In leaf, whole crowns stand in front of the rock's foot; bare, the woods end in a soft fringe.
            crownAt(u / N.CROWN_W, v / N.CROWN_H, 70)
            val id = wId; val dC = wD
            val cu = wX * N.CROWN_W; val cv = wY * N.CROWN_H
            val ic = (i + ((cu - u) * px).toInt()).coerceIn(0, w - 1)
            val uP = cu / Dec.PATCH_EPX
            leaf = smooth01((season.canopy - 0.75f * n2(uP, cv / 7f, 3)) / 0.25f)
            val fringe = ((edge[i] + (fbm(u / 2.4f, v / 2f, 21) - 0.5f) * 1.6f / sy - e) / (aa * 2f) + 0.5f).coerceIn(0f, 1f)
            val deep = ((edge[i] - 0.6f / sy - e) / (aa * 2f) + 0.5f).coerceIn(0f, 1f)
            val blob = if (cv / sy < edge[ic]) smooth01((0.66f - dC) / 0.12f) else 0f
            val woods = mix01(fringe, max(blob, deep), leaf)
            var rockA = WHITE; var rockL = 0f
            if (woods < 1f) {
                // The rock face: columns of their own width, tone and facing, with dark joints between them; finer
                // fluting; ledges where the columns step; rust stains; lighter toward the top.
                var tier = 0
                for (k in 0 until 2) if (e > r * (0.64f + 0.17f * k + 0.1f * (vnoise(u / N.LEDGE_EPX, 30 + k) - 0.5f))) tier = k + 1
                val uu = u / N.COLUMN_EPX + 0.35f * vnoise(u / (N.COLUMN_EPX * 3f), 27) + tier * 13.7f
                val col = floor(uu).toInt(); val fr = uu - col
                val h1 = hash01(col, 25); val h2 = hash01(col, 26)
                val flute = hash01(floor(u / N.FLUTE_EPX + tier * 7.1f).toInt(), 28)
                val joint = smooth01((0.15f - min(fr, 1f - fr)) / 0.1f) * (0.45f + 0.55f * h2)
                var onLedge = 0f
                var under = 0f
                val thick = N.LEDGE_THICK_EPX / sy
                for (k in 0 until 2) {
                    val lev = r * (0.64f + 0.17f * k + 0.1f * (vnoise(u / N.LEDGE_EPX, 30 + k) - 0.5f) + 0.05f * (h1 - 0.5f))
                    if (e > lev) continue
                    val gate = smooth01((vnoise(u / (N.LEDGE_EPX * 0.6f), 34 + k) - N.LEDGE_GATE) / 0.15f) * (0.55f + 0.45f * h2)
                    val dd = (lev - e) / thick
                    if (dd < 1f) onLedge = max(onLedge, gate * smooth01(1.6f * (1f - abs(dd * 2f - 1f))))
                    else if (dd < 2.6f) under = max(under, gate * (1f - (dd - 1f) / 1.6f))
                }
                val tone = (1f + (h1 - 0.5f) * 2f * N.COLUMN_TONE + (flute - 0.5f) * 2f * N.FLUTE_TONE + (n2(u / 14f, v / 1.6f, 33) - 0.5f) * 0.08f +
                    (n2(u / 1.1f, v / 7f, 35) - 0.5f) * 0.08f + N.ROCK_TOP_LIGHT * (f - 0.7f)) *
                    (1f - N.CREVICE_DARK * joint) * (1f - N.GULLY_SHADE * (1f - butt[i])) * (1f - 0.22f * under)
                val rust = N.RUST * smooth01((fbm(u / N.RUST_PATCH_EPX, v / (N.RUST_PATCH_EPX * 0.6f), 29) - 0.4f) / 0.3f)
                rockA = lerp(rockC, rustC, rust) * tone
                rockL = (0.8f * max(0f, cosEl * cos(dFace - faceTurn[i] - (h2 - 0.5f) * 1.1f)) * direct + 0.2f * slopeLit) * (1f - 0.5f * joint)
                if (sn > 0f) rockA = lerp(rockA, snowC, sn * N.SNOW_ON_ROCK * smooth01((fbm(u / 3f, v / 1.2f, 36) - 0.4f) / 0.3f))
                if (onLedge > 0f) {
                    val brush = if (sn > 0.3f) snowC else lerp(C3(woodBody[i]), groundC, 0.35f) * 0.85f
                    rockA = lerp(rockA, brush, onLedge * N.LEDGE_ALPHA)
                    rockL = mix01(rockL, slopeLit, onLedge * 0.7f)
                }
            }
            var woodA = WHITE; var woodL = 0f
            if (woods > 0f) {
                val upper = ((v - cv) / N.CROWN_H + 0.5f).coerceIn(0f, 1f)
                val height = (e / max(edge[i], 1e-3f)).coerceIn(0f, 1f)
                // In leaf: each crown its own green or fall colour, lighter at its top, dark in the gaps between crowns.
                val blossoms = season.blossom > 0.01f && hash01(id, 77) < Dec.BLOSSOM_SHARE * 0.4f
                var leafy = bareC
                if (leaf > 0.01f) {
                    var fol = lerp(greenDark, greenLight, hash01(id, 73))
                    val turned = smooth01(season.fallColor * 1.5f - 0.5f * n2(uP, cv / 7f, 5) - 0.25f * (hash01(id, 76) - 0.5f))
                    if (season.fallColor > 0.01f && turned > 0.01f) fol = lerp(fol, C3(fallC[min((hash01(id, 72) * fallC.size).toInt(), fallC.size - 1)]) * 0.94f, turned)
                    if (blossoms) fol = lerp(fol, pinkC, season.blossom * 0.85f * upper)
                    if (season.tips > 0.01f) fol = lerp(fol, tipC, season.tips * 0.6f * upper)
                    leafy = fol * ((1f - N.CROWN_LIGHT * 0.5f + N.CROWN_LIGHT * upper) * (1f - N.CROWN_GAP * smooth01((dC - 0.42f) / 0.3f)))
                }
                // Bare: a veil of twigs over the ground (or the snow), thicker and thinner in soft drifts, with trunk-fine
                // streaks; each crown a soft shape, lighter at its top; in spring its buds green and some trees in blossom.
                var bare = bareC
                if (leaf < 0.99f) {
                    val trunk = n2(u / 0.5f, v / 3f, 45) - 0.5f
                    val veil = ((N.BARE_VEIL + N.BARE_DRIFT * (fbm(u / 6f, v / 3.5f, 38) - 0.5f) + 0.1f * trunk) * (1.07f - 0.2f * smooth01((dC - 0.28f) / 0.36f))).coerceIn(0f, 1f)
                    var twigs = bareC * ((1f + 0.3f * trunk) * (0.9f + 0.1f * hash01(id, 79) + 0.14f * upper))
                    if (season.tips > 0.01f) twigs = lerp(twigs, tipC, season.tips * 0.42f * upper * (0.5f + 0.5f * hash01(id, 78)))
                    if (blossoms) twigs = lerp(twigs, pinkC, season.blossom * 0.7f * smooth01((0.6f - dC) / 0.2f) * (0.4f + 0.6f * upper))
                    bare = lerp(lerp(groundC, snowC, sn * N.SNOW_ON_SLOPE), twigs, veil)
                }
                woodA = lerp(bare, leafy, leaf)
                // Dark evergreens, in stands rather than evenly.
                var ever = 0f
                if (hash01(id, 75) < N.EVERGREEN_SHARE * smooth01((fbm(cu / 16f, cv / 7f, 83) - 0.47f) / 0.1f)) {
                    ever = N.EVERGREEN * smooth01((0.42f - dC) / 0.14f) * (1f - 0.55f * leaf)
                    woodA = lerp(woodA, lerp(evergreenC, snowC, sn * 0.15f * upper) * (0.85f + 0.3f * upper), ever)
                }
                // Open scree under the cliffs, in fans down the slope.
                val scree = N.SCREE * rocky[i] * smooth01((fbm(u / 3.5f, v / 9f, 40) - 0.5f) / 0.14f) * smooth01((height - 0.3f) / 0.35f) * (1f - 0.65f * leaf) * (1f - ever)
                if (scree > 0f) woodA = lerp(woodA, lerp(rockC * 1.1f, snowC, sn * 0.9f), scree)
                woodA = woodA * (1f - N.SLOPE_DEPTH * (1f - height))
                if (e < N.SHORE_DEG) woodA = lerp(woodA, lerp(c3(N.SHORE), snowC, sn * 0.8f), 0.7f * (1f - e / N.SHORE_DEG))
                woodL = slopeLit * mix01(1f, 0.7f + 0.6f * upper, leaf) * (1f - 0.5f * ever)
            }
            albedo = lerp(rockA, woodA, woods)
            nl = mix01(rockL, woodL, woods)
        }
        var c = albedo * (ambient + sunCol * (N.DIRECT * max(nl, 0f)))
        // The air between here and there, and the sunlight caught in it.
        c = lerp(c, C3(hazeC[i]), min(hazeA[i] * (1f + N.HAZE_LOW * (1f - f)), 0.92f))
        if (scat[i] > 0.004f) c = screen(c, glowCol, scat[i] * (0.3f + 0.7f * f))
        if (e > r && west > 0f) {
            if (rim[i] > 0.01f) {
                val k = (top[i] - e) / (aa * 2.2f)
                if (k < 1f) c = screen(c, glowCol, rim[i] * (1f - k))
            }
            if (leaf > 0.05f) c = screen(c, C3(treeTip[i]) * sunCol, N.TRANSMIT * west * direct * leaf * rel)
        }
        la = alpha
        return c
    }

    /** The river at pixel ([i], [j]), [ye] epx down the tile: the sky and the cliffs mirrored in ruffled water. */
    private fun water(i: Int, j: Int, ye: Float): C3 {
        val d = ye - yw
        val band = tile.h - yw
        val rr = (d / band).coerceIn(0f, 1f)
        val xe = (i + 0.5f) / px
        // Ripples break up the mirror image, more toward the viewer.
        val rip = n2(xe / (4f + 10f * rr), d / (0.4f + 1.2f * rr), 51) - 0.5f
        val rip2 = n2(xe / 1.5f, d / 0.35f, 52) - 0.5f
        val em = max((d + (rip * 2f + rip2 * 0.7f) * (0.2f + 2f * rr)) / (sy * N.REFLECT_LEN), 0f)
        val i2 = (i + ((n2(xe / 6f, d / 0.5f, 53) - 0.5f) * 2f * (0.3f + 2.6f * rr) * px).toInt()).coerceIn(0, w - 1)
        val lc = land(i2, em, j * 7 + 3)
        val image = la * N.REFLECT_ALPHA * (1f - 0.45f * rr)
        // Ruffled water nearer the viewer mirrors the sky from higher up, which is deeper in colour.
        val skyEl = em * (1f + N.WATER_SKY_LIFT * rr) + 1.2f
        var c = lerp(sky(i2, skyEl, xe, 0f, 0f), lc, image) * N.WATER_REFLECT

        // Sunlit water and the cliffs' shadow on it; the river's own colour shows more toward the viewer.
        val lit = direct * (1f - west + west * smooth01((rr - shadow[i]) / 0.3f))
        val body = lerp(c3(N.WATER_NIGHT), c3(N.WATER_BODY) * ambientCol, exposure) * (1f + 0.3f * lit)
        c = lerp(c, body, mix01(N.WATER_FAR_BODY, N.WATER_NEAR_BODY, rr))
        c = c * (1f - N.WATER_SHADOW * west * dayness * (1f - lit))
        val lane = 1.4f * (n2(xe / 50f + 7f, d / (0.45f + 0.9f * rr), 54) - 0.5f) + 0.9f * (n2(xe / 9f, d / (0.25f + 0.5f * rr), 57) - 0.5f)
        c = c * (1f + N.WATER_LANES * lane)
        if (d < 0.8f) c = c * (0.8f + 0.2f * d / 0.8f)

        // SEA-01: ice in midwinter: thin plates drifting in bands, more of them along the far shore; white in the Sun, blue in shade.
        if (iceAmount > 0.02f) {
            val m = fbm(xe / (3.5f + 5f * rr), d / (0.3f + 0.9f * rr), 58)
            val plate = smooth01((m - (0.5f + 0.6f * rr + 0.3f * (1f - iceAmount))) / 0.04f)
            if (plate > 0f) c = lerp(c, c3(N.ICE) * (ambient * 1.5f + sunCol * (N.DIRECT * 0.75f * lit)), plate * 0.85f)
        }

        // The Sun's light (or the afterglow) smeared down the ruffled water, cut by the cliffs' image near the far shore.
        val dx = xe - sunX
        if (streak > 0.003f) {
            val wd = N.STREAK_W0 + N.STREAK_W * d
            val g = streak * exp(-(dx * dx) / (wd * wd)) * (0.75f + 0.5f * lane + 0.6f * rip2) * (1f - 0.75f * image)
            if (g > 0.003f) c = screen(c, streakCol, g)
        }
        // The glitter path, only where the Sun itself reaches the water.
        if (sunShines && lit > 0.02f) {
            val spread = N.GLITTER_SPREAD0 + N.GLITTER_SPREAD * d
            val reach = max(0.4f, exp(-max(0f, sunEl.toFloat() * sy * N.REFLECT_LEN - d) / (band * 0.9f)))
            // A high Sun's glitter lies nearer the viewer than the tile shows.
            val g = exp(-(dx * dx) / (spread * spread)) * lit * reach * smooth01(((24.0 - sunEl) / 12.0).toFloat())
            if (g > 0.01f) {
                c = screen(c, glowCol, N.GLITTER_SHEEN * g)
                val dash = 1 + (rr * 2.4f).toInt()
                val cell = floor(xe * px / dash).toInt()
                if (hash01(cell * 9973 + j * 613, 55) < g * N.GLITTER_DENSITY * (0.45f + 0.55f * rr)) {
                    c = screen(c, lerp(glowCol, WHITE, 0.6f), 0.5f + 0.5f * hash01(cell * 31 + j, 56))
                }
            }
        }
        // Darker toward the bottom, where the text sits.
        val scrim = smooth01((d - (band - N.TEXT_SCRIM_EPX)) / N.TEXT_SCRIM_EPX)
        return c * (1f - N.TEXT_SCRIM * scrim)
    }

    private fun pack(c: C3, alpha: Float, i: Int, j: Int): Int {
        val dth = if (N.GRAIN) hash01(i * 4099 + j * 131, 99) else 0.5f
        val r = min((min(c.r, 1f) * 255f + dth).toInt(), 255)
        val g = min((min(c.g, 1f) * 255f + dth).toInt(), 255)
        val b = min((min(c.b, 1f) * 255f + dth).toInt(), 255)
        return ((alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun skyImage(): ImageBitmap {
        val out = IntArray(w * h)
        for (j in 0 until h) {
            val ye = (j + 0.5f) / px
            val el = (yw - ye) / sy
            for (i in 0 until w) {
                val xe = (i + 0.5f) / px
                var c = sky(i, el, xe, min(ye, yw), 1f)
                if (night > 0.01f && el > 0f) c = star(c, xe, ye, el)
                out[j * w + i] = pack(c, 1f, i, j)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    fun frontImage(): ImageBitmap {
        val out = IntArray(w * h)
        for (j in 0 until h) {
            val ye = (j + 0.5f) / px
            if (ye < yw) {
                val e = (yw - ye) / sy
                for (i in 0 until w) { val c = land(i, e, j); out[j * w + i] = pack(c, la, i, j) }
            } else {
                for (i in 0 until w) out[j * w + i] = pack(water(i, j, ye), 1f, i, j)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** The low sky's colour toward the Sun now (for the leaves' haze and the marks). */
    fun horizonColor(): Color = C3(hazeC[w / 2]).let { Color(min(it.r, 1f), min(it.g, 1f), min(it.b, 1f)) }
    fun sunColor(): Color = glowCol.let { Color(min(it.r, 1f), min(it.g, 1f), min(it.b, 1f)) }
    /** How much of the day's light is left on the scene (1 by day, toward 0 at night). */
    val light: Float get() = exposure
}

/** A white line with a soft dark edge, so it reads on a pale sky as well as a deep one. */
private fun DrawScope.softLine(pts: List<Offset>, color: Color, width: Float, effect: PathEffect? = null) {
    val edge = argb(N.PATH_EDGE)
    drawPolyline(pts, edge.copy(alpha = N.PATH_EDGE_ALPHA * 0.5f * color.alpha), width + 3f * N.PATH_EDGE_EPX, effect)
    drawPolyline(pts, edge.copy(alpha = N.PATH_EDGE_ALPHA * 0.75f * color.alpha), width + 2f * N.PATH_EDGE_EPX, effect)
    drawPolyline(pts, edge.copy(alpha = N.PATH_EDGE_ALPHA * color.alpha), width + N.PATH_EDGE_EPX, effect)
    drawPolyline(pts, color, width, effect)
}

/** GFX-04 in natural light: a white-hot disc with a soft edge inside a wide bloom, yellower near the horizon. */
internal fun DrawScope.drawNaturalSun(c: Offset, r: Float, el: Double) {
    val core = mix(argb(N.SUN_LOW), argb(N.SUN_HIGH), smooth01((el / N.SUN_LOW_EL).toFloat()))
    drawCircle(Brush.radialGradient(0f to core.copy(alpha = N.SUN_BLOOM_ALPHA), 0.3f to core.copy(alpha = N.SUN_BLOOM_ALPHA * 0.4f), 1f to Color.Transparent,
        center = c, radius = r * N.SUN_BLOOM_RADIUS), r * N.SUN_BLOOM_RADIUS, c)
    drawCircle(Brush.radialGradient(0f to Color.White, 0.6f to mix(core, Color.White, 0.7f), 0.86f to core, 1f to core.copy(alpha = 0f),
        center = c, radius = r * 1.12f), r * 1.12f, c)
}

/** GFX-01..GFX-07, SEA-01..SEA-05 in natural colours: the same picture and layers as [drawPalisadesTile]. */
internal fun DrawScope.drawNaturalTile(scene: TileScene, look: Look, tile: TileSize, measurer: TextMeasurer, layer: Layer) {
    val u = size.width / tile.w
    val day = scene.day
    val view = viewFor(scene, look, tile)
    val render = NaturalRender(scene, look, tile, view, size.width.roundToInt().coerceAtLeast(1), (tile.h * u).roundToInt().coerceAtLeast(1), u)
    val back = layer == Layer.FULL || layer == Layer.BACK
    val front = layer == Layer.FULL || layer == Layer.FRONT
    val white = argb(K.TEXT)
    val t = scene.dotTime
    val up = scene.sunUp(t)
    val sunPos = day.pos(t)
    val crossAz = day.pos(day.centreCrossing).azimuth
    val pathStroke = if (tile == TileSize.LARGE) St.PATH_LARGE else St.PATH
    val dash = PathEffect.dashPathEffect(floatArrayOf(St.DASH_ON, St.DASH_OFF))
    // The marks dim with the light, so they don't glare on a night sky.
    val ink = 0.62f + 0.38f * render.light

    if (back) drawImage(render.skyImage())
    scale(u, u, pivot = Offset.Zero) {
        clipRect(0f, 0f, tile.w, tile.h) {
            if (back) {
                // GFX-05: the solstice reference paths; GFX-02: today's path above the cliffs.
                if (look.solsticePaths) for (ref in listOf(scene.june, scene.december)) {
                    softLine(ref.path(ref.solarNoon, ref.centreCrossing).map { Offset(view.x(it.azimuth), view.y(it.elevation)) },
                        white.copy(alpha = (K.REFERENCE_ALPHA + 0.14f) * ink), St.REFERENCE, dash)
                }
                softLine(day.path(pathStart(day, look.direction), day.centreCrossing).map { Offset(view.x(it.azimuth), view.y(it.elevation)) },
                    white.copy(alpha = K.PATH_ALPHA * ink), pathStroke)
            }
            // GFX-04: the Sun, drawn before the cliffs so it sinks behind them (and shows through the bare trees).
            if (layer == Layer.FULL && up && scene.live) drawNaturalSun(Offset(view.x(sunPos.azimuth), view.y(sunPos.elevation)), dotRadius(tile), sunPos.elevation)
            if (layer == Layer.LEAVES && look.seasonal) drawFallingLeaves(view, scene, tile, render.horizonColor())
        }
    }
    if (!front) return
    drawImage(render.frontImage())
    scale(u, u, pivot = Offset.Zero) {
        clipRect(0f, 0f, tile.w, tile.h) {
            val yw = view.yWater.toFloat()
            // The Sun's glare spills over the ridge while any of its disc is above it.
            if (layer == Layer.FULL && up && scene.live) {
                val c = Offset(view.x(sunPos.azimuth), view.y(sunPos.elevation))
                val over = ((sunPos.elevation - scene.horizon.angleAt(sunPos.azimuth)) / 1.5).toFloat().coerceIn(0f, 1f)
                val glow = render.sunColor()
                if (over > 0f) drawCircle(Brush.radialGradient(0f to glow.copy(alpha = N.SPILL_ALPHA * over), 0.4f to glow.copy(alpha = N.SPILL_ALPHA * over * 0.3f), 1f to Color.Transparent,
                    center = c, radius = tile.w * N.SPILL_W), tile.w * N.SPILL_W, c)
            }
            if (layer == Layer.FULL && look.seasonal) drawFallingLeaves(view, scene, tile, render.horizonColor())

            // GFX-03: the path's faint continuation below the cliff line, to the flat horizon (official sunset).
            if (look.belowCliffs) drawPolyline(day.path(day.centreCrossing, day.sunset).map { Offset(view.x(it.azimuth), view.y(it.elevation)) },
                white.copy(alpha = K.PATH_BELOW_ALPHA), pathStroke, dash)

            // DIR-D: the year's crossing points marked above the cliffs (December, the equinoxes, June).
            if (look.direction == Direction.D) for (ref in listOf(scene.december, scene.equinox, scene.june)) {
                val a = ref.pos(ref.centreCrossing).azimuth
                val x = view.x(a); val y = view.y(scene.horizon.angleAt(a)) - treeHeight(view) - 2f
                softLine(listOf(Offset(x, y), Offset(x, y - PalisadesTokens.HorizonCalendar.TICK_LENGTH)), white.copy(alpha = 0.7f * ink), 1f)
            }

            // GFX-03: the crossing point; after the Sun has gone, a set marker (a half Sun on the cliff line).
            val cx = view.x(crossAz); val cy = view.y(day.skyline(crossAz))
            if (up) {
                drawCircle(argb(N.PATH_EDGE).copy(alpha = 0.28f), St.MARKER_RADIUS, Offset(cx, cy), style = Stroke(St.MARKER_STROKE + 1.1f))
                drawCircle(white.copy(alpha = ink), St.MARKER_RADIUS, Offset(cx, cy), style = Stroke(St.MARKER_STROKE))
            } else {
                val r = St.MARKER_RADIUS + 0.6f
                drawArc(mix(argb(N.SUN_LOW), Color.White, 0.15f).copy(alpha = ink), 180f, 180f, true, Offset(cx - r, cy - r), Size(2 * r, 2 * r))
            }

            // TXT-01: the times line.
            drawTimes(scene, tile, measurer, white)
        }
    }
}
