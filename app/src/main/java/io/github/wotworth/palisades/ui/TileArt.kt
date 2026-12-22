package io.github.wotworth.palisades.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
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
import io.github.wotworth.palisades.PalisadesTokens.Light as L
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

/**
 * The colours the picture is drawn in. [ACCENT] is version 1 (Chris, 13 Dec): the tile colour as the
 * sky, everything else shades of it. [NATURAL] is version 2: a blue sky that changes through the day,
 * the Palisades' own rock, real foliage and water colours, lit by where the Sun is (NaturalArt.kt).
 */
enum class Palette { ACCENT, NATURAL }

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
    val palette: Palette = Palette.ACCENT,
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
    /** ANI-01, version 2's glide: the moment this picture of it shows (its light and Sun), in place of the eased clock. */
    val frameTime: Instant? = null,
    /** SKY-01, a glide's picture: the moment of the picture before, so the stars are drawn trailing from there. */
    val trailFrom: Instant? = null,
) {
    /** Ease-out (cubic): quick start, gentle stop. */
    val eased: Float get() = 1f - (1f - progress.coerceIn(0f, 1f)).let { it * it * it }
    /** Where the Sun dot is drawn: gliding from the last refresh's time to now. */
    val dotTime: Instant get() = frameTime?.takeIf { progress < 1f } ?: animFrom?.takeIf { progress < 1f }?.let { Instant.ofEpochMilli(it.toEpochMilli() + ((now.toEpochMilli() - it.toEpochMilli()) * eased).toLong()) } ?: now
    val season: SeasonLook = SeasonLook.of(day.date)
    val zone: ZoneId = day.zone
    /** GFX-04: the Sun is drawn (and the crossing is a ring, not a set marker) at [t]: any time today before it goes behind the cliffs. */
    fun sunUp(t: Instant): Boolean = !live || (!t.isBefore(day.date.atStartOfDay(zone).toInstant()) && t.isBefore(day.behindCliffs))

    /** The same scene at another moment; ANI-01: gliding there from [from], [progress] of the way. */
    fun at(now: Instant, from: Instant? = null, progress: Float = 1f, frameTime: Instant? = null, trailFrom: Instant? = null) =
        TileScene(day, now, horizon, june, december, equinox, accent, from, progress, live, frameTime, trailFrom)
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

internal fun mix(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha + (b.alpha - a.alpha) * t,
)

internal fun argb(v: Long) = Color(v.toInt())

/** A tiny stable hash in [0, 1) for scattering decorations at fixed places. */
internal fun hash01(i: Int, salt: Int): Float {
    var h = (i.toLong() * 374761393L + salt * 668265263L + Dec.SEED * 2246822519L) and 0xFFFFFFFFL
    h = ((h xor (h ushr 13)) * 1274126177L) and 0xFFFFFFFFL
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF).toFloat() / 0x1000000
}

/**
 * GFX-01..GFX-08, SEA-01..SEA-05: draws the tile. All sizes are in epx and scaled by the pixels per epx
 * of this canvas, so the same code draws the launcher's tile at any screen size. [land] is version 2's
 * cliffs and river worked out earlier ([naturalLand]), for the glide's pictures.
 */
