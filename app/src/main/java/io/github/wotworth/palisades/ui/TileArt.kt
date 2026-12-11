package io.github.wotworth.palisades.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import io.github.wotworth.palisades.Horizon
import io.github.wotworth.palisades.PalisadesTokens
import io.github.wotworth.palisades.PalisadesTokens.Colors as K
import io.github.wotworth.palisades.PalisadesTokens.Decorations as Dec
import io.github.wotworth.palisades.PalisadesTokens.Strokes as St
import io.github.wotworth.palisades.R
import io.github.wotworth.palisades.SeasonLook
import io.github.wotworth.palisades.SunDay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** DIR-A..DIR-D, the Phase 0 design directions. */
enum class Direction(val letter: Char, val title: String) {
    A('a', "Full afternoon"),
    B('b', "Last hours"),
    C('c', "Seasonal"),
    D('d', "Horizon calendar"),
}

/** TIL-01: Windows 10 Mobile tile sizes, in epx. */
enum class TileSize(val w: Float, val h: Float, val label: String) {
    MEDIUM(PalisadesTokens.Tile.MEDIUM, PalisadesTokens.Tile.MEDIUM, "medium"),
    WIDE(PalisadesTokens.Tile.WIDE, PalisadesTokens.Tile.MEDIUM, "wide"),
    LARGE(PalisadesTokens.Tile.LARGE, PalisadesTokens.Tile.LARGE, "large"),
}

/** What a direction shows. Phase 1's tile settings switch the last three (REQ PH1-04). */
data class Look(
    val direction: Direction,
    /** GFX-03: the faint path below the cliff line down to the flat horizon (true) or stop at the cliffs. */
    val belowCliffs: Boolean,
    /** GFX-05: June and December solstice reference paths. */
    val solsticePaths: Boolean,
    /** SEA-05: the sky leans toward the season's tint. */
    val paletteShift: Boolean,
    val seasonal: Boolean = true,
) {
    companion object {
        fun of(d: Direction) = when (d) {
            Direction.A -> Look(d, belowCliffs = true, solsticePaths = false, paletteShift = false)
            Direction.B -> Look(d, belowCliffs = false, solsticePaths = false, paletteShift = true)
            Direction.C -> Look(d, belowCliffs = true, solsticePaths = true, paletteShift = false)
            Direction.D -> Look(d, belowCliffs = false, solsticePaths = true, paletteShift = true)
        }
    }
}

/** Everything one tile picture needs: the day's Sun, the time now, and the reference days. */
class TileScene(
    val day: SunDay,
    val now: Instant,
    val horizon: Horizon,
    /** Solstice days for reference paths and the calendar ticks (June, December), and an equinox. */
    val june: SunDay,
    val december: SunDay,
    val equinox: SunDay,
    val accent: Long = K.ACCENT,
    /** ANI-01: the time of the previous refresh, and how far (0..1) the refresh animation has run. */
    val animFrom: Instant? = null,
    val progress: Float = 1f,
    /** PH1-04: live updates. Off, the tile shows the day's path and crossing without a Sun dot. */
    val live: Boolean = true,
) {
    /** Ease-out (cubic): quick start, gentle stop. */
    val eased: Float get() = 1f - (1f - progress.coerceIn(0f, 1f)).let { it * it * it }
    /** Where the Sun dot is drawn: gliding from the last refresh's time to now. */
    val dotTime: Instant get() = animFrom?.let { Instant.ofEpochMilli(it.toEpochMilli() + ((now.toEpochMilli() - it.toEpochMilli()) * eased).toLong()) } ?: now
    val season: SeasonLook = SeasonLook.of(day.date)
    val zone: ZoneId = day.zone
    /** GFX-04: the Sun is drawn (and the crossing is a ring, not a set marker) at [t]. */
    fun sunUp(t: Instant): Boolean = !live || (t.isAfter(day.solarNoon.minusSeconds(6 * 3600)) && t.isBefore(day.behindCliffs))
}

/**
 * PH1-01, ANI-01: the parts of the picture, so the launcher can glide the Sun dot between them.
 * [BACK] is the sky and paths; [FRONT] is everything in front of the Sun (cliffs, trees, river,
 * markers and text) on a transparent sky, without the falling leaves; [LEAVES] is only the falling
 * leaves. [FULL] is all of it with the dot, as one picture.
 */
