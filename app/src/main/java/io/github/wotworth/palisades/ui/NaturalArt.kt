package io.github.wotworth.palisades.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import io.github.wotworth.palisades.PalisadesTokens
import io.github.wotworth.palisades.PalisadesTokens.Colors as K
import io.github.wotworth.palisades.PalisadesTokens.Natural as N
import io.github.wotworth.palisades.PalisadesTokens.Strokes as St
import kotlin.math.roundToInt

/*
 * Version 2 of the tile picture: natural colours (Chris, 13 Dec). Version 1 (TileArt.kt) paints the
 * scene in shades of the tile colour; this one paints what you would see from the Hastings shore. The
 * sky, the cliffs and the river are worked out sample by sample from the Sun's place in the sky
 * (NaturalRender.kt), then the paths, the Sun, the marks and the text are drawn over them as in version 1.
 * The layers are the same as version 1's (Layer), so the launcher's glide can use either.
 */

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

/** The picture's size in pixels for a canvas [width] pixels wide: the tile's own shape, whatever the canvas's height. */
private fun pixels(tile: TileSize, width: Float) = Pair(width.roundToInt().coerceAtLeast(1), (tile.h * (width / tile.w)).roundToInt().coerceAtLeast(1))

/**
 * Version 2's cliffs, woods and river for [scene], [width] pixels wide: the slow part of a picture, see-through
 * where the sky shows. ANI-01: the glide works it out for its first and last moments only and blends between.
 */
fun naturalLand(scene: TileScene, look: Look, tile: TileSize, width: Int): ImageBitmap {
    val (w, h) = pixels(tile, width.toFloat())
    return NaturalRender(scene, look, tile, viewFor(scene, look, tile), w, h, w / tile.w).frontImage()
}

/** LIT-01, for a glide: the land drawn with every spot the hills could shade in sunlight and in shadow, and where each pixel's shade ends. */
class LandShade(val lit: ImageBitmap, val shaded: ImageBitmap, val angles: FloatArray) {
    fun recycle() { lit.asAndroidBitmap().recycle(); shaded.asAndroidBitmap().recycle() }
}

/** [naturalLand]'s [LandShade] for [scene]; null without the shade table or with the Sun too high for the hills' shadow. */
fun naturalLandShade(scene: TileScene, look: Look, tile: TileSize, width: Int): LandShade? {
    val (w, h) = pixels(tile, width.toFloat())
    val view = viewFor(scene, look, tile)
    val lit = NaturalRender(scene, look, tile, view, w, h, w / tile.w, 1f)
    val angles = lit.shadeAngles() ?: return null
    return LandShade(lit.frontImage(), NaturalRender(scene, look, tile, view, w, h, w / tile.w, 0f).frontImage(), angles)
}

/** Two shade maps blended: [t] of the way from [a] to [b]. */
fun blendAngles(a: FloatArray, b: FloatArray, t: Float): FloatArray = FloatArray(a.size) { a[it] + (b[it] - a[it]) * t }

/**
 * LIT-01, for a glide: the land with the Sun at [sunEl]: each pixel [lit] where the Sun has cleared its [angles],
 * [shaded] where not, soft over PalisadesTokens.Shade.EDGE_DEG, so the shadow's edge moves down the cliffs picture by picture.
 * [lit] is drawn with the morning light at full strength ([directAt]'s full); [gain] is the share of it the Sun gives now.
 */