fun DrawScope.drawPalisadesTile(scene: TileScene, look: Look, tile: TileSize, measurer: TextMeasurer, layer: Layer = Layer.FULL, land: ImageBitmap? = null) {
    if (look.palette == Palette.NATURAL) { drawNaturalTile(scene, look, tile, measurer, layer, land); return }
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
    val cliff = mix(sky, Color.Black, L.CLIFF_DARKEN)
    val white = argb(K.TEXT)
    val sunColor = argb(K.SUN)
    val glowColor = argb(L.GLOW)
    val skyTop = mix(sky, Color.Black, L.SKY_TOP_DARKEN)
    val skyLow = mix(sky, Color.White, L.SKY_HORIZON_LIGHTEN)

    // Where the light comes from: the Sun while it's up, otherwise the place it went down.
    val t = scene.dotTime
    val up = scene.sunUp(t)
    val sunVisible = up && scene.live && t.isBefore(day.behindCliffs)
    val sunPos = day.pos(t)
    val glowAz = if (sunVisible) sunPos.azimuth else crossAz
    val glowEl = if (sunVisible) sunPos.elevation else day.skyline(crossAz)
    val glow = (1f - ((glowEl - L.GLOW_FULL_EL) / (L.GLOW_FADE_EL - L.GLOW_FULL_EL)).toFloat().coerceIn(0f, 1f)).coerceAtLeast(L.GLOW_MIN)

    scale(u, u, pivot = Offset.Zero) {
        clipRect(0f, 0f, tile.w, tile.h) {
            val yw = view.yWater.toFloat()
            val gx = view.x(glowAz); val gy = view.y(glowEl)
            if (back) {
                // The sky: darker overhead, lighter toward the horizon, warm around the Sun.
                drawRect(Brush.verticalGradient(0f to skyTop, 1f to skyLow, startY = 0f, endY = yw), Offset.Zero, Size(tile.w, yw))
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 1f to glowColor.copy(alpha = L.HORIZON_BAND_ALPHA * glow),
                    startY = yw - tile.h * L.HORIZON_BAND, endY = yw), Offset(0f, yw - tile.h * L.HORIZON_BAND), Size(tile.w, tile.h * L.HORIZON_BAND))
                drawRect(Brush.radialGradient(0f to glowColor.copy(alpha = L.GLOW_ALPHA * glow), 0.45f to glowColor.copy(alpha = L.GLOW_ALPHA * glow * 0.3f), 1f to Color.Transparent,
                    center = Offset(gx, gy), radius = tile.w * L.GLOW_RADIUS), Offset.Zero, Size(tile.w, yw))
            }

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

            // GFX-04: the Sun while it is up, glowing, drawn before the cliffs so it sinks behind them.
            if (layer == Layer.FULL && up && scene.live) drawSunDot(Offset(view.x(sunPos.azimuth), view.y(sunPos.elevation)), dotRadius(tile))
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
            // A backlit silhouette: darker at the foot, hazier where the skyline is farther away.
            drawPath(skyline, Brush.verticalGradient(0f to cliff, 1f to mix(cliff, Color.Black, 0.25f), startY = yw - (yw - view.y(5.5)), endY = yw))
            drawCliffHaze(view, scene, tile, skyLow)
            drawCliffSeams(view, scene, tile)

            if (look.seasonal) drawCliffSeason(view, scene, tile, sky, cliff, leaves = layer == Layer.FULL)
            // Backlight: the treetops (or the bare ridge) catch the light near the Sun.
            drawRim(view, scene, tile, look.seasonal, glowAz, glow, glowColor)

            // GFX-03: the path's faint continuation below the cliff line, to the flat horizon (official sunset).
            if (look.belowCliffs) {
                val below = day.path(day.centreCrossing, day.sunset)
                drawPolyline(below.map { Offset(view.x(it.azimuth), view.y(it.elevation)) }, white.copy(alpha = K.PATH_BELOW_ALPHA), pathStroke,
                    PathEffect.dashPathEffect(floatArrayOf(St.DASH_ON, St.DASH_OFF)))
            }

            // DIR-D's tick marks for the year's crossing points were removed (Chris, 13 Dec).

            // The river: dark under the far shore, reflecting the sky nearer; the cliffs mirrored and fading;
            // faint ripples; a glitter path under the Sun while it shines on the water.
            val waterFar = mix(skyLow, Color.Black, L.WATER_FAR_DARKEN)
            val waterNear = mix(mix(skyLow, glowColor, 0.15f * glow), Color.Black, L.WATER_NEAR_DARKEN)
            drawRect(Brush.verticalGradient(0f to waterFar, 1f to waterNear, startY = yw, endY = tile.h), Offset(0f, yw), Size(tile.w, tile.h - yw))
            val mirror = Path().apply {
                moveTo(0f, yw)
                var x = 0f
                while (x <= tile.w + 0.5f) {
                    lineTo(x, yw + (yw - view.y(scene.horizon.angleAt(view.az(x)) + PalisadesTokens.Terrain.TREE_LINE_DEG)) * 0.8f)
                    x += 0.5f
                }
                lineTo(tile.w, yw); close()
            }
            val mirrorDepth = (yw - view.y(6.5)) * 0.8f
            drawPath(mirror, Brush.verticalGradient(0f to cliff.copy(alpha = L.REFLECTION_ALPHA), 1f to cliff.copy(alpha = 0f), startY = yw, endY = yw + mirrorDepth))
            drawRipples(tile, yw, white)
            if (sunVisible) drawGlitter(tile, yw, gx, glow, glowColor)
            drawLine(white.copy(alpha = K.WATERLINE_ALPHA), Offset(0f, yw), Offset(tile.w, yw), 0.5f)
            if (look.seasonal) drawRiverSeason(view, scene, tile)

            // GFX-03: the crossing point; after the Sun has gone, a set marker (a half Sun on the cliff line).
            // Chris, 22 Dec: no ring until the Sun is in the picture.
            val cx = view.x(crossAz); val cy = view.y(day.skyline(crossAz))
            val morning = beforeSunIn(scene, view, tile, t)
            if (up) {
                if (!morning) drawCircle(white, St.MARKER_RADIUS, Offset(cx, cy), style = Stroke(St.MARKER_STROKE))
            } else {
                val r = St.MARKER_RADIUS + 0.6f
                drawArc(sunColor, 180f, 180f, true, Offset(cx - r, cy - r), Size(2 * r, 2 * r))
            }

            // TXT-01: "Behind the Palisades 4:05 · Sunset 4:28", the longest form that fits; in the morning, sunrise first.
            drawTimes(scene, tile, measurer, white, morning)
        }
    }
}