enum class Layer { FULL, BACK, FRONT, LEAVES }

/** One point of the Sun dot's glide, in tile epx: the launcher draws the dot at (x, y) at time [t]. */
data class DotPoint(val t: Instant, val x: Float, val y: Float)

private val Selawik: FontFamily by lazy { FontFamily(Font(R.font.selawik_regular)) }

/** The tile as a composable, [size] epx scaled by [dpPerEpx] (the launcher's unit). */
@Composable
fun PalisadesTile(scene: TileScene, look: Look, size: TileSize, dpPerEpx: Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier.size(Dp(size.w * dpPerEpx), Dp(size.h * dpPerEpx))) {
        drawPalisadesTile(scene, look, size, measurer)
    }
}

/** Maps (azimuth, elevation) to tile epx: x grows to the north (right), y down; [yWater] is elevation 0. */
internal class View(val azFrom: Double, val sx: Double, val sy: Double, val yWater: Double) {
    fun x(az: Double) = ((az - azFrom) * sx).toFloat()
    fun y(el: Double) = (yWater - el * sy).toFloat()
    fun az(x: Float) = azFrom + x / sx
}

private fun mix(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t,
)

private fun argb(v: Long) = Color(v.toInt())

/** A tiny stable hash in [0, 1) for scattering decorations at fixed places. */
private fun hash01(i: Int, salt: Int): Float {
    var h = (i.toLong() * 374761393L + salt * 668265263L + Dec.SEED * 2246822519L) and 0xFFFFFFFFL
    h = ((h xor (h ushr 13)) * 1274126177L) and 0xFFFFFFFFL
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF).toFloat() / 0x1000000
}

/** The weather app's maple leaf (Wotworth/weather res/drawable/scene_fall.xml at 268af0a), 24 x 24 units. */
private val MAPLE_LEAF: Path by lazy {
    PathParser().parsePathString(
        "M12,0.8 L13.4,4.8 L15.6,3.6 L15.0,8.4 L18.2,5.8 L19.0,7.6 L22.6,6.8 L21.2,10.4 L23.2,11.6 L18.4,15.0 L19.2,16.8 " +
            "L13.6,15.8 L12.7,16.4 L12.7,23.2 L11.3,23.2 11.3,16.4 L10.4,15.8 L4.8,16.8 L5.6,15.0 L0.8,11.6 L2.8,10.4 L1.4,6.8 " +
            "L5.0,7.6 L5.8,5.8 L9.0,8.4 L8.4,3.6 L10.6,4.8Z",
    ).toPath()
}

/**
 * GFX-01..GFX-07, SEA-01..SEA-05: draws the tile. All sizes are in epx and scaled by the pixels per epx
 * of this canvas, so the same code draws the launcher's tile at any screen size.
 */
