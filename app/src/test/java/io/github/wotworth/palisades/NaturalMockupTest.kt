package io.github.wotworth.palisades

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Look
import io.github.wotworth.palisades.ui.Palette
import io.github.wotworth.palisades.ui.PalisadesTile
import io.github.wotworth.palisades.ui.TileScene
import io.github.wotworth.palisades.ui.TileSize
import io.github.wotworth.palisades.ui.drawPalisadesTile
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Version 1 (the tile colour) beside version 2 (natural colours), Chris, 13 Dec: the same moments in both,
 * at the S25's density (1 epx = 1 dp = 3 px), written into /mockups/v2. Also version 2 enlarged, because it
 * has to look right zoomed in (Chris, 13 Dec).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w1300dp-h3200dp-port-xxhdpi")
class NaturalMockupTest {
    private val zone = ZoneId.of(PalisadesTokens.Viewpoint.ZONE)
    private val h = Fixtures.horizon
    private val june = Fixtures.day(2027, 6, 21)
    private val december = Fixtures.day(2026, 12, 21)
    private val equinox = Fixtures.day(2027, 3, 20)
    private val out = File(Fixtures.root, "mockups/v2")
    private val v1 = Look.of(Direction.D)
    private val v2 = v1.copy(palette = Palette.NATURAL)

    private val font = FontFamily(Font(R.font.selawik_regular))
    private val fontLight = FontFamily(Font(R.font.selawik_light))
    private fun style(size: Int, color: Color = Color.White, light: Boolean = false) =
        TextStyle(color = color, fontFamily = if (light) fontLight else font, fontSize = size.sp)

    private fun scene(date: LocalDate, at: (SunDay) -> Instant): TileScene {
        val d = SunDay(date, h)
        return TileScene(d, at(d), h, june, december, equinox)
    }
    private fun clock(date: LocalDate, hh: Int, mm: Int) = scene(date) { date.atTime(hh, mm).atZone(zone).toInstant() }

    @Composable
    private fun Sheet(title: String, note: String, rows: List<Pair<String, TileScene>>, size: TileSize = TileSize.WIDE) {
        Box(Modifier.background(Color.Black).padding(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(title, style = style(22, light = true))
                BasicText(note, style = style(12, Color(0xFFBBBBBB)), modifier = Modifier.width(560.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText("", style = style(12), modifier = Modifier.width(92.dp))
                    BasicText("Version 1 (tile colour)", style = style(13), modifier = Modifier.width(size.w.dp))
                    BasicText("Version 2 (natural colours)", style = style(13), modifier = Modifier.width(size.w.dp))
                }
                for ((label, s) in rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(label, style = style(12), modifier = Modifier.width(92.dp))
                        PalisadesTile(s, v1, size, 1f)
                        PalisadesTile(s, v2, size, 1f)
                    }
                }
            }
        }
    }

    private val today = LocalDate.of(2026, 12, 13)

    private val dayRows by lazy {
        listOf(
            "7:45 AM\nsunrise light on the cliffs" to clock(today, 7, 45),
            "10:00 AM\ncliffs in full sun" to clock(today, 10, 0),
            "1:30 PM\nthe Sun comes into view" to clock(today, 13, 30),
            "3:00 PM" to clock(today, 15, 0),
            "3:45 PM\n15 min before it goes behind" to clock(today, 15, 45),
            "4:10 PM\nbehind the cliffs" to clock(today, 16, 10),
            "4:45 PM\nafter sunset" to clock(today, 16, 45),
            "5:15 PM\ndusk" to clock(today, 17, 15),
            "7:00 PM\nnight" to clock(today, 19, 0),
        )
    }

    @Test fun today() {
        captureRoboImage(File(out, "v1-v2-today.png").path) {
            Sheet("13 December, through the day", "The same moments in both versions, wide tile at the phone's real size. Version 1 does not change with the time of day apart from the Sun's dot; version 2 is lit by where the Sun is.", dayRows)
        }
    }

    @Test fun seasons() {
        val rows = listOf(
            "20 Jan\nsnow and ice" to LocalDate.of(2027, 1, 20),
            "26 Apr\nblossom, first leaves" to LocalDate.of(2027, 4, 26),
            "15 Jul\nsummer" to LocalDate.of(2027, 7, 15),
            "26 Oct\nfall colour" to LocalDate.of(2027, 10, 26),
        ).map { (label, d) -> label to scene(d) { it.behindCliffs.minusSeconds(4500) } }
        val morning = listOf(
            "20 Jan, 9:30 AM" to clock(LocalDate.of(2027, 1, 20), 9, 30),
            "26 Apr, 9:30 AM" to clock(LocalDate.of(2027, 4, 26), 9, 30),
            "15 Jul, 9:30 AM" to clock(LocalDate.of(2027, 7, 15), 9, 30),
            "26 Oct, 9:30 AM" to clock(LocalDate.of(2027, 10, 26), 9, 30),
        )
        captureRoboImage(File(out, "v1-v2-seasons.png").path) {
            Sheet("The seasons", "Top four: 75 minutes before the Sun goes behind the cliffs (the cliffs are in their own shade). Bottom four: the same days at 9:30 in the morning, with the Sun on the cliffs.", rows + morning)
        }
    }