/** GFX-04: the Sun dot with a soft halo (Light.HALO_*); the launcher draws the same while gliding. */
fun DrawScope.drawSunDot(c: Offset, r: Float) {
    val sun = argb(K.SUN)
    drawCircle(Brush.radialGradient(0f to sun.copy(alpha = L.HALO_ALPHA), 0.35f to sun.copy(alpha = L.HALO_ALPHA * 0.45f), 1f to Color.Transparent,
        center = c, radius = r * L.HALO_RADIUS), r * L.HALO_RADIUS, c)
    drawCircle(sun, r, c)
}

/** The haze of distance on the cliffs: columns lean toward the horizon sky the farther away the skyline is. */
private fun DrawScope.drawCliffHaze(view: View, scene: TileScene, tile: TileSize, skyLow: Color) {
    val yw = view.yWater.toFloat()
    var x = 0f
    while (x < tile.w) {
        val az = view.az(x + 0.25f)
        val d = scene.horizon.distanceAt(az)
        val f = ((d - L.CLIFF_HAZE_NEAR_M) / (L.CLIFF_HAZE_FAR_M - L.CLIFF_HAZE_NEAR_M)).toFloat().coerceIn(0f, 1f) * L.CLIFF_HAZE_MAX
        if (f > 0.01f) {
            val top = view.y(scene.horizon.angleAt(az))
            drawRect(Brush.verticalGradient(0f to skyLow.copy(alpha = f), 1f to skyLow.copy(alpha = f * 0.3f), startY = top, endY = yw),
                Offset(x, top), Size(0.55f, yw - top))
        }
        x += 0.5f
    }
}

/** Backlight along the top of the trees (or the ridge), strongest near the Sun's azimuth. */
private fun DrawScope.drawRim(view: View, scene: TileScene, tile: TileSize, trees: Boolean, glowAz: Double, glow: Float, glowColor: Color) {
    val h = if (trees) treeHeight(view) * 0.72f else 0f
    var x = 0f
    while (x < tile.w) {
        val az = view.az(x + 0.25f)
        val a = (L.RIM_ALPHA * glow * kotlin.math.exp(-kotlin.math.abs(az - glowAz) / L.RIM_REACH_DEG)).toFloat()
        if (a > 0.02f) {
            val top = view.y(scene.horizon.angleAt(az)) - h * (0.85f + 0.3f * hash01((x * 2).toInt(), 61))
            drawRect(glowColor.copy(alpha = a), Offset(x, top), Size(0.55f, L.RIM_EPX))
        }
        x += 0.5f
    }
}