fun DrawScope.drawPalisadesTile(scene: TileScene, look: Look, tile: TileSize, measurer: TextMeasurer, layer: Layer = Layer.FULL) {
    val u = size.width / tile.w
    val day = scene.day
    val season = scene.season
    val crossAz = day.pos(day.centreCrossing).azimuth
    val back = layer == Layer.FULL || layer == Layer.BACK
    val front = layer == Layer.FULL || layer == Layer.FRONT

    val view = viewFor(scene, look, tile)

    // Colours: the accent sky, optionally leaning toward the season (SEA-05).
    val accent = argb(scene.accent)
    val sky = if (look.paletteShift && look.seasonal) mix(accent, argb(season.tint), season.paletteShift) else accent
    val cliff = mix(sky, Color.Black, K.CLIFF_SHADE)
    val river = mix(sky, Color.Black, K.RIVER_SHADE)
    val white = argb(K.TEXT)
    val sunColor = argb(K.SUN)

    scale(u, u, pivot = Offset.Zero) {
        clipRect(0f, 0f, tile.w, tile.h) {
            if (back) drawRect(sky, Offset.Zero, Size(tile.w, tile.h))

            // Path window by direction (GFX-02): from noon, or the last hours, to the centre's crossing.
            val start = pathStart(day, look.direction)
            val pathStroke = if (tile == TileSize.LARGE) St.PATH_LARGE else St.PATH

            // GFX-05: faint solstice reference paths, under today's.
            if (back && look.solsticePaths) {
                for (ref in listOf(scene.june, scene.december)) {
                    val pts = ref.path(ref.solarNoon, ref.centreCrossing)
                    drawPolyline(pts.map { Offset(view.x(it.azimuth), view.y(it.elevation)) }, white.copy(alpha = K.REFERENCE_ALPHA), St.REFERENCE,
                        PathEffect.dashPathEffect(floatArrayOf(St.DASH_ON, St.DASH_OFF)))
                }
            }

            // GFX-02: today's path above the cliffs.
            val above = day.path(start, day.centreCrossing)
            if (back) drawPolyline(above.map { Offset(view.x(it.azimuth), view.y(it.elevation)) }, white.copy(alpha = K.PATH_ALPHA), pathStroke)

            // GFX-04: the Sun while it is up, drawn before the cliffs so it sinks behind them.
            val t = scene.dotTime
            val up = scene.sunUp(t)
            if (layer == Layer.FULL && up && scene.live) {
                val p = day.pos(t)
                drawCircle(sunColor, dotRadius(tile), Offset(view.x(p.azimuth), view.y(p.elevation)))
            }
            if (layer == Layer.LEAVES) {
                if (look.seasonal) drawFallingLeaves(view, scene, tile, sky)
                return@clipRect
            }
            if (!front) return@clipRect

            // TER-05: the cliffs from the terrain data, column by column.
            val skyline = Path().apply {
                moveTo(0f, view.yWater.toFloat())
                var x = 0f
                while (x <= tile.w + 0.5f) {
                    lineTo(x, view.y(scene.horizon.angleAt(view.az(x))))
                    x += 0.5f
                }
                lineTo(tile.w, view.yWater.toFloat()); close()
            }
            drawPath(skyline, cliff)

            if (look.seasonal) drawCliffSeason(view, scene, tile, sky, leaves = layer == Layer.FULL)

            // GFX-03: the path's faint continuation below the cliff line, to the flat horizon (official sunset).
            if (look.belowCliffs) {
                val below = day.path(day.centreCrossing, day.sunset)
                drawPolyline(below.map { Offset(view.x(it.azimuth), view.y(it.elevation)) }, white.copy(alpha = K.PATH_BELOW_ALPHA), pathStroke,
                    PathEffect.dashPathEffect(floatArrayOf(St.DASH_ON, St.DASH_OFF)))
            }

            // DIR-D: the year's crossing points marked above the cliffs (December, the equinoxes, June).
            if (look.direction == Direction.D) {
                for (ref in listOf(scene.december, scene.equinox, scene.june)) {
                    val az = ref.pos(ref.centreCrossing).azimuth
                    val x = view.x(az); val y = view.y(scene.horizon.angleAt(az)) - treeHeight(view) - 2f
                    drawLine(white.copy(alpha = 0.55f), Offset(x, y), Offset(x, y - PalisadesTokens.HorizonCalendar.TICK_LENGTH), 1f)
                }
            }

            // River.
            drawRect(river, Offset(0f, view.yWater.toFloat()), Size(tile.w, tile.h - view.yWater.toFloat()))
            val mirror = Path().apply {
                val yw = view.yWater.toFloat()
                moveTo(0f, yw)
                var x = 0f
                while (x <= tile.w + 0.5f) {
                    lineTo(x, yw + (yw - view.y(scene.horizon.angleAt(view.az(x)))))
                    x += 0.5f
                }
                lineTo(tile.w, yw); close()
            }
            drawPath(mirror, cliff.copy(alpha = K.REFLECTION_ALPHA))
            drawLine(white.copy(alpha = K.WATERLINE_ALPHA), Offset(0f, view.yWater.toFloat()), Offset(tile.w, view.yWater.toFloat()), 0.6f)
            if (look.seasonal) drawRiverSeason(view, scene, tile)

            // GFX-03: the crossing point; after the Sun has gone, a set marker (a half Sun on the cliff line).
            val cx = view.x(crossAz); val cy = view.y(day.skyline(crossAz))
            if (up) {
                drawCircle(white, St.MARKER_RADIUS, Offset(cx, cy), style = Stroke(St.MARKER_STROKE))
            } else {
                val r = St.MARKER_RADIUS + 0.6f
                drawArc(sunColor, 180f, 180f, true, Offset(cx - r, cy - r), Size(2 * r, 2 * r))
            }

            // TXT-01: "Behind the Palisades 4:05 · Sunset 4:28", the longest form that fits.
            drawTimes(scene, tile, measurer, white)
        }
    }
}

