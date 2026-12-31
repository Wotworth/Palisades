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
import io.github.wotworth.palisades.ui.shadeRead
import io.github.wotworth.palisades.ui.shadeTable
import io.github.wotworth.palisades.ui.viewFor
import android.graphics.BitmapFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.time.Instant
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * LIT-01 (Chris, 31 Dec 2026, with his photo of the cliffs lit from the top down just after sunrise):
 * docs/reports/PH-1-sunrise/morning.png, the wide tile on 31 Dec from before sunrise until the whole slope is lit,
 * as v0.1.20 drew it (left) and with the hills' shadow (right). glide.png: Chris, 31 Dec, "It still either seems
 * illuminated or not vs a drifting line": a glide through it, the shadow's edge moving down picture by picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class SunriseLightMockupTest {
    private val c = ApplicationProvider.getApplicationContext<Application>()
    private val h = Fixtures.horizon
    private val zone = TileModel.zone

    @Test fun morning() {
        val date = LocalDate.of(2026, 12, 31)
        val day = SunDay(date, h)
        val (jun, dec, eq) = TileModel.referenceDays(date, h)
        val times = listOf(7 to 12, 7 to 18, 7 to 23, 7 to 28, 7 to 35, 7 to 45)
        val tw = 696; val th = 342; val gap = 20; val label = 44; val top = 50
        val sheet = Bitmap.createBitmap(2 * tw + gap, top + times.size * (th + label + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 30f; typeface = Typeface.DEFAULT }
        val grey = Paint(text).apply { color = 0xFFBBBBBB.toInt() }
        cv.drawText("Before (v0.1.20)", 0f, 36f, grey)
        cv.drawText("With the hills' shadow", (tw + gap).toFloat(), 36f, grey)
        val fmt = DateTimeFormatter.ofPattern("h:mm a")
        val table = File(Fixtures.root, "app/src/main/assets/shade.csv").inputStream().use { Shade.parse(it) }
        try {
            times.forEachIndexed { i, (hh, mm) ->
                val at = LocalDateTime.of(date, java.time.LocalTime.of(hh, mm)).atZone(zone).toInstant()
                val scene = TileScene(day, at, h, jun, dec, eq)
                val y = top + i * (th + label + gap)
                val el = day.pos(at).elevation
                for (k in 0..1) {
                    shadeTable = if (k == 0) null else table
                    shadeRead = true
                    val bmp = TileEngine.render(c, scene, TileSettings(), TileSize.WIDE, tw, th, Layer.FULL)
                    val x = k * (tw + gap)
                    cv.drawText("%s   Sun %.1f°".format(at.atZone(zone).format(fmt), el), x.toFloat(), y + 32f, text)
                    cv.drawBitmap(bmp, x.toFloat(), (y + label).toFloat(), null)
                }
            }
        } finally {
            shadeTable = table; shadeRead = true
        }
        File(Fixtures.root, "docs/reports/PH-1-sunrise/morning.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * LIT-01: a glide from 7:15 to 7:45 on 31 Dec moves the shadow's edge down the cliffs: a spot high on the face
     * lights up several pictures before one at the foot of the slope (a fade between two pictures would light
     * them together). Also the picture changes every 3 minutes while the light comes down.
     */
    @Test fun glide() {
        shadeTable = null; shadeRead = false
        val date = LocalDate.of(2026, 12, 31)
        val day = SunDay(date, h)
        val set = TileSettings()
        fun t(hh: Int, mm: Int): Instant = LocalDateTime.of(date, java.time.LocalTime.of(hh, mm)).atZone(zone).toInstant()
        val a = TileModel.next(null, t(7, 15), day, set)
        val b = TileModel.next(null, t(7, 45), day, set)
        val mid = TileModel.next(null, t(7, 22), day, set)
        assertTrue(mid.slot, mid.slot.startsWith("sky-r"))
        assertEquals(t(7, 24), TileModel.nextUpdate(t(7, 22), day, set))
        val start = TileModel.nextUpdate(t(7, 15), day, set)
        println("SUNRISE-NEXT from 7:15 the next picture is due at ${start.atZone(zone).toLocalTime()} (Sun ${"%.2f".format(day.pos(start).elevation)})")
        assertTrue(start.isAfter(t(7, 15)) && start.isBefore(t(7, 20)) && day.pos(start).elevation >= PalisadesTokens.Live.RISE_FROM_EL)
        val g = TileModel.seenFrom(a, b)
        val now = t(7, 45)
        // The launcher has called "seen": glides are as contract 4 has them.
        c.getSharedPreferences("view", android.content.Context.MODE_PRIVATE).edit().putBoolean("on", true).commit()
        val engine = TileEngine(c, TileEngine.DIRECT) { now }
        val files = engine.glide(g, TileSize.WIDE, 696, 342, PalisadesTokens.Colors.ACCENT)
        val frames = files.map { BitmapFactory.decodeFile(it.path) }
        // Two spots at azimuth 250: high on the face and low on the slope.
        val (jun, dec, eq) = TileModel.referenceDays(date, h)
        val view = viewFor(TileScene(day, t(7, 45), h, jun, dec, eq), set.look(), TileSize.WIDE)
        val px = 696f / TileSize.WIDE.w
        val x = (view.x(250.0) * px).toInt(); val top = h.angleAt(250.0)
        fun red(bm: Bitmap, el: Double): Int { val y = (view.y(el) * px).toInt(); var s0 = 0
            for (dx in -3..3) for (dy in -1..1) { val p = bm.getPixel(x + dx, y + dy); s0 += (p shr 16 and 0xFF) - (p and 0xFF) }; return s0 }
        fun half(el: Double): Int { val v = frames.map { red(it, el) }; val mid = (v.first() + v.last()) / 2; return v.indexOfFirst { it >= mid } }
        val high = half(top * 0.8); val low = half(top * 0.15)
        println("SUNRISE-GLIDE spot at 0.8 of the height lights at picture ${high + 1}, at 0.15 at picture ${low + 1} of ${frames.size}")
        // The report's strip: 8 of the pictures.
        val pick = listOf(1, 6, 7, 8, 9, 10, 11, 13)
        val tw = 464; val th = 228; val gap = 12; val under = 36; val top0 = 46
        val sheet = Bitmap.createBitmap(4 * (tw + gap), top0 + 2 * (th + under + gap), Bitmap.Config.ARGB_8888)
        val cv = Canvas(sheet)
        cv.drawColor(0xFF000000.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 30f; typeface = Typeface.DEFAULT }
        cv.drawText("31 Dec: looked at 7:15, again at 7:45: ${frames.size} pictures; 8 shown, while the light comes down", 0f, 34f, text)
        val small = Paint(text).apply { textSize = 22f; color = 0xFFCCCCCC.toInt() }
        pick.forEachIndexed { j, k ->
            val x0 = (j % 4) * (tw + gap); val y0 = top0 + (j / 4) * (th + under + gap)
            cv.drawBitmap(Bitmap.createScaledBitmap(frames[k - 1], tw, th, true), x0.toFloat(), y0.toFloat(), null)
            cv.drawText("picture $k", x0.toFloat(), (y0 + th + 26).toFloat(), small)
        }
        File(Fixtures.root, "docs/reports/PH-1-sunrise/glide.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("the light comes down: high $high, low $low", low - high >= 4)
    }
}
