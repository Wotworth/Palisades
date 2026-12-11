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
            Direction.D -> Look(d, belowCliffs = false, solsticePaths = false, paletteShift = true)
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
) {
    val season: SeasonLook = SeasonLook.of(day.date)
    val zone: ZoneId = day.zone
}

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
private class View(val azFrom: Double, val sx: Double, val sy: Double, val yWater: Double) {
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
fun DrawScope.drawPalisadesTile(scene: TileScene, look: Look, tile: TileSize, measurer: TextMeasurer) {
    val u = size.width / tile.w
    val day = scene.day
    val season = scene.season
    val band = if (tile == TileSize.LARGE) PalisadesTokens.Tile.RIVER_BAND_LARGE else PalisadesTokens.Tile.RIVER_BAND
    val yWater = (tile.h - band).toDouble()
    val crossAz = day.pos(day.centreCrossing).azimuth

    val view = when (look.direction) {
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

    // Colours: the accent sky, optionally leaning toward the season (SEA-05).
    val accent = argb(scene.accent)
    val sky = if (look.paletteShift && look.seasonal) mix(accent, argb(season.tint), season.paletteShift) else accent
    val cliff = mix(sky, Color.Black, K.CLIFF_SHADE)
    val river = mix(sky, Color.Black, K.RIVER_SHADE)
    val white = argb(K.TEXT)
    val sunColor = argb(K.SUN)

    scale(u, u, pivot = Offset.Zero) {
        clipRect(0f, 0f, tile.w, tile.h) {
            drawRect(sky, Offset.Zero, Size(tile.w, tile.h))

            // Path window by direction (GFX-02): from noon, or the last hours, to the centre's crossing.
            val start = when (look.direction) {
                Direction.A, Direction.C -> day.solarNoon
                Direction.B -> day.behindCliffs.minusSeconds((PalisadesTokens.LastHours.HOURS * 3600).toLong())
                Direction.D -> day.behindCliffs.minusSeconds((PalisadesTokens.HorizonCalendar.HOURS * 3600).toLong())
            }
            val pathStroke = if (tile == TileSize.LARGE) St.PATH_LARGE else St.PATH

            // GFX-05: faint solstice reference paths, under today's.
            if (look.solsticePaths) {
                for (ref in listOf(scene.june, scene.december)) {
                    val pts = ref.path(ref.solarNoon, ref.centreCrossing)
                    drawPolyline(pts.map { Offset(view.x(it.azimuth), view.y(it.elevation)) }, white.copy(alpha = K.REFERENCE_ALPHA), St.REFERENCE,
                        PathEffect.dashPathEffect(floatArrayOf(St.DASH_ON, St.DASH_OFF)))
                }
            }

            // GFX-02: today's path above the cliffs.
            val above = day.path(start, day.centreCrossing)
            drawPolyline(above.map { Offset(view.x(it.azimuth), view.y(it.elevation)) }, white.copy(alpha = K.PATH_ALPHA), pathStroke)

            // GFX-04: the Sun while it is up, drawn before the cliffs so it sinks behind them.
            val up = scene.now.isAfter(day.solarNoon.minusSeconds(6 * 3600)) && scene.now.isBefore(day.behindCliffs)
            if (up) {
                val p = day.pos(scene.now)
                val r = if (tile == TileSize.LARGE) St.SUN_RADIUS_LARGE else St.SUN_RADIUS
                drawCircle(sunColor, r, Offset(view.x(p.azimuth), view.y(p.elevation)))
            }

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

            if (look.seasonal) drawCliffSeason(view, scene, tile)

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
            val cx = view.x(crossAz); val cy = view.y(scene.horizon.angleAt(crossAz))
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
    (Dec.TREE_HEIGHT_DEG * view.sy).toFloat().coerceIn(Dec.TREE_MIN_EPX, Dec.TREE_MAX_EPX)

/** SEA-01..SEA-03 on the cliffs: trees along the top, snow on the ledges, a few falling leaves. */
private fun DrawScope.drawCliffSeason(view: View, scene: TileScene, tile: TileSize) {
    val s = scene.season
    val c = PalisadesTokens.SeasonColors
    val h = treeHeight(view)
    val spacingDeg = max(Dec.TREE_SPACING_DEG, Dec.TREE_SPACING_MIN_EPX / view.sx)
    // Trees sit at fixed azimuths (multiples of the spacing), so they don't move when the window pans.
    val first = kotlin.math.ceil(view.az(0f) / spacingDeg).toInt()
    val last = kotlin.math.floor(view.az(tile.w) / spacingDeg).toInt()
    val green = mix(argb(c.SPRING_GREEN), argb(c.SUMMER_GREEN), s.greenDepth)
    val bare = argb(c.BARE_TREE)
    for (i in first..last) {
        val jitter = (hash01(i, 1) - 0.5f) * 0.6f
        val az = (i + jitter) * spacingDeg
        val x = view.x(az)
        val top = view.y(scene.horizon.angleAt(az))
        val th = h * (0.75f + 0.5f * hash01(i, 2))
        // A bare tree: a trunk forking into a small fan of twigs, fading as the canopy fills.
        val bareAlpha = (1f - s.canopy * 0.85f) * 0.95f
        if (bareAlpha > 0.02f) {
            val col = bare.copy(alpha = bareAlpha)
            val fork = Offset(x, top - th * 0.4f)
            drawLine(col, Offset(x, top + 0.3f), fork, 0.6f)
            for (k in 0 until 4) {
                val a = Math.toRadians((-62.0 + 41.0 * k + (hash01(i * 4 + k, 16) - 0.5) * 14.0))
                val len = th * (0.5f + 0.15f * hash01(i * 4 + k, 17))
                drawLine(col, fork, Offset(fork.x + (len * kotlin.math.sin(a)).toFloat(), fork.y - (len * kotlin.math.cos(a)).toFloat()), 0.4f)
            }
        }
        // Canopy: pale new green, deep green, then fall colours, growing and shrinking with the season.
        if (s.canopy > 0.02f) {
            val fall = argb(c.FALL[Math.floorMod(i, c.FALL.size)])
            val col = mix(green, fall, s.fallColor)
            val r = th * 0.46f * (0.45f + 0.55f * s.canopy)
            drawCircle(col.copy(alpha = 0.35f + 0.65f * s.canopy), r, Offset(x, top - th + r * 0.9f))
        }
    }
    // Snow: a thin line along the cliff top and short streaks on ledges near the top, at fixed places.
    if (s.snow > 0.02f) {
        val snow = argb(c.SNOW)
        val topLine = Path().apply {
            var x = 0f
            moveTo(0f, view.y(scene.horizon.angleAt(view.az(0f))) + 0.6f)
            while (x <= tile.w + 0.5f) { lineTo(x, view.y(scene.horizon.angleAt(view.az(x))) + 0.6f); x += 0.5f }
        }
        drawPath(topLine, snow.copy(alpha = Dec.SNOW_TOP_ALPHA * s.snow), style = Stroke(0.7f))
        val step = 10.0 / Dec.SNOW_STREAKS_PER_10DEG
        val a0 = kotlin.math.floor(view.az(0f) / step).toInt(); val a1 = kotlin.math.ceil(view.az(tile.w) / step).toInt()
        for (i in a0..a1) {
            if (hash01(i, 3) > s.snow) continue
            val az = (i + hash01(i, 4)) * step
            val top = scene.horizon.angleAt(az)
            if (top < 1.5) continue
            val el = top * (Dec.SNOW_LEDGE_FROM + (Dec.SNOW_LEDGE_TO - Dec.SNOW_LEDGE_FROM) * hash01(i, 5))
            val x = view.x(az); val y = view.y(el)
            val faceEpx = (top * view.sy).toFloat()
            val len = (faceEpx * (0.25f + 0.2f * hash01(i, 6))).coerceIn(1.2f, 4.5f)
            if (faceEpx < 4f) continue
            drawLine(snow.copy(alpha = 0.8f), Offset(x - len / 2, y), Offset(x + len / 2, y + len * 0.1f), 0.8f, cap = StrokeCap.Round)
        }
    }
    // A few falling leaves in front of the cliffs (the weather app's maple leaf).
    val n = (s.fallingLeaves * Dec.FALLING_LEAVES_MAX).roundToInt()
    for (i in 0 until n) {
        val x = tile.w * (0.12f + 0.76f * hash01(i, 7))
        val az = view.az(x)
        val top = view.y(scene.horizon.angleAt(az))
        val y = top - 2f + (view.yWater.toFloat() - top) * (0.15f + 0.6f * hash01(i, 8))
        val col = argb(c.FALL[(i * 2 + 1) % c.FALL.size])
        val sz = Dec.LEAF_EPX * (0.8f + 0.4f * hash01(i, 9))
        translate(x - sz / 2, y - sz / 2) {
            rotate(-60f + 120f * hash01(i, 10), pivot = Offset(sz / 2, sz / 2)) {
                scale(sz / 24f, sz / 24f, pivot = Offset.Zero) { drawPath(MAPLE_LEAF, col) }
            }
        }
    }
}

/** SEA-01: ice floes on the river in midwinter, in the band's top strip, clear of the text. */
private fun DrawScope.drawRiverSeason(view: View, scene: TileScene, tile: TileSize) {
    val ice = scene.season.ice
    if (ice <= 0.02f) return
    val n = (Dec.ICE_FLOES_PER_100EPX * tile.w / 100f).roundToInt()
    val col = argb(PalisadesTokens.SeasonColors.ICE)
    val y0 = view.yWater.toFloat()
    for (i in 0 until n) {
        if (hash01(i, 11) > ice) continue
        val w = 2.5f + 3.5f * hash01(i, 12)
        val hh = 0.9f + 0.6f * hash01(i, 13)
        val x = tile.w * hash01(i, 14)
        val y = y0 + 1.2f + 3.2f * hash01(i, 15)
        drawOval(col.copy(alpha = 0.8f), Offset(x, y), Size(w, hh))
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