/** Faint horizontal ripples across the water, closer together toward the far shore. */
private fun DrawScope.drawRipples(tile: TileSize, yw: Float, white: Color) {
    var y = yw + 1.2f; var k = 0
    while (y < tile.h) {
        val x0 = tile.w * hash01(k, 71) * 0.5f
        val len = tile.w * (0.3f + 0.5f * hash01(k, 72))
        drawLine(white.copy(alpha = L.RIPPLE_ALPHA * (0.5f + hash01(k, 73))), Offset(x0, y), Offset(x0 + len, y), 0.3f)
        y += 0.8f + (y - yw) * 0.12f; k++
    }
}

/** The glitter path: short bright dashes in a column under the Sun, widening toward the viewer. */
internal fun DrawScope.drawGlitter(tile: TileSize, yw: Float, gx: Float, glow: Float, glowColor: Color) {
    val bright = mix(glowColor, Color.White, 0.5f)
    var y = yw + 0.8f; var k = 0
    while (y < tile.h) {
        val f = (y - yw) / (tile.h - yw)
        val spread = 1.2f + 9f * f
        val n = 1 + (f * 3).toInt()
        for (j in 0 until n) {
            val dx = (hash01(k * 5 + j, 81) - 0.5f) * 2f * spread
            val w = (0.6f + 2.4f * hash01(k * 5 + j, 82)) * (0.6f + f)
            val a = L.GLITTER_ALPHA * glow * (1f - 0.6f * f) * (0.4f + 0.6f * hash01(k * 5 + j, 83))
            drawLine(bright.copy(alpha = a), Offset(gx + dx - w / 2, y), Offset(gx + dx + w / 2, y), 0.35f + 0.25f * f)
        }
        y += L.GLITTER_STEP * (0.7f + 0.6f * f); k++
    }
}

/** The drawn trees: TER-07's tree line on this view, times [treeScale], clamped in epx. */
internal fun treeHeight(view: View, treeScale: Float = drawScale) =
    (PalisadesTokens.Terrain.TREE_LINE_DEG * view.sy * treeScale).toFloat().coerceIn(Dec.TREE_MIN_EPX, Dec.TREE_MAX_EPX * treeScale)

/** Mockup comparisons only: design d's vertical stretch (normally HorizonCalendar.VERTICAL_EXAGGERATION). */
@Volatile var verticalStretch: Double = PalisadesTokens.HorizonCalendar.VERTICAL_EXAGGERATION

/** Mockup comparisons only: draw the trees this many times their true height (normally [Dec.TREE_DRAW_SCALE]). */
@Volatile var drawScale: Float = Dec.TREE_DRAW_SCALE

/** A colour a little lighter or darker (t in -1..1). */
internal fun tone(c: Color, t: Float) = if (t >= 0) mix(c, Color.White, t) else mix(c, Color.Black, -t)

/** Smooth value noise in [0, 1) along one axis: [u] in feature-size units, fixed for a given [salt]. */
internal fun vnoise(u: Float, salt: Int): Float {
    val i = kotlin.math.floor(u).toInt()
    val f = u - i
    val t = f * f * (3 - 2 * f)
    val a = hash01(i, salt); val b = hash01(i + 1, salt)
    return a + (b - a) * t
}

internal fun smooth01(v: Float): Float { val x = v.coerceIn(0f, 1f); return x * x * (3 - 2 * x) }

