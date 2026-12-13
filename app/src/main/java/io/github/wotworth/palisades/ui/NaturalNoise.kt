package io.github.wotworth.palisades.ui

import io.github.wotworth.palisades.PalisadesTokens.Decorations as Dec
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The numbers behind version 2's picture (NaturalRender.kt): a colour type that makes no garbage in the
 * per-pixel loops, and the fixed "random" patterns that place and shade the rock, the trees and the water.
 * Every pattern is fixed by its salt and the seed, so the same view always draws the same picture.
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
internal val WHITE3 = c3(1f, 1f, 1f)

/** A fast, fixed scramble of a grid point and a salt. */
private fun ih(x: Int, y: Int, s: Int): Int {
    var h = x * 374761393 + y * 668265263 + (s + Dec.SEED.toInt() * 31) * 1274126177
    h = (h xor (h ushr 13)) * 1274126177
    return h xor (h ushr 16)
}

private const val U24 = 1f / 16777216f

/** A fixed number in [0, 1) for a grid point (or any pair of whole numbers) and a salt. */
internal fun h2(x: Int, y: Int, s: Int): Float = (ih(x, y, s) ushr 8) * U24

/** Smooth value noise in [0, 1) over a plane: cheap, for jitter and coarse variation. */
internal fun vn(x: Float, y: Float, s: Int): Float {
    val x0 = floor(x); val y0 = floor(y)
    val ix = x0.toInt(); val iy = y0.toInt()
    val fx = x - x0; val fy = y - y0
    val tx = fx * fx * (3 - 2 * fx); val ty = fy * fy * (3 - 2 * fy)
    val a = h2(ix, iy, s); val b = h2(ix + 1, iy, s)
    val c = h2(ix, iy + 1, s); val d = h2(ix + 1, iy + 1, s)
    val top = a + (b - a) * tx
    return top + (c + (d - c) * tx - top) * ty
}

private val GX = FloatArray(16) { cos(it * Math.PI / 8).toFloat() }
private val GY = FloatArray(16) { sin(it * Math.PI / 8).toFloat() }

/**
 * Gradient ("Perlin") noise over a plane, about -1..1 with mean 0. Unlike [vn] it has no lumps on the
 * grid's lines, which is what makes natural-looking mottling rather than blobs.
 */
internal fun pn(x: Float, y: Float, s: Int): Float {
    val x0 = floor(x); val y0 = floor(y)
    val ix = x0.toInt(); val iy = y0.toInt()
    val fx = x - x0; val fy = y - y0
    val u = fx * fx * fx * (fx * (fx * 6 - 15) + 10); val v = fy * fy * fy * (fy * (fy * 6 - 15) + 10)
    val g00 = ih(ix, iy, s) and 15; val g10 = ih(ix + 1, iy, s) and 15
    val g01 = ih(ix, iy + 1, s) and 15; val g11 = ih(ix + 1, iy + 1, s) and 15
    val a = GX[g00] * fx + GY[g00] * fy
    val b = GX[g10] * (fx - 1) + GY[g10] * fy
    val c = GX[g01] * fx + GY[g01] * (fy - 1)
    val d = GX[g11] * (fx - 1) + GY[g11] * (fy - 1)
    val top = a + (b - a) * u
    return (top + (c + (d - c) * u - top) * v) * 1.5f
}

/** Three layers of [pn], each finer and fainter: soft, irregular shapes, about -1..1 with mean 0. */
internal fun fbm(x: Float, y: Float, s: Int): Float =
    0.55f * pn(x, y, s) + 0.29f * pn(x * 2.03f + 17.3f, y * 2.11f + 5.1f, s + 1) + 0.16f * pn(x * 4.1f + 31.7f, y * 4.3f + 11.9f, s + 2)

/** Two layers of [pn]: cheaper than [fbm] where the finest layer would be smaller than a sample anyway. */
internal fun fbm2(x: Float, y: Float, s: Int): Float = 0.65f * pn(x, y, s) + 0.35f * pn(x * 2.03f + 17.3f, y * 2.11f + 5.1f, s + 1)