private fun treeHeight(view: View) =
    (PalisadesTokens.Terrain.TREE_LINE_DEG * view.sy).toFloat().coerceIn(Dec.TREE_MIN_EPX, Dec.TREE_MAX_EPX)

/** A colour a little lighter or darker (t in -1..1). */
private fun tone(c: Color, t: Float) = if (t >= 0) mix(c, Color.White, t) else mix(c, Color.Black, -t)

/**
 * SEA-01..SEA-03 on the cliffs, drawn as a distant forest rather than icons: a dense fringe of small,
 * irregular crowns along the cliff top (bare twigs in winter, leafing out pale green, deep green,
 * muted fall colours, then bare again), snow dusting the ridge and lying along ledges, and a few
 * falling leaves. Colours are hazed toward the sky, as at 2 km.
 */
private fun DrawScope.drawCliffSeason(view: View, scene: TileScene, tile: TileSize, sky: Color, leaves: Boolean) {
    val s = scene.season
    val c = PalisadesTokens.SeasonColors
    val h = treeHeight(view)
    fun haze(col: Color) = mix(col, sky, Dec.HAZE)
    fun ridge(x: Float) = view.y(scene.horizon.angleAt(view.az(x)))

    // Snow first: a dusting along the ridge sits under the trees.
    val snow = haze(argb(c.SNOW))
    if (s.snow > 0.02f) drawSnow(view, scene, tile, snow, s.snow)

    // Crowns at fixed azimuths: index i is a whole number of spacings from azimuth 0.
    val spacingDeg = Dec.CROWN_SPACING_EPX / view.sx
    val first = kotlin.math.floor(view.az(-3f) / spacingDeg).toInt()
    val last = kotlin.math.ceil(view.az(tile.w + 3f) / spacingDeg).toInt()

    // Bare trees: a faint mass of twigs, then fine trunks and twigs, fading out as leaves fill in.
    val bareAlpha = (1f - s.canopy * 0.9f).coerceIn(0f, 1f)
    if (bareAlpha > 0.02f) {
        val bare = haze(argb(c.BARE_TREE))
        val mass = Path().apply {
            moveTo(-1f, ridge(-1f))
            var x = -1f
            while (x <= tile.w + 1f) { lineTo(x, ridge(x) - h * (0.45f + 0.2f * hash01((x * 2).toInt(), 20))); x += 0.5f }
            var xb = tile.w + 1f
            while (xb >= -1f) { lineTo(xb, ridge(xb) + 0.3f); xb -= 0.5f }
            close()
        }
        drawPath(mass, bare.copy(alpha = Dec.TWIG_MASS_ALPHA * bareAlpha))
        for (i in first..last) {
            val x = view.x((i + (hash01(i, 1) - 0.5f) * 0.8f) * spacingDeg)
            val base = view.y(scene.horizon.angleAt(view.az(x))) + 0.3f
            val th = h * (0.7f + 0.3f * hash01(i, 2))
            val col = tone(bare, (hash01(i, 21) - 0.5f) * 0.3f).copy(alpha = 0.85f * bareAlpha)
            val lean = (hash01(i, 22) - 0.5f) * 0.5f
            val top = Offset(x + lean, base - th)
            drawLine(col, Offset(x, base), top, Dec.TRUNK_EPX)
            for (k in 0 until 3) {
                val f = 0.45f + 0.18f * k
                val from = Offset(x + lean * f, base - th * f)
                val side = if ((i + k) % 2 == 0) 1f else -1f
                val len = th * (0.28f + 0.12f * hash01(i * 3 + k, 23))
                drawLine(col, from, Offset(from.x + side * len * 0.55f, from.y - len * 0.85f), Dec.TWIG_EPX)
            }
        }
    }

    // Leaves: crowns of slightly different size and tone; in fall each crown keeps its own colour,
    // turning from green at its own pace.
    if (s.canopy > 0.02f) {
        val green = haze(mix(argb(c.SPRING_GREEN), argb(c.SUMMER_GREEN), s.greenDepth))
        val under = tone(green, -0.25f)
        // A darker understory fills the gaps so the canopy reads as one forest.
        val understory = Path().apply {
            moveTo(-1f, ridge(-1f))
            var x = -1f
            while (x <= tile.w + 1f) { lineTo(x, ridge(x) - h * 0.35f * s.canopy); x += 0.5f }
            var xb = tile.w + 1f
            while (xb >= -1f) { lineTo(xb, ridge(xb) + 0.4f); xb -= 0.5f }
            close()
        }
        drawPath(understory, mix(under, haze(argb(c.FALL[2])), s.fallColor * 0.5f).copy(alpha = s.canopy))
        for (i in first..last) {
            val x = view.x((i + (hash01(i, 1) - 0.5f) * 0.8f) * spacingDeg)
            val base = view.y(scene.horizon.angleAt(view.az(x))) + 0.2f
            val th = h * (0.7f + 0.3f * hash01(i, 2)) * (0.55f + 0.45f * s.canopy)
            val w = Dec.CROWN_WIDTH_MIN_EPX + (Dec.CROWN_WIDTH_MAX_EPX - Dec.CROWN_WIDTH_MIN_EPX) * hash01(i, 24)
            // Each crown turns at its own pace around the stage's fall-colour value.
            val turn = (s.fallColor * 1.6f - 0.6f * hash01(i, 25)).coerceIn(0f, 1f)
            val fall = haze(argb(c.FALL[Math.floorMod(i * 7 + (hash01(i, 26) * 3).toInt(), c.FALL.size)]))
            var col = tone(mix(green, fall, turn), (hash01(i, 27) - 0.5f) * 2f * Dec.CROWN_TONE_JITTER)
            // Leaf-out and leaf drop: crowns fill in (or thin out) one by one.
            val present = s.canopy >= hash01(i, 28) * 0.85f
            if (!present) continue
            col = col.copy(alpha = (0.55f + 0.45f * s.canopy))
            val cy = base - th * 0.62f
            drawOval(col, Offset(x - w / 2, cy - th * 0.42f), Size(w, th * 0.84f))
            // A lighter top-left lobe and a darker lower-right one give the crown some roundness.
            drawOval(tone(col, 0.10f).copy(alpha = col.alpha * 0.8f), Offset(x - w * 0.45f, cy - th * 0.42f), Size(w * 0.6f, th * 0.45f))
            drawOval(tone(col, -0.12f).copy(alpha = col.alpha * 0.8f), Offset(x - w * 0.05f, cy - th * 0.05f), Size(w * 0.55f, th * 0.42f))
        }
    }

    if (leaves) drawFallingLeaves(view, scene, tile, sky)
}