internal fun mix01(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * SEA-01..SEA-03 on the cliff top (Chris, 11 Dec: snow on the trees in winter, fall colours in the fall,
 * pink and light green tips in spring, full green in summer; "more professional"). The forest is one
 * continuous edge drawn as thin vertical strips at fixed azimuths, so it never shifts from day to day:
 * an irregular top from smooth noise (crowns) plus a little fine texture (twigs), each strip a body
 * colour and a lighter tip. Trees leaf out, turn and drop their leaves in patches, not one by one.
 * Colours are muted and hazed toward the sky, as a forest looks from 2 km.
 */
private fun DrawScope.drawCliffSeason(view: View, scene: TileScene, tile: TileSize, sky: Color, cliff: Color, leaves: Boolean) {
    val s = scene.season
    val c = PalisadesTokens.SeasonColors
    val h = treeHeight(view)
    fun haze(col: Color) = mix(col, sky, Dec.HAZE)
    // Feature sizes in degrees of azimuth (from epx on this tile), so the pattern is pinned to the view.
    val stripDeg = Dec.STRIP_EPX / view.sx
    val crownDeg = Dec.CROWN_EPX / view.sx
    val patchDeg = Dec.PATCH_EPX / view.sx
    val first = kotlin.math.floor(view.az(-2f) / stripDeg).toInt()
    val last = kotlin.math.ceil(view.az(tile.w + 2f) / stripDeg).toInt()
    val bare0 = argb(c.BARE_TREE)
    val green0 = mix(argb(c.SPRING_GREEN), argb(c.SUMMER_GREEN), s.greenDepth)
    val snow0 = argb(c.SNOW)
    val w = Dec.STRIP_EPX * 1.2f

    val yw = view.yWater.toFloat()
    val shade = mix(cliff, Color.Black, 0.15f)

    for (i in first..last) {
        val az = i * stripDeg
        val x = view.x(az)
        val ridge = view.y(scene.horizon.angleAt(az))
        val uC = (az / crownDeg).toFloat(); val uP = (az / patchDeg).toFloat()

        // This patch of forest: how far its leaves are out, and how far they have turned.
        val leaf = smooth01((s.canopy - 0.75f * vnoise(uP, 3)) / 0.25f)
        val turn = smooth01(s.fallColor * 1.5f - 0.5f * vnoise(uP, 5))

        // The top edge: crowns, plus fine twiggy texture that smooths out as the leaves come.
        val fine = mix01(Dec.BARE_TEXTURE, Dec.LEAF_TEXTURE, leaf)
        val hh = h * (0.58f + 0.3f * vnoise(uC, 1) + fine * (hash01(i, 2) - 0.5f) * 2f)
        val top = ridge - hh

        // Colours: bare twigs, green, or this tree's fall colour; each strip a touch lighter or darker.
        val jitter = (hash01(i, 4) - 0.5f) * Dec.STRIP_TONE_JITTER + (vnoise(uC, 6) - 0.5f) * 2f * Dec.STRIP_TONE_JITTER
        // Fall: neighbouring trees blend from one palette colour to the next, without hard steps.
        val fk = vnoise((az / (Dec.FALL_TREE_EPX / view.sx)).toFloat(), 7) * (c.FALL.size - 1)
        val fall = mix(argb(c.FALL[fk.toInt()]), argb(c.FALL[minOf(fk.toInt() + 1, c.FALL.size - 1)]), fk - fk.toInt())
        val foliage = mix(green0, fall, turn)
        var body = tone(mix(bare0, foliage, leaf), jitter)
        var tip = tone(body, Dec.TIP_LIGHTEN)

        // Spring: light green tips as the buds break, and pink ones where trees blossom.
        if (s.tips > 0.01f) tip = mix(tip, argb(c.SPRING_TIP_GREEN), s.tips * (0.55f + 0.45f * hash01(i, 8)))
        if (s.blossom > 0.01f) {
            val pink = smooth01((vnoise(uC * 0.6f, 9) - (1f - Dec.BLOSSOM_SHARE)) / 0.08f)
            if (pink > 0f) tip = mix(tip, argb(c.BLOSSOM_PINK), s.blossom * pink * (0.7f + 0.3f * hash01(i, 10)))
        }
        // Winter: snow on the trees, heaviest on the tops, in patches.
        val sn = if (s.snow > 0.01f) s.snow * (0.7f + 0.3f * vnoise(uP * 1.7f, 11)) else 0f
        if (sn > 0f) {
            tip = mix(tip, snow0, sn * Dec.SNOW_ON_TIPS)
            body = mix(body, snow0, sn * Dec.SNOW_ON_BODY)
            // Snow lying on the cliff top under the trees: bright at the top, fading down the rock.
            // Patchy: deep drifts in places, a thin dusting in others.
            val ledge = Dec.SNOW_LEDGE_EPX * (0.25f + 0.75f * vnoise(uC * 0.9f, 12) * (0.7f + 0.3f * hash01(i, 13)))
            val a = Dec.SNOW_LEDGE_ALPHA * sn
            val snowLit = mix(snow0, sky, Dec.SNOW_HAZE)
            drawRect(snowLit.copy(alpha = a), Offset(x - w / 2, ridge), Size(w, ledge * 0.4f))
            drawRect(snowLit.copy(alpha = a * 0.6f), Offset(x - w / 2, ridge + ledge * 0.4f), Size(w, ledge * 0.3f))
            drawRect(snowLit.copy(alpha = a * 0.25f), Offset(x - w / 2, ridge + ledge * 0.7f), Size(w, ledge * 0.3f))
        }
        drawRect(haze(body), Offset(x - w / 2, top), Size(w, ridge - top + 0.6f))
        // The tips are nearer the light and catch less haze, so spring colour and snow read at tile size;
        // snow covers more of the tree and keeps less haze still.
        val tipShare = Dec.TIP_SHARE + (Dec.SNOW_TIP_SHARE - Dec.TIP_SHARE) * sn
        val tipHaze = Dec.HAZE * 0.5f + (Dec.SNOW_HAZE - Dec.HAZE * 0.5f) * sn
        drawRect(mix(tip, sky, tipHaze), Offset(x - w / 2, top), Size(w, hh * tipShare))

        // The wooded slope at the foot of the cliffs, along the far shore, in the cliffs' shade.
        val ridgeDeg = scene.horizon.angleAt(az)
        val slopeDeg = (ridgeDeg * Dec.SHORE_SHARE * (0.75f + 0.5f * vnoise(uP * 0.8f, 14)))
            .coerceAtLeast(Dec.SHORE_MIN_DEG.toDouble()).coerceAtMost(maxOf(ridgeDeg * 0.8, 0.0))
        if (slopeDeg > 0.05) {
            val crown = h * (0.5f + 0.9f * vnoise(uC * 1.1f, 15) + fine * (hash01(i, 16) - 0.5f) * 2f)
            val sTop = view.y(slopeDeg) - crown * 0.5f
            if (sTop < yw) {
                // Smoother than the skyline's strips (no strip-to-strip jitter), so the slope reads as a
                // wooded mass, lit at the top and darker toward the water.
                val smooth = tone(mix(bare0, foliage, leaf), (vnoise(uC, 6) - 0.5f) * 2f * Dec.STRIP_TONE_JITTER)
                val sBody = if (sn > 0f) mix(smooth, snow0, sn * Dec.SNOW_ON_BODY) else smooth
                val top0 = mix(mix(tip, shade, Dec.SHORE_SHADE * 0.6f), sky, tipHaze)
                val mid = haze(mix(sBody, shade, Dec.SHORE_SHADE))
                val foot = mix(mid, shade, Dec.SHORE_FOOT_SHADE)
                val tipH = crown * tipShare
                drawRect(top0, Offset(x - w / 2, sTop), Size(w, tipH))
                drawRect(Brush.verticalGradient(0f to mid, 1f to foot, startY = sTop + tipH, endY = yw), Offset(x - w / 2, sTop + tipH), Size(w, (yw - sTop - tipH).coerceAtLeast(0f)))
            }
        }
    }

    // Snow on the ground at the foot of the cliffs, showing between the bare trees.
    if (s.snow > 0.02f) {
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 1f to haze(snow0).copy(alpha = Dec.SNOW_FOOT_ALPHA * s.snow), startY = yw - Dec.SNOW_FOOT_EPX, endY = yw),
            Offset(0f, yw - Dec.SNOW_FOOT_EPX), Size(tile.w, Dec.SNOW_FOOT_EPX),
        )
    }

    if (leaves) drawFallingLeaves(view, scene, tile, sky)
}