    /** One moment of each version at twice the phone's size, for a closer look at the detail. */
    @Test fun closeUp() {
        val rows = listOf("13 Dec, 3:45 PM" to clock(today, 15, 45), "13 Dec, 10:00 AM" to clock(today, 10, 0), "15 Jul, 9:30 AM" to clock(LocalDate.of(2027, 7, 15), 9, 30))
        captureRoboImage(File(out, "v1-v2-closeup.png").path) {
            Box(Modifier.background(Color.Black).padding(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText("Close up (twice the phone's size)", style = style(22, light = true))
                    for ((label, sc) in rows) {
                        BasicText(label, style = style(13))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PalisadesTile(sc, v1, TileSize.WIDE, 2f)
                            PalisadesTile(sc, v2, TileSize.WIDE, 2f)
                        }
                    }
                }
            }
        }
    }

    /** A wide tile drawn off screen, [px] pixels to the epx (3 is the phone). */
    private fun bitmap(s: TileScene, look: Look, px: Int): ImageBitmap {
        val density = Density(1f)
        val measurer = TextMeasurer(createFontFamilyResolver(RuntimeEnvironment.getApplication()), density, LayoutDirection.Ltr)
        val w = (TileSize.WIDE.w * px).toInt(); val h = (TileSize.WIDE.h * px).toInt()
        val image = ImageBitmap(w, h)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
            drawPalisadesTile(s, look, TileSize.WIDE, measurer)
        }
        return image
    }

    /**
     * Pieces of version 2's phone-size wide tile enlarged four times, the way a tablet enlarges a picture
     * when you pinch it: each piece is 280 x 120 of the tile's 696 x 342 pixels.
     */
    @Test fun zoom() {
        val rows = listOf(
            Triple("13 Dec, 10:00 AM: the middle of the cliffs, in the Sun", clock(today, 10, 0), IntOffset(300, 180)),
            Triple("13 Dec, 3:45 PM: the left of the cliffs, the Sun about to go behind them", clock(today, 15, 45), IntOffset(60, 185)),
            Triple("20 Jan, 9:30 AM: ice on the river", clock(LocalDate.of(2027, 1, 20), 9, 30), IntOffset(300, 200)),
            Triple("26 Apr, 9:30 AM: blossom and first leaves", clock(LocalDate.of(2027, 4, 26), 9, 30), IntOffset(300, 180)),
            Triple("15 Jul, 9:30 AM: summer", clock(LocalDate.of(2027, 7, 15), 9, 30), IntOffset(300, 180)),
            Triple("26 Oct, 9:30 AM: fall colour", clock(LocalDate.of(2027, 10, 26), 9, 30), IntOffset(300, 180)),
        ).map { (label, sc, at) -> Triple(label, bitmap(sc, v2, 3), at) }
        val piece = IntSize(280, 120)
        captureRoboImage(File(out, "v2-zoom.png").path) {
            Box(Modifier.background(Color.Black).padding(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText("Version 2 zoomed in four times", style = style(22, light = true))
                    BasicText("Each picture is a piece of the phone-size wide tile (280 by 120 of its 696 by 342 pixels) enlarged four times, as a tablet does when you pinch. The white marks and the text are the tile's own.",
                        style = style(12, Color(0xFFBBBBBB)), modifier = Modifier.width(370.dp))
                    for ((label, image, at) in rows) {
                        BasicText(label, style = style(13))
                        Image(BitmapPainter(image, at, piece, FilterQuality.High), null, Modifier.size(Dp(piece.width * 4 / 3f), Dp(piece.height * 4 / 3f)), contentScale = ContentScale.FillBounds)
                    }
                }
            }
        }
    }

    /** What one wide picture costs to draw in each version (on the test machine, not the phone), printed for the report. */
    @Test fun cost() {
        val s = clock(today, 15, 45)
        fun measure(look: Look): Pair<Long, Int> {
            repeat(3) { bitmap(s, look, 3) }
            val t0 = System.nanoTime()
            var bmp = bitmap(s, look, 3)
            repeat(4) { bmp = bitmap(s, look, 3) }
            val ms = (System.nanoTime() - t0) / 5_000_000
            val bytes = java.io.ByteArrayOutputStream().also { bmp.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }.size()
            return ms to bytes / 1024
        }
        val a = measure(v1); val b = measure(v2)
        println("NATURAL-COST wide 696x342: v1 ms=${a.first} kB=${a.second}; v2 ms=${b.first} kB=${b.second}")
    }

    @Test fun sizes() {
        val s = clock(today, 15, 45)
        val m = clock(today, 10, 0)
        captureRoboImage(File(out, "v2-sizes.png").path) {
            Box(Modifier.background(Color.Black).padding(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText("Version 2 at the three tile sizes", style = style(22, light = true))
                    BasicText("13 December, 3:45 PM (top) and 10:00 AM (bottom): medium, wide, large.", style = style(12, Color(0xFFBBBBBB)))
                    for (sc in listOf(s, m)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        for (size in TileSize.entries) PalisadesTile(sc, v2, size, 1f)
                    }
                }
            }
        }
    }
}
