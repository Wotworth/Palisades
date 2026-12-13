package io.github.wotworth.palisades

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.Palette
import io.github.wotworth.palisades.ui.TileSize
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.util.Random

/** PH1-01: the quick PNG writer hands the launcher exactly the pixels that were drawn. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class FastPngTest {
    private val c: Context get() = ApplicationProvider.getApplicationContext()

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    /** Written, then read back by Android's own PNG reader (the launcher's). */
    private fun roundTrip(px: IntArray, w: Int, h: Int): IntArray {
        val out = ByteArrayOutputStream()
        assertTrue(FastPng.write(px, w, h, out))
        val bytes = out.toByteArray()
        val back = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(w, back.width); assertEquals(h, back.height)
        return pixels(back)
    }

    @Test fun keepsEveryPixelOfBothLooks() {
        val now = LocalDateTime.of(2026, 12, 11, 15, 7).atZone(TileModel.zone).toInstant()
        for (palette in Palette.entries) {
            SettingsStore(c).put(TileSettings(palette = palette))
            val e = TileEngine(c, TileEngine.DIRECT) { now }
            val s = e.update()
            for ((tile, w, h) in listOf(Triple(TileSize.WIDE, 437, 210), Triple(TileSize.MEDIUM, 165, 165))) {
                val drawn = pixels(TileEngine.render(c, e.scene(s, PalisadesTokens.Colors.ACCENT), s.settings, tile, w, h, Layer.FULL))
                assertArrayEquals("$palette $tile", drawn, roundTrip(drawn, w, h))
                // The engine's own file for the launcher is the same picture.
                val file = e.picture(s, tile, w, h, PalisadesTokens.Colors.ACCENT, Layer.FULL)
                assertArrayEquals("$palette $tile, the launcher's file", drawn, pixels(BitmapFactory.decodeFile(file.path)))
            }
        }
    }

    @Test fun keepsAnyPixels() {
        val random = Random(7)
        for ((w, h) in listOf(1 to 1, 1 to 9, 17 to 5, 64 to 64, 301 to 2)) {
            // Every kind of row: noise, flat colour, a ramp across and a ramp down.
            val px = IntArray(w * h) { i ->
                val x = i % w; val y = i / w
                0xFF000000.toInt() or when (y % 4) {
                    0 -> random.nextInt(0x1000000)
                    1 -> 0x10893E
                    2 -> ((x * 7) and 0xFF) * 0x010101
                    else -> ((y * 37) and 0xFF) shl 16 or ((x * 3) and 0xFF)
                }
            }
            assertArrayEquals("$w x $h", px, roundTrip(px, w, h))
        }
    }

    /** A layer with see-through parts isn't this writer's: nothing is written, and the engine uses Android's writer. */
    @Test fun leavesSeeThroughPicturesToAndroid() {
        val px = IntArray(12) { 0xFF336699.toInt() }.also { it[5] = 0x80336699.toInt() }
        val out = ByteArrayOutputStream()
        assertFalse(FastPng.write(px, 4, 3, out))
        assertEquals(0, out.size())
        // The front layer (cliffs on a see-through sky) still comes out right through the engine.
        val now = LocalDateTime.of(2026, 12, 11, 15, 7).atZone(TileModel.zone).toInstant()
        SettingsStore(c).put(TileSettings())
        val e = TileEngine(c, TileEngine.DIRECT) { now }
        val s = e.update()
        val front = BitmapFactory.decodeFile(e.picture(s, TileSize.WIDE, 437, 210, PalisadesTokens.Colors.ACCENT, Layer.FRONT).path)
        assertEquals("see-through sky", 0, front.getPixel(200, 6) ushr 24)
        assertEquals("opaque river", 255, front.getPixel(200, 205) ushr 24)
    }
}
