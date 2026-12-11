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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * SEA-01 (Chris, 11 Dec): the forest on the cliff top through the year, on the wide tile at the S25's
 * size (3 px per epx), each with a 2x close-up of the cliff top. Written to mockups/d-seasons-closeup.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class SeasonsCloseupTest {
    private val px = 3f

    @Test fun seasonsCloseup() = sheet(1f, "mockups/d-seasons-closeup.png")

    /** For Chris's choice (11 Dec): the same with the trees drawn twice their true height. */
    @Test fun seasonsCloseupTallTrees() = sheet(2f, "mockups/d-seasons-closeup-tall-trees.png")

    private fun sheet(treeScale: Float, path: String) {
        io.github.wotworth.palisades.ui.drawScale = treeScale
        val c = ApplicationProvider.getApplicationContext<Application>()
        val h = Fixtures.horizon
        val dates = listOf(
            "20 Jan: snow on the trees" to LocalDate.of(2027, 1, 20),
            "12 Apr: light green tips" to LocalDate.of(2027, 4, 12),
            "26 Apr: pink blossom" to LocalDate.of(2027, 4, 26),
            "12 May: leafing out" to LocalDate.of(2027, 5, 12),
            "15 Jul: full green" to LocalDate.of(2027, 7, 15),
            "12 Oct: turning" to LocalDate.of(2027, 10, 12),
            "26 Oct: peak colour" to LocalDate.of(2027, 10, 26),
            "12 Nov: dropping" to LocalDate.of(2027, 11, 12),
            "11 Dec: bare, first snow" to LocalDate.of(2026, 12, 11),
        )
        val tile = TileSize.WIDE
        val tw = (tile.w * px).toInt(); val th = (tile.h * px).toInt()
        val crop = Rect((40 * px).toInt(), (52 * px).toInt(), (150 * px).toInt(), (92 * px).toInt())
        val zoom = 2
        val label = 40; val gap = 16
        val rowH = label + th + gap
        val sheet = Bitmap.createBitmap(tw + gap + crop.width() * zoom, dates.size * rowH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 28f; typeface = Typeface.DEFAULT }
        dates.forEachIndexed { i, (name, date) ->
            val day = SunDay(date, h)
            val (jun, dec, eq) = TileModel.referenceDays(date, h)
            val scene = TileScene(day, day.behindCliffs.minusSeconds(3600), h, jun, dec, eq)
            val bmp = TileEngine.render(c, scene, TileSettings(), tile, tw, th, Layer.FULL)
            val y = i * rowH
            canvas.drawText(name, 0f, y + 30f, text)
            canvas.drawBitmap(bmp, 0f, (y + label).toFloat(), null)
            val zoomed = Bitmap.createScaledBitmap(Bitmap.createBitmap(bmp, crop.left, crop.top, crop.width(), crop.height()), crop.width() * zoom, crop.height() * zoom, false)
            canvas.drawBitmap(zoomed, (tw + gap).toFloat(), (y + label).toFloat(), null)
        }
        File(Fixtures.root, path).outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        io.github.wotworth.palisades.ui.drawScale = PalisadesTokens.Decorations.TREE_DRAW_SCALE
    }
}