/** SEA-01 fall: a few falling leaves in front of the cliffs, tiny specks of the fall colours. */
internal fun DrawScope.drawFallingLeaves(view: View, scene: TileScene, tile: TileSize, sky: Color, shade: Float = 0f) {
    val s = scene.season
    val c = PalisadesTokens.SeasonColors
    fun ridge(x: Float) = view.y(scene.horizon.angleAt(view.az(x)))
    val n = (s.fallingLeaves * Dec.FALLING_LEAVES_MAX).roundToInt()
    for (i in 0 until n) {
        val x = tile.w * (0.12f + 0.76f * hash01(i, 7))
        val top = ridge(x)
        val y = top + 1.5f + (view.yWater.toFloat() - top) * (0.1f + 0.55f * hash01(i, 8)) -
            PalisadesTokens.Animation.LEAF_DRIFT_EPX * (1f - scene.eased)
        val col = mix(argb(c.FALL[(i * 2 + 1) % c.FALL.size]), sky, Dec.HAZE).copy(alpha = 0.9f)
        val lw = Dec.LEAF_EPX * (0.8f + 0.4f * hash01(i, 9))
        rotate(-50f + 100f * hash01(i, 10) - PalisadesTokens.Animation.LEAF_TURN_DEG * (1f - scene.eased), pivot = Offset(x, y)) {
            if (shade <= 0f) drawOval(col, Offset(x - lw / 2, y - lw * 0.3f), Size(lw, lw * 0.6f))
            // Version 2: lit from above and soft at the edge, rather than one flat colour.
            else drawOval(Brush.linearGradient(listOf(tone(col, shade), tone(col, -shade)), Offset(x, y - lw * 0.3f), Offset(x, y + lw * 0.3f)), Offset(x - lw / 2, y - lw * 0.3f), Size(lw, lw * 0.6f))
        }
    }
}

