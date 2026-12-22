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
import io.github.wotworth.palisades.ui.viewFor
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
 * SKY-01 (Chris, 22 Dec: true constellations, turning as the sunset does, changing through the year): the real stars
 * on the tile. docs/reports/PH-1-stars/night.png: the wide tile through one December night and a June night, with a
 * few bright stars named beside the picture (the names are for the report only). glide.png: the glide Chris sees on
 * waking, last night's sky turning into the dawn.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class StarsMockupTest {
    private val c = ApplicationProvider.getApplicationContext<Application>()
    private val h = Fixtures.horizon
    private val zone = TileModel.zone
    private val named = listOf(
        "Vega" to (279.2347 to 38.7837), "Deneb" to (310.3580 to 45.2803), "Altair" to (297.6958 to 8.8683),
        "Fomalhaut" to (344.4127 to -29.6222), "Betelgeuse" to (88.7929 to 7.4071), "Rigel" to (78.6345 to -8.2016),
        "Aldebaran" to (68.9802 to 16.5093), "Pleiades" to (56.8712 to 24.1051), "Sirius" to (101.2872 to -16.7161),
        "Capella" to (79.1723 to 45.9980), "Arcturus" to (213.9153 to 19.1824), "Antares" to (247.3519 to -26.4320),
        "Spica" to (201.2983 to -11.1613), "Regulus" to (152.0930 to 11.9672), "Procyon" to (114.8255 to 5.2250),
    )

    private fun tile(date: LocalDate, at: Instant, from: Instant? = null, trailFrom: Instant? = null): Bitmap {
        val day = SunDay(date, h)
        val (jun, dec, eq) = TileModel.referenceDays(date, h)
        val base = TileScene(day, at, h, jun, dec, eq)
        val scene = if (trailFrom == null) base else base.at(at, from, 0.5f, at, trailFrom)
        return TileEngine.render(c, scene, TileSettings(), TileSize.WIDE, 696, 342, Layer.FULL)
    }

    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 30f; typeface = Typeface.DEFAULT }
    private val tag = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE08A.toInt(); textSize = 20f; typeface = Typeface.DEFAULT }

    @Test fun night() {
        val fmt = DateTimeFormatter.ofPattern("d MMM, h:mm a")
        fun t(y: Int, m: Int, d: Int, hh: Int, mm: Int) = LocalDateTime.of(y, m, d, hh, mm).atZone(zone).toInstant()
        val shots = listOf(
            t(2026, 12, 22, 18, 30), t(2026, 12, 22, 21, 30), t(2026, 12, 23, 1, 0), t(2026, 12, 23, 5, 30),
            t(2027, 6, 21, 22, 30), t(2027, 6, 22, 2, 0),
        )
        val tw = 696; val th = 342; val gap = 20; val label = 44
        val sheet = Bitmap.createBitmap(2 * tw + gap, 3 * (th + label + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        shots.forEachIndexed { i, at ->
            val date = at.atZone(zone).toLocalDate()
            val bmp = tile(date, at)
            val x = (i % 2) * (tw + gap); val y = (i / 2) * (th + label + gap)
            cv.drawText(at.atZone(zone).format(fmt), x.toFloat(), y + 32f, text)
            cv.drawBitmap(bmp, x.toFloat(), (y + label).toFloat(), null)
            // Names of the bright stars in view, just right of each (report only).
            val d = SunDay(date, h)
            val (jun, dec, eq) = TileModel.referenceDays(date, h)
            val view = viewFor(TileScene(d, at, h, jun, dec, eq), TileSettings().look(), TileSize.WIDE)
            val px = tw / TileSize.WIDE.w.toFloat()
            val f = Stars.frame(at)
            for ((name, rd) in named) {
                val p = Stars.position(Star(rd.first, rd.second, 0f, 0f), f)
                val sx = view.x(p.azimuth) * px; val sy = view.y(p.elevation) * px
                if (p.elevation < 1.0 || sx < 0 || sx > tw - 60 || sy < 12 || sy > th - 70) continue
                cv.drawText(name, x + sx + 7f, y + label + sy + 6f, tag)
            }
        }
        File(Fixtures.root, "docs/reports/PH-1-stars").mkdirs()
        File(Fixtures.root, "docs/reports/PH-1-stars/night.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun glide() {
        val date = LocalDate.of(2026, 12, 22)
        val day = SunDay(date, h)
        val from = LocalDateTime.of(2026, 12, 21, 23, 0).atZone(zone).toInstant()
        val to = LocalDateTime.of(2026, 12, 22, 7, 1).atZone(zone).toInstant()
        val n = 30
        val hours = (to.toEpochMilli() - from.toEpochMilli()) / 3_600_000.0
        val moments = TileModel.glideMoments(from, to, (1..n).map { TileModel.glideEase(it / n.toFloat(), hours) }, day)
        val pick = listOf(2, 4, 6, 8, 10, 12, 14, 17, 20, 23, 26, 30)
        val tw = 464; val th = 228; val gap = 12; val under = 36; val top = 46
        val cols = 4
        val sheet = Bitmap.createBitmap(cols * (tw + gap), top + (pick.size / cols) * (th + under + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        cv.drawText("Looked last at 11 PM; back at 7:01 AM: 30 pictures in 5 s (12 shown)", 0f, 34f, text)
        val small = Paint(text).apply { textSize = 22f; color = 0xFFCCCCCC.toInt() }
        val fmt = DateTimeFormatter.ofPattern("h:mm a")
        pick.forEachIndexed { j, k ->
            val at = moments[k - 1]
            val trail = if (k == n) null else if (k == 1) from else moments[k - 2]
            val bmp = tile(date, at, from, trail)
            val x = (j % cols) * (tw + gap); val y = top + (j / cols) * (th + under + gap)
            cv.drawBitmap(Bitmap.createScaledBitmap(bmp, tw, th, true), x.toFloat(), y.toFloat(), null)
            cv.drawText("%.1f s: %s".format(5.0 * k / n, at.atZone(zone).format(fmt)), x.toFloat(), (y + th + 26).toFloat(), small)
        }
        File(Fixtures.root, "docs/reports/PH-1-stars").mkdirs()
        File(Fixtures.root, "docs/reports/PH-1-stars/glide.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