/** SEA-01 fall: a few falling leaves in front of the cliffs (the weather app's maple leaf), small and muted. */
private fun DrawScope.drawFallingLeaves(view: View, scene: TileScene, tile: TileSize, sky: Color) {
    val s = scene.season
    val c = PalisadesTokens.SeasonColors
    fun haze(col: Color) = mix(col, sky, Dec.HAZE)
    fun ridge(x: Float) = view.y(scene.horizon.angleAt(view.az(x)))
    val n = (s.fallingLeaves * Dec.FALLING_LEAVES_MAX).roundToInt()
    for (i in 0 until n) {
        val x = tile.w * (0.12f + 0.76f * hash01(i, 7))
        val top = ridge(x)
        val y = top - 2f + (view.yWater.toFloat() - top) * (0.15f + 0.6f * hash01(i, 8)) -
            PalisadesTokens.Animation.LEAF_DRIFT_EPX * (1f - scene.eased)
        val col = haze(argb(c.FALL[(i * 2 + 1) % c.FALL.size])).copy(alpha = 0.9f)
        val sz = Dec.LEAF_EPX * (0.8f + 0.4f * hash01(i, 9))
        translate(x - sz / 2, y - sz / 2) {
            rotate(-60f + 120f * hash01(i, 10) - PalisadesTokens.Animation.LEAF_TURN_DEG * (1f - scene.eased), pivot = Offset(sz / 2, sz / 2)) {
                scale(sz / 24f, sz / 24f, pivot = Offset.Zero) { drawPath(MAPLE_LEAF, col) }
            }
        }
    }
}