/** SEA-01: ice in midwinter: thin pale slivers lying flat on the water, smaller toward the far shore. */
private fun DrawScope.drawRiverSeason(view: View, scene: TileScene, tile: TileSize) {
    val ice = scene.season.ice
    if (ice <= 0.02f) return
    val n = (Dec.ICE_FLOES_PER_100EPX * tile.w / 100f).roundToInt()
    val col = argb(PalisadesTokens.SeasonColors.ICE)
    val y0 = view.yWater.toFloat()
    for (i in 0 until n) {
        if (hash01(i, 11) > ice) continue
        val depth = hash01(i, 15)                      // 0 at the far shore, 1 nearer
        val y = y0 + 1.2f + 4.0f * depth
        val len = (2.0f + 5.0f * hash01(i, 12)) * (0.55f + 0.6f * depth)
        val th = (0.3f + 0.25f * hash01(i, 13)) * (0.7f + 0.5f * depth)
        val x = tile.w * hash01(i, 14)
        drawRoundRect(col.copy(alpha = 0.32f + 0.3f * hash01(i, 31)), Offset(x, y - th / 2), Size(len, th), CornerRadius(th / 2, th / 2))
    }
}

/** The cliff face's columns: faint vertical seams at fixed azimuths, from below the trees partway down. */
private fun DrawScope.drawCliffSeams(view: View, scene: TileScene, tile: TileSize) {
    val stepDeg = Dec.SEAM_SPACING_EPX / view.sx
    val first = kotlin.math.floor(view.az(0f) / stepDeg).toInt()
    val last = kotlin.math.ceil(view.az(tile.w) / stepDeg).toInt()
    val yw = view.yWater.toFloat()
    for (i in first..last) {
        val az = (i + (hash01(i, 50) - 0.5f) * 0.6f) * stepDeg
        val x = view.x(az)
        val top = view.y(scene.horizon.angleAt(az)) + 0.8f
        val len = (yw - top) * (0.35f + 0.4f * hash01(i, 51))
        val light = hash01(i, 52) < 0.5f
        drawLine((if (light) Color.White else Color.Black).copy(alpha = if (light) Dec.SEAM_LIGHT_ALPHA else Dec.SEAM_DARK_ALPHA),
            Offset(x, top), Offset(x, top + len), Dec.SEAM_EPX)
    }
}

