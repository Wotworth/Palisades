package io.github.wotworth.palisades

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.TileScene
import io.github.wotworth.palisades.ui.TileSize
import io.github.wotworth.palisades.ui.mockCanopy
import io.github.wotworth.palisades.ui.mockKeySky
import io.github.wotworth.palisades.ui.mockRockFall
import io.github.wotworth.palisades.ui.verticalStretch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Chris, 20 Dec: the contours of the cliffs and trees "aren't entirely consistent" with what he sees.
 * Version 2 as it is, with the treetops measured by USGS lidar (tools/horizon/canopy.csv), at true
 * proportions (no 2x vertical stretch), and both. Wide tile at the S25's size, 20 Dec 2026 2:30 PM, each
 * with a 3x close-up of the cliffs, all with the 2012 rock fall (Chris: "There was a rock fall on the
 * Palisades years ago"). Written to mockups/v2/contour-options.png; the rock fall alone, without and with,
 * 6x closer, to mockups/v2/rock-fall.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class ContourOptionsTest {
    @Test fun contourOptions() {
        val c = ApplicationProvider.getApplicationContext<Application>()
        val h = Fixtures.horizon
        val canopy = File(Fixtures.root, "tools/horizon/canopy.csv").inputStream().use { Horizon.parse(it) }
        val date = LocalDate.of(2026, 12, 20)
        val day = SunDay(date, h)
        val (jun, dec, eq) = TileModel.referenceDays(date, h)
        val at = ZonedDateTime.of(2026, 12, 20, 14, 30, 0, 0, ZoneId.of("America/New_York")).toInstant()
        val scene = TileScene(day, at, h, jun, dec, eq)
        val options = listOf(
            Triple("Now: trees an even band, cliffs drawn twice as tall", null, 2.0),
            Triple("1. Real treetops (USGS lidar)", canopy, 2.0),
            Triple("2. True proportions", null, 1.0),
            Triple("3. Both", canopy, 1.0),
        )
        val tw = 696; val th = 342
        val crop = Rect(120, 140, 520, 272); val zoom = 3
        val label = 52; val gap = 24
        val rowH = label + maxOf(th, crop.height() * zoom) + gap
        val sheet = Bitmap.createBitmap(tw + gap + crop.width() * zoom, options.size * rowH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 34f; typeface = Typeface.DEFAULT }
        try {
            options.forEachIndexed { i, (name, can, stretch) ->
                mockCanopy = can; verticalStretch = stretch; mockRockFall = true
                val bmp = TileEngine.render(c, scene, TileSettings(), TileSize.WIDE, tw, th, Layer.FULL)
                val y = i * rowH
                canvas.drawText(name, 0f, y + 38f, text)
                canvas.drawBitmap(bmp, 0f, (y + label).toFloat(), null)
                val z = Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, crop.left, crop.top, crop.width(), crop.height()), crop.width() * zoom, crop.height() * zoom, true)
                canvas.drawBitmap(z, (tw + gap).toFloat(), (y + label).toFloat(), null)
            }
            // The rock fall alone: as now, and with it, 6x closer, at 10 AM (the face in sunlight) and 2:30 PM (in shade).
            val fz = 6; val fc = Rect(245, 150, 345, 262)
            val fh = label + fc.height() * fz + gap
            val fall = Bitmap.createBitmap(2 * fc.width() * fz + gap, 2 * fh, Bitmap.Config.ARGB_8888)
            val fcv = Canvas(fall)
            fcv.drawColor(0xFF000000.toInt())
            listOf(10 to 0, 14 to 30).forEachIndexed { row, (hh, mm) ->
                val t = ZonedDateTime.of(2026, 12, 20, hh, mm, 0, 0, ZoneId.of("America/New_York")).toInstant()
                val sc = TileScene(day, t, h, jun, dec, eq)
                listOf("Now", "With the 2012 rock fall").forEachIndexed { i, name ->
                    mockCanopy = null; verticalStretch = PalisadesTokens.HorizonCalendar.VERTICAL_EXAGGERATION; mockRockFall = i == 1
                    val bmp = TileEngine.render(c, sc, TileSettings(), TileSize.WIDE, tw, th, Layer.FULL)
                    val x = i * (fc.width() * fz + gap); val y = row * fh
                    fcv.drawText("$name, ${if (hh == 10) "10 AM" else "2:30 PM"}", x.toFloat(), y + 38f, text)
                    fcv.drawBitmap(Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, fc.left, fc.top, fc.width(), fc.height()), fc.width() * fz, fc.height() * fz, true), x.toFloat(), (y + label).toFloat(), null)
                }
            }
            File(Fixtures.root, "mockups/v2/rock-fall.png").outputStream().use { fall.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            mockCanopy = null; verticalStretch = PalisadesTokens.HorizonCalendar.VERTICAL_EXAGGERATION; mockRockFall = false
        }
        File(Fixtures.root, "mockups/v2/contour-options.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The 2012 rock fall in each season (Chris, 20 Dec: "a mock up of 1 in each of the four seasons", option 1 being
     * the fall drawn to stand out: a widening fan of bare boulders and a pale scar). Each row: the cliffs without and
     * with it, 4x closer, and the whole tile with it, the close-up's place boxed. 10 AM, the face in sunlight.
     * Written to mockups/v2/rock-fall-seasons.png.
     */
    @Test fun rockFallSeasons() {
        val c = ApplicationProvider.getApplicationContext<Application>()
        val h = Fixtures.horizon
        val tw = 696; val th = 342
        val fc = Rect(245, 150, 345, 262); val fz = 4
        val label = 52; val gap = 24
        val rowH = label + fc.height() * fz + gap
        val dates = listOf("Winter, 20 Jan" to LocalDate.of(2027, 1, 20), "Spring, 10 May" to LocalDate.of(2027, 5, 10),
            "Summer, 15 Jul" to LocalDate.of(2027, 7, 15), "Fall, 25 Oct" to LocalDate.of(2027, 10, 25))
        val sheet = Bitmap.createBitmap(2 * (fc.width() * fz + gap) + tw, dates.size * rowH, Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 34f; typeface = Typeface.DEFAULT }
        val box = Paint().apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f }
        try {
            dates.forEachIndexed { row, (name, date) ->
                val day = SunDay(date, h)
                val (jun, dec, eq) = TileModel.referenceDays(date, h)
                val t = ZonedDateTime.of(date.atTime(10, 0), ZoneId.of("America/New_York")).toInstant()
                val sc = TileScene(day, t, h, jun, dec, eq)
                val y = row * rowH
                listOf("Now", "With the rock fall").forEachIndexed { i, what ->
                    mockRockFall = i == 1
                    val bmp = TileEngine.render(c, sc, TileSettings(), TileSize.WIDE, tw, th, Layer.FULL)
                    val x = i * (fc.width() * fz + gap)
                    cv.drawText(if (i == 0) "$name, 10 AM: now" else what, x.toFloat(), y + 38f, text)
                    cv.drawBitmap(Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, fc.left, fc.top, fc.width(), fc.height()), fc.width() * fz, fc.height() * fz, true), x.toFloat(), (y + label).toFloat(), null)
                    if (i == 1) {
                        val x2 = (2 * (fc.width() * fz + gap)).toFloat()
                        cv.drawText("The whole tile, with it", x2, y + 38f, text)
                        cv.drawBitmap(bmp, x2, (y + label).toFloat(), null)
                        cv.drawRect(x2 + fc.left, (y + label + fc.top).toFloat(), x2 + fc.right, (y + label + fc.bottom).toFloat(), box)
                    }
                }
            }
        } finally {
            mockRockFall = false
        }
        File(Fixtures.root, "mockups/v2/rock-fall-seasons.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The rock fall's detail: the wide tile drawn 4x as big (2784 x 1368) around the fall, summer and winter at
     * 10 AM, without and with it. More than the tile itself can show. Written to mockups/v2/rock-fall-detail.png.
     */
    @Test fun rockFallDetail() {
        val c = ApplicationProvider.getApplicationContext<Application>()
        val h = Fixtures.horizon
        val cw = 1000; val chh = 560; val label = 52; val gap = 24
        val sheet = Bitmap.createBitmap(2 * cw + gap, 2 * (label + chh + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 34f; typeface = Typeface.DEFAULT }
        try {
            listOf("Summer, 15 Jul" to LocalDate.of(2027, 7, 15), "Winter, 20 Jan" to LocalDate.of(2027, 1, 20)).forEachIndexed { row, (name, date) ->
                val day = SunDay(date, h)
                val (jun, dec, eq) = TileModel.referenceDays(date, h)
                val sc = TileScene(day, ZonedDateTime.of(date.atTime(10, 0), ZoneId.of("America/New_York")).toInstant(), h, jun, dec, eq)
                for (i in 0..1) {
                    mockRockFall = i == 1
                    val bmp = TileEngine.render(c, sc, TileSettings(), TileSize.WIDE, 2784, 1368, Layer.FULL)
                    val x = i * (cw + gap); val y = row * (label + chh + gap)
                    cv.drawText("$name, 10 AM: " + (if (i == 0) "now" else "with the rock fall"), x.toFloat(), y + 38f, text)
                    cv.drawBitmap(Bitmap.createBitmap(bmp, 4 * 245 - 200, 4 * 150 + 20, cw, chh), x.toFloat(), (y + label).toFloat(), null)
                }
            }
        } finally {
            mockRockFall = false
        }
        File(Fixtures.root, "mockups/v2/rock-fall-detail.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * Before and after the lidar treetops (Chris, 20 Dec: "show me before and after lidar"), with the rock fall in
     * both (his "keep the rock fall like this"): the whole wide tile and the cliffs 2x closer, today in the afternoon
     * and on a summer morning. Written to mockups/v2/lidar-before-after.png.
     */
    @Test fun lidarBeforeAfter() {
        val c = ApplicationProvider.getApplicationContext<Application>()
        val h = Fixtures.horizon
        val canopy = File(Fixtures.root, "tools/horizon/canopy.csv").inputStream().use { Horizon.parse(it) }
        val tw = 696; val th = 342
        val crop = Rect(100, 120, 500, 272); val zoom = 2
        val colW = crop.width() * zoom; val label = 52; val gap = 24
        val big = 4
        val blockH = label + th + gap + crop.height() * zoom + gap + label + crop.height() * big + gap
        val moments = listOf("20 Dec, 2:30 PM" to ZonedDateTime.of(2026, 12, 20, 14, 30, 0, 0, ZoneId.of("America/New_York")),
            "15 Jul, 10 AM" to ZonedDateTime.of(2027, 7, 15, 10, 0, 0, 0, ZoneId.of("America/New_York")))
        val sheet = Bitmap.createBitmap(2 * colW + gap, moments.size * blockH, Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 34f; typeface = Typeface.DEFAULT }
        try {
            moments.forEachIndexed { row, (name, t) ->
                val date = t.toLocalDate()
                val day = SunDay(date, h)
                val (jun, dec, eq) = TileModel.referenceDays(date, h)
                val sc = TileScene(day, t.toInstant(), h, jun, dec, eq)
                val tops = ArrayList<IntArray>()
                var after: Bitmap? = null
                listOf("Before: an even band of trees" to null, "After: treetops from lidar" to canopy).forEachIndexed { i, (what, can) ->
                    mockCanopy = can; mockRockFall = true
                    val bmp = TileEngine.render(c, sc, TileSettings(), TileSize.WIDE, tw, th, Layer.FULL)
                    // The tree line, traced on the same picture with a magenta sky: in each pixel column of the close-up,
                    // climbing from the bottom, the last pixel before the sky (so the Sun's path lines above it are left out).
                    mockKeySky = true
                    val keyed = try { TileEngine.render(c, sc, TileSettings(), TileSize.WIDE, tw, th, Layer.FULL) } finally { mockKeySky = false }
                    tops += IntArray(crop.width()) { k ->
                        val sky = (crop.bottom - 1 downTo crop.top).firstOrNull { yy -> val p = keyed.getPixel(crop.left + k, yy); (p shr 16 and 0xFF) > 200 && (p shr 8 and 0xFF) < 60 && (p and 0xFF) > 200 }
                        if (sky == null) 0 else sky + 1 - crop.top
                    }
                    after = bmp
                    val x = (i * (colW + gap)).toFloat(); val y = row * blockH
                    cv.drawText("$name. $what", x, y + 38f, text)
                    cv.drawBitmap(bmp, x, (y + label).toFloat(), null)
                    val z = Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, crop.left, crop.top, crop.width(), crop.height()), colW, crop.height() * zoom, true)
                    cv.drawBitmap(z, x, (y + label + th + gap).toFloat(), null)
                }
                // Both tree lines on the after picture, 4x closer.
                val y4 = row * blockH + label + th + gap + crop.height() * zoom + gap
                cv.drawText("$name, 4x closer: white line before, yellow line after", 0f, y4 + 38f, text)
                val a = after!!
                cv.drawBitmap(Bitmap.createScaledBitmap(Bitmap.createBitmap(a, crop.left, crop.top, crop.width(), crop.height()), crop.width() * big, crop.height() * big, true), 0f, (y4 + label).toFloat(), null)
                for ((k, col) in listOf(0xFFFFFFFF.toInt(), 0xFFFFD700.toInt()).withIndex()) {
                    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; strokeWidth = 3f }
                    val t = tops[k]
                    for (xx in 0 until crop.width() - 1) {
                        if (t[xx] >= crop.height() || t[xx + 1] >= crop.height()) continue
                        cv.drawLine(xx * big + big / 2f, (y4 + label + t[xx] * big).toFloat(), (xx + 1) * big + big / 2f, (y4 + label + t[xx + 1] * big).toFloat(), pen)
                    }
                }
            }
        } finally {
            mockCanopy = null; mockRockFall = false
        }
        File(Fixtures.root, "mockups/v2/lidar-before-after.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