/** SEA-01 winter: snow dusting the ridge, lying in broken lines along two ledges, and paling the foot of the cliffs. */
private fun DrawScope.drawSnow(view: View, scene: TileScene, tile: TileSize, snow: Color, amount: Float) {
    fun ridge(x: Float) = view.y(scene.horizon.angleAt(view.az(x)))
    val yw = view.yWater.toFloat()
    val dust = Path().apply { moveTo(0f, ridge(0f) + 0.5f); var x = 0f; while (x <= tile.w + 0.5f) { lineTo(x, ridge(x) + 0.5f); x += 0.5f } }
    drawPath(dust, snow.copy(alpha = Dec.SNOW_TOP_ALPHA * amount), style = Stroke(0.9f, cap = StrokeCap.Round))
    // Ledges follow the cliff's own shape, at fixed shares of its height, in broken segments.
    for ((li, f) in Dec.SNOW_LEDGES.withIndex()) {
        var x0 = 0f; var seg = 0
        while (x0 < tile.w) {
            val len = Dec.SNOW_SEGMENT_EPX * (0.5f + hash01(seg, 30 + li))
            if (hash01(seg, 40 + li) < amount * 0.5f) {
                val p = Path(); var x = x0; var firstPt = true
                while (x <= x0 + len && x <= tile.w) {
                    val y = ridge(x) + (yw - ridge(x)) * f
                    if (firstPt) p.moveTo(x, y) else p.lineTo(x, y); firstPt = false
                    x += 0.5f
                }
                drawPath(p, snow.copy(alpha = Dec.SNOW_LEDGE_ALPHA * (0.6f + 0.4f * hash01(seg, 60 + li))), style = Stroke(0.6f, cap = StrokeCap.Round))
            }
            x0 += len * (1.4f + hash01(seg, 70 + li)); seg++
        }
    }
    drawRect(snow.copy(alpha = Dec.SNOW_FOOT_ALPHA * amount), Offset(0f, yw - 1.6f), Size(tile.w, 1.6f))
}

/** SEA-01: ice floes in midwinter: flat, irregular plates, smaller toward the far shore, clear of the text. */
private fun DrawScope.drawRiverSeason(view: View, scene: TileScene, tile: TileSize) {
    val ice = scene.season.ice
    if (ice <= 0.02f) return
    val n = (Dec.ICE_FLOES_PER_100EPX * tile.w / 100f).roundToInt()
    val col = argb(PalisadesTokens.SeasonColors.ICE)
    val y0 = view.yWater.toFloat()
    for (i in 0 until n) {
        if (hash01(i, 11) > ice) continue
        val depth = hash01(i, 15)                      // 0 at the far shore, 1 nearer
        val y = y0 + 1.0f + 4.2f * depth
        val w = (1.6f + 3.6f * hash01(i, 12)) * (0.6f + 0.6f * depth)
        val hh = w * (0.18f + 0.1f * hash01(i, 13))
        val x = tile.w * hash01(i, 14)
        val p = Path().apply {
            moveTo(x, y)
            lineTo(x + w * (0.2f + 0.2f * hash01(i, 16)), y - hh)
            lineTo(x + w * (0.75f + 0.2f * hash01(i, 17)), y - hh * (0.7f + 0.3f * hash01(i, 18)))
            lineTo(x + w, y - hh * 0.1f)
            lineTo(x + w * (0.55f + 0.2f * hash01(i, 19)), y + hh * 0.35f)
            close()
        }
        drawPath(p, col.copy(alpha = 0.5f + 0.3f * hash01(i, 31)))
    }
}