internal fun DrawScope.drawPolyline(pts: List<Offset>, color: Color, width: Float, effect: PathEffect? = null) {
    if (pts.size < 2) return
    val p = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
    drawPath(p, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
}

private val TIME = DateTimeFormatter.ofPattern("h:mm")

/**
 * GFX-03 (Chris, 22 Dec, his 3): the first moment today the Sun's centre is inside the picture ([view] on [tile]), the
 * minute it comes in; [SunDay.behindCliffs] if it never does. Until then (the night before dawn and the morning, the
 * Sun behind the viewer) the crossing ring is not drawn and the text line starts with sunrise.
 */
internal fun sunEnters(day: SunDay, view: View, tile: TileSize): Instant = synchronized(entersCache) {
    val key = listOf(day.date, view.azFrom, view.sx, view.sy, view.yWater, tile)
    entersCache.getOrPut(key) {
        var t = day.sunrise
        var found: Instant? = null
        while (t.isBefore(day.behindCliffs)) {
            val p = day.pos(t)
            val x = view.x(p.azimuth); val y = view.y(p.elevation)
            if (x in 0f..tile.w && y in 0f..view.yWater.toFloat()) { found = t; break }
            t = t.plusSeconds(60)
        }
        if (entersCache.size > 32) entersCache.clear()
        found ?: day.behindCliffs
    }
}
private val entersCache = HashMap<List<Any>, Instant>()

/** GFX-03, Chris's 3 (22 Dec): live, today, and the Sun not yet in the picture at [t]. */
internal fun beforeSunIn(scene: TileScene, view: View, tile: TileSize, t: Instant): Boolean =
    scene.live && scene.sunUp(t) && t.isBefore(sunEnters(scene.day, view, tile))

/**
 * TXT-01: the times line, white, Selawik Regular 12 epx at the launcher's label place. [morning] (Chris, 22 Dec, his 2):
 * before the Sun is in the picture, "Sunrise 7:17 · Behind the Palisades 4:04"; otherwise "... · Sunset 4:31".
 */
internal fun DrawScope.drawTimes(scene: TileScene, tile: TileSize, measurer: TextMeasurer, white: Color, morning: Boolean = false) {
    val behind = TIME.format(scene.day.behindCliffs.atZone(scene.zone))
    val sunset = TIME.format(scene.day.sunset.atZone(scene.zone))
    val sunrise = TIME.format(scene.day.sunrise.atZone(scene.zone))
    val candidates = if (morning) listOf(
        "Sunrise $sunrise · Behind the Palisades $behind",
        "Sunrise $sunrise · Palisades $behind",
        "Sunrise $sunrise · Cliffs $behind",
        "$sunrise · $behind",
    ) else listOf(
        "Behind the Palisades $behind · Sunset $sunset",
        "Palisades $behind · Sunset $sunset",
        "Cliffs $behind · Sunset $sunset",
        "$behind · $sunset",
    )
    // Text is laid out in canvas pixels of this scaled scope: 1 unit = 1 epx, so the font is 12 units.
    // A soft shadow keeps the line legible over the glitter and reflections.
    val style = TextStyle(color = white, fontFamily = Selawik, fontSize = with(this) { PalisadesTokens.Tile.TEXT_SIZE.toSp() },
        shadow = Shadow(Color.Black.copy(alpha = L.TEXT_SHADOW_ALPHA), Offset(0f, 0.5f), L.TEXT_SHADOW_BLUR))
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
            View(c.AZ_FROM, s, s * verticalStretch, yWater)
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
