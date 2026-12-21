package io.github.wotworth.palisades

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * ANI-01 (Chris, 21 Dec: "a smooth animation, including a smooth transition from daylight to twilight to night
 * time"): a long glide's pictures, before (spread by the clock) and now (spread by how much the light changes).
 * Eight of each glide's 30 pictures, evenly spaced in its 5 seconds. Written to docs/reports/PH-1-seen/glide-spacing.png.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class GlideSpacingTest {
    @Test fun glideSpacing() {
        val c = ApplicationProvider.getApplicationContext<Application>()
        val h = Fixtures.horizon
        val date = LocalDate.of(2026, 12, 11)
        val day = SunDay(date, h)
        val (jun, dec, eq) = TileModel.referenceDays(date, h)
        val zone = TileModel.zone
        fun at(hh: Int, mm: Int): Instant = LocalDateTime.of(2026, 12, 11, hh, mm).atZone(zone).toInstant()
        val night = TileModel.moment(TileState(date, "night-pm", null, null, TileSettings(), 0L))!!
        val n = 30
        val eased = (1..n).map { 1f - (1f - it.toFloat() / n).let { x -> x * x * x } }
        fun clock(from: Instant, to: Instant) = eased.map { Instant.ofEpochMilli(from.toEpochMilli() + ((to.toEpochMilli() - from.toEpochMilli()) * it).toLong()) }
        val dawnFrom = LocalDateTime.of(2026, 12, 11, 0, 1).atZone(zone).toInstant()
        val rows = listOf(
            "Before: seen 1 PM, back after dark. Spread by the clock" to clock(at(13, 0), night),
            "Now: the same glide, spread by the light" to TileModel.glideMoments(at(13, 0), night, eased, day),
            "Before: a day away, back at 10 AM. Spread by the clock" to clock(dawnFrom, at(10, 0)),
            "Now: the same glide, spread by the light" to TileModel.glideMoments(dawnFrom, at(10, 0), eased, day),
        )
        val pick = listOf(4, 8, 12, 15, 19, 23, 27, 30)
        val tw = 348; val th = 171; val gap = 12; val label = 46; val under = 40
        val rowH = label + th + under + gap
        val sheet = Bitmap.createBitmap(pick.size * (tw + gap), rows.size * rowH, Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 30f; typeface = Typeface.DEFAULT }
        val small = Paint(text).apply { textSize = 24f; color = 0xFFCCCCCC.toInt() }
        val fmt = DateTimeFormatter.ofPattern("h:mm a")
        rows.forEachIndexed { r, (name, moments) ->
            val y = r * rowH
            cv.drawText(name, 0f, y + 34f, text)
            pick.forEachIndexed { j, k ->
                val t = moments[k - 1]
                val bmp = TileEngine.render(c, TileScene(day, t, h, jun, dec, eq), TileSettings(), TileSize.WIDE, 696, 342, Layer.FULL)
                val x = j * (tw + gap)
                cv.drawBitmap(Bitmap.createScaledBitmap(bmp, tw, th, true), x.toFloat(), (y + label).toFloat(), null)
                bmp.recycle()
                val shownAt = if (k == n && t == night) "night" else t.atZone(zone).format(fmt)
                cv.drawText("%.1f s: %s".format(5.0 * k / n, shownAt), x.toFloat(), (y + label + th + 30).toFloat(), small)
            }
        }
        val out = File(Fixtures.root, "docs/reports/PH-1-seen/glide-spacing.png")
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