private fun DrawScope.drawPolyline(pts: List<Offset>, color: Color, width: Float, effect: PathEffect? = null) {
    if (pts.size < 2) return
    val p = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
    drawPath(p, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
}

private val TIME = DateTimeFormatter.ofPattern("h:mm")

/** TXT-01: the times line, white, Selawik Regular 12 epx at the launcher's label place. */
private fun DrawScope.drawTimes(scene: TileScene, tile: TileSize, measurer: TextMeasurer, white: Color) {
    val behind = TIME.format(scene.day.behindCliffs.atZone(scene.zone))
    val sunset = TIME.format(scene.day.sunset.atZone(scene.zone))
    val candidates = listOf(
        "Behind the Palisades $behind · Sunset $sunset",
        "Palisades $behind · Sunset $sunset",
        "Cliffs $behind · Sunset $sunset",
        "$behind · $sunset",
    )
    // Text is laid out in canvas pixels of this scaled scope: 1 unit = 1 epx, so the font is 12 units.
    val style = TextStyle(color = white, fontFamily = Selawik, fontSize = with(this) { PalisadesTokens.Tile.TEXT_SIZE.toSp() })
    val maxW = tile.w - 2 * PalisadesTokens.Tile.TEXT_X
    val layout = candidates.asSequence().map { measurer.measure(it, style, softWrap = false, maxLines = 1) }
        .firstOrNull { it.size.width <= maxW } ?: measurer.measure(candidates.last(), style, softWrap = false, maxLines = 1)
    val baseline = layout.firstBaseline
    drawText(layout, topLeft = Offset(PalisadesTokens.Tile.TEXT_X, tile.h - PalisadesTokens.Tile.TEXT_BASELINE_FROM_BOTTOM - baseline))
}

/** How (azimuth, elevation) maps onto this tile for this direction and size. */
internal fun viewFor(scene: TileScene, look: Look, tile: TileSize): View {
    val day = scene.day
    val band = if (tile == TileSize.LARGE) PalisadesTokens.Tile.RIVER_BAND_LARGE else PalisadesTokens.Tile.RIVER_BAND
    val yWater = (tile.h - band).toDouble()
    val crossAz = day.pos(day.centreCrossing).azimuth
    return when (look.direction) {
        Direction.A, Direction.C -> {
            val w = PalisadesTokens.FullAfternoon
            val s = tile.w / (w.AZ_TO - w.AZ_FROM)
            View(w.AZ_FROM, s, s, min(yWater, w.TOP_MARGIN + w.EL_MAX * s))
        }
        Direction.B -> {
            val l = PalisadesTokens.LastHours
            val span = when (tile) { TileSize.MEDIUM -> l.AZ_SPAN_MEDIUM; TileSize.WIDE -> l.AZ_SPAN_WIDE; TileSize.LARGE -> l.AZ_SPAN_LARGE }
            val s = tile.w / span
            View(crossAz - l.CROSSING_X * span, s, s, yWater)
        }
        Direction.D -> {
            val c = PalisadesTokens.HorizonCalendar
            val s = tile.w / (c.AZ_TO - c.AZ_FROM)
            View(c.AZ_FROM, s, s * c.VERTICAL_EXAGGERATION, yWater)
        }
    }
}

/** GFX-02: where today's drawn path starts for this direction. */
fun pathStart(day: SunDay, direction: Direction): Instant = when (direction) {
    Direction.A, Direction.C, Direction.D -> day.solarNoon
    Direction.B -> day.behindCliffs.minusSeconds((PalisadesTokens.LastHours.HOURS * 3600).toLong())
}

/** GFX-04's dot radius in epx for this size. */
fun dotRadius(tile: TileSize): Float = if (tile == TileSize.LARGE) St.SUN_RADIUS_LARGE else St.SUN_RADIUS

/**
 * ANI-01: the Sun dot's glide from [from] to [to] in tile epx, a point a minute (plus both ends),
 * for the launcher to move the dot along between [Layer.BACK] and [Layer.FRONT]. Empty when the
 * dot isn't drawn at [to].
 */
fun dotTrack(scene: TileScene, look: Look, tile: TileSize, from: Instant?, to: Instant): List<DotPoint> {
    if (!scene.live || !scene.sunUp(to)) return emptyList()
    val view = viewFor(scene, look, tile)
    val start = from?.takeIf { it.isBefore(to) && scene.sunUp(it) } ?: to
    val times = buildList {
        add(start)
        var t = start.plusSeconds(60 - start.epochSecond % 60)
        while (t.isBefore(to)) { add(t); t = t.plusSeconds(60) }
        if (start != to) add(to)
    }
    return times.map { t -> scene.day.pos(t).let { p -> DotPoint(t, view.x(p.azimuth), view.y(p.elevation)) } }
}