fun shadeMix(lit: ImageBitmap, shaded: ImageBitmap, angles: FloatArray, sunEl: Double, gain: Float): ImageBitmap {
    val n = lit.width * lit.height
    val pl = IntArray(n); val ps = IntArray(n)
    lit.readPixels(pl); shaded.readPixels(ps)
    val edge = PalisadesTokens.Shade.EDGE_DEG
    for (i in 0 until n) {
        val x = ps[i]; val y = pl[i]
        if (x == y) continue
        val f = ((sunEl - angles[i]) / edge + 0.5).toFloat().coerceIn(0f, 1f)
        val k = (f * f * (3f - 2f * f) * gain * 256f).roundToInt()
        if (k == 0) continue
        var out = 0
        var shift = 0
        while (shift < 32) {
            val cx = (x ushr shift) and 0xFF; val cy = (y ushr shift) and 0xFF
            out = out or (((cx * 256 + (cy - cx) * k + 128) shr 8) shl shift)
            shift += 8
        }
        ps[i] = out
    }
    return android.graphics.Bitmap.createBitmap(ps, lit.width, lit.height, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Two pictures of the same size blended: [t] of the way from [a] to [b]. */
fun blendImages(a: ImageBitmap, b: ImageBitmap, t: Float): ImageBitmap {
    val n = a.width * a.height
    val pa = IntArray(n); val pb = IntArray(n)
    a.readPixels(pa); b.readPixels(pb)
    val k = (t.coerceIn(0f, 1f) * 256f).roundToInt()
    for (i in 0 until n) {
        val x = pa[i]; val y = pb[i]
        if (x == y) continue
        var out = 0
        var shift = 0
        while (shift < 32) {
            val cx = (x ushr shift) and 0xFF; val cy = (y ushr shift) and 0xFF
            out = out or (((cx * 256 + (cy - cx) * k + 128) shr 8) shl shift)
            shift += 8
        }
        pa[i] = out
    }
    return android.graphics.Bitmap.createBitmap(pa, a.width, a.height, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** GFX-01..GFX-08, SEA-01..SEA-05 in natural colours: the same picture and layers as [drawPalisadesTile]. */
internal fun DrawScope.drawNaturalTile(scene: TileScene, look: Look, tile: TileSize, measurer: TextMeasurer, layer: Layer, land: ImageBitmap? = null) {
    val u = size.width / tile.w
    val day = scene.day
    val view = viewFor(scene, look, tile)
    val (pw, ph) = pixels(tile, size.width)
    val render = NaturalRender(scene, look, tile, view, pw, ph, u)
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
            if (layer == Layer.LEAVES && look.seasonal) drawFallingLeaves(view, scene, tile, render.horizonColor(), N.LEAF_SHADE)
        }
    }
    if (!front) return
    drawImage(land ?: render.frontImage())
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
            if (layer == Layer.FULL && look.seasonal) drawFallingLeaves(view, scene, tile, render.horizonColor(), N.LEAF_SHADE)

            // GFX-03: the path's faint continuation below the cliff line, to the flat horizon (official sunset).
            if (look.belowCliffs) drawPolyline(day.path(day.centreCrossing, day.sunset).map { Offset(view.x(it.azimuth), view.y(it.elevation)) },
                white.copy(alpha = K.PATH_BELOW_ALPHA), pathStroke, dash)

            // GFX-03: the crossing point; after the Sun has gone, a set marker (a half Sun on the cliff line).
            // Chris, 22 Dec: no ring until the Sun is in the picture.
            val cx = view.x(crossAz); val cy = view.y(day.skyline(crossAz))
            val morning = beforeSunIn(scene, view, tile, t)
            if (up && !morning) {
                drawCircle(argb(N.PATH_EDGE).copy(alpha = 0.28f), St.MARKER_RADIUS, Offset(cx, cy), style = Stroke(St.MARKER_STROKE + 1.1f))
                drawCircle(white.copy(alpha = ink), St.MARKER_RADIUS, Offset(cx, cy), style = Stroke(St.MARKER_STROKE))
            } else if (!up) {
                val r = St.MARKER_RADIUS + 0.6f
                drawArc(mix(argb(N.SUN_LOW), Color.White, 0.15f).copy(alpha = ink), 180f, 180f, true, Offset(cx - r, cy - r), Size(2 * r, 2 * r))
            }

            // TXT-01: the times line; in the morning, sunrise first (Chris, 22 Dec).
            drawTimes(scene, tile, measurer, white, morning)
        }
    }
}
