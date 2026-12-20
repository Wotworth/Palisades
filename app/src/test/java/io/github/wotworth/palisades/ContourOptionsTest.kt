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
}
