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
 * as v0.1.20 drew it (left) and with the hills' shadow (right).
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
}
