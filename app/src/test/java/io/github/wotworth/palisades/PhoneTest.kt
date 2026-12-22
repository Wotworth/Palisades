package io.github.wotworth.palisades

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.MetroTheme
import io.github.wotworth.palisades.ui.Palette
import io.github.wotworth.palisades.ui.SettingsPage
import io.github.wotworth.palisades.ui.TileSize
import io.github.wotworth.palisades.ui.dotTrack
import io.github.wotworth.palisades.ui.stillForScreenshots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * PH1-01, PH1-04, ANI-01, GFX-08: what the phone shows, drawn by the app's own off-screen renderer (the
 * provider's pictures) and its settings page. Version 1's pictures go to docs/reports/PH-1 (the PH-1
 * report); version 2's, and the settings page with the choice between the two, to docs/reports/PH-1-natural.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w360dp-h780dp-port-xxhdpi")
class PhoneTest {
    private val out = File(Fixtures.root, "docs/reports/PH-1").apply { mkdirs() }
    private val outNatural = File(Fixtures.root, "docs/reports/PH-1-natural").apply { mkdirs() }
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val px = 3f   // the S25: 1080 px / 360 epx
    private val v1 = TileSettings(palette = Palette.ACCENT)
    private val accent = PalisadesTokens.Colors.ACCENT

    private fun at(m: Int, d: Int, h: Int, min: Int) = LocalDateTime.of(2027, m, d, h, min).atZone(TileModel.zone).toInstant()
    private fun dec11(h: Int, min: Int) = LocalDateTime.of(2026, 12, 11, h, min).atZone(TileModel.zone).toInstant()

    /** The app at one moment, drawing at once (no background thread in a test). */
    private fun engineAt(t: Instant) = TileEngine(c, TileEngine.DIRECT) { t }

    private fun decode(f: File): Bitmap = BitmapFactory.decodeFile(f.path)

    /**
     * Version 1's glide as the app draws it (TileEngine.composeGlide): back layer, the dot gliding along its track (eased), the front
     * layer, the leaves drifting down. Returns the frame at [progress] (0..1).
     */
    private fun launcherFrame(e: TileEngine, tile: TileSize, progress: Float, accent: Long): Bitmap {
        val s = e.update()
        val w = (tile.w * px).toInt(); val h = (tile.h * px).toInt()
        val back = TileEngine.render(c, e.scene(s, accent), s.settings, tile, w, h, Layer.BACK)
        val front = TileEngine.render(c, e.scene(s, accent), s.settings, tile, w, h, Layer.FRONT)
        val leaves = TileEngine.render(c, e.scene(s, accent), s.settings, tile, w, h, Layer.LEAVES)
        val track = dotTrack(e.scene(s, accent), s.settings.look(), tile, s.glideFrom?.let { Instant.ofEpochMilli(it) }, Instant.ofEpochMilli(s.dotAt ?: 0))
        return TileEngine.composeGlide(back, front, leaves, track, tile, px, progress)
    }

    @Test fun layersMakeTheFullPicture() {
        // Version 1, a fall afternoon with leaves, the dot mid-path.
        SettingsStore(c).put(v1)
        val e = engineAt(at(10, 20, 16, 50))
        val s = e.update()
        val tile = TileSize.WIDE
        val w = (tile.w * px).toInt(); val h = (tile.h * px).toInt()
        val full = TileEngine.render(c, e.scene(s, accent), s.settings, tile, w, h, Layer.FULL)
        val layered = launcherFrame(e, tile, 1f, accent)
        var differ = 0
        for (y in 0 until h) for (x in 0 until w) {
            val p = full.getPixel(x, y); val q = layered.getPixel(x, y)
            val d = (0..2).maxOf { k -> abs(((p shr (8 * k)) and 0xFF) - ((q shr (8 * k)) and 0xFF)) }
            if (d > 24) differ++
        }
        // Only edge pixels may differ (anti-aliasing of the dot, and leaves drawn over a tick mark).
        assertTrue("$differ of ${w * h} pixels differ", differ < w * h / 200)
    }

    private fun strip(frames: List<Bitmap>, gap: Int = 12): Bitmap {
        val strip = Bitmap.createBitmap(frames[0].width, frames.size * (frames[0].height + gap) - gap, Bitmap.Config.ARGB_8888)
        Canvas(strip).apply { drawColor(0xFF000000.toInt()); frames.forEachIndexed { i, f -> drawBitmap(f, 0f, (i * (f.height + gap)).toFloat(), null) } }
        return strip
    }

    /** ANI-01, version 1, as the launcher would play it: 4:45 to 5:00 PM on 20 Oct, five frames, plus all three sizes on Start's accent. */
    @Test fun phonePictures() {
        SettingsStore(c).put(v1)
        val e0 = engineAt(at(10, 20, 16, 45)); e0.update()
        val e = engineAt(at(10, 20, 17, 0))
        e.update()
        val frames = listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { launcherFrame(e, TileSize.WIDE, it, accent) }
        val gap = 12
        File(out, "glide-frames.png").outputStream().use { strip(frames, gap).compress(Bitmap.CompressFormat.PNG, 100, it) }

        // The three sizes as the provider draws them, on another accent (the launcher passes the tile's colour).
        val d = engineAt(dec11(15, 7))
        val st = d.update()
        val pics = TileSize.entries.map { t -> TileEngine.render(c, d.scene(st, 0xFFE51400), st.settings, t, (t.w * px).toInt(), (t.h * px).toInt(), Layer.FULL) }
        val sheet = Bitmap.createBitmap(pics.sumOf { it.width } + gap * 2, pics.maxOf { it.height }, Bitmap.Config.ARGB_8888)
        Canvas(sheet).apply { drawColor(0xFF000000.toInt()); var x = 0f; pics.forEach { drawBitmap(it, x, 0f, null); x += it.width + gap } }
        File(out, "provider-sizes.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * ANI-01, version 2, as the launcher plays it: the same quarter hour (4:45 to 5:00 PM on 20 Oct) at the S25's wide size:
     * the picture shown before, then glide pictures 5, 10, 15 and 20 of 20 (the last is the new tile).
     */
    @Test fun naturalGlide() {
        SettingsStore(c).put(TileSettings())
        val tile = TileSize.WIDE; val w = 696; val h = 342
        val e0 = engineAt(at(10, 20, 16, 45))
        e0.remember(tile, w, h)                           // the tile on Start: the launcher asked for this size
        val s0 = e0.update()
        val old = decode(e0.picture(s0, tile, w, h, accent, Layer.FULL))
        val e = engineAt(at(10, 20, 17, 0))
        val s = e.update()                                // draws the glide and the new picture for that size
        val n = PalisadesTokens.Animation.GLIDE_FRAMES
        assertEquals(n, e.glideFrames(s, tile))
        assertEquals(s0.version, s.glideFromVersion)
        val files = e.glide(s, tile, w, h, accent)
        assertEquals(n, files.size)
        val frames = listOf(old) + listOf(n / 4, n / 2, 3 * n / 4, n).map { decode(files[it - 1]) }
        File(outNatural, "glide.png").outputStream().use { strip(frames).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val font = FontFamily(Font(R.font.selawik_regular))
    private val fontLight = FontFamily(Font(R.font.selawik_light))
    private fun style(size: Int, color: Color = Color.White, light: Boolean = false) =
        TextStyle(color = color, fontFamily = if (light) fontLight else font, fontSize = size.sp)

    /**
     * GFX-08, PH1-02: version 2 through one day (11 Dec), each picture as the provider hands it to the launcher at the
     * S25's wide size, for the kind of moment named beside it.
     */
    @Config(qualifiers = "w520dp-h1100dp-port-xxhdpi")
    @Test fun naturalDay() {
        SettingsStore(c).put(TileSettings())
        val tile = TileSize.WIDE; val w = 696; val h = 342
        // The first quarter hour with the Sun in the picture, found the way the app does: it has glide pictures.
        var sunIn = dec11(12, 0)
        engineAt(sunIn).update()
        do {
            sunIn = sunIn.plusSeconds(15 * 60)
            assertTrue("the Sun comes into the wide tile's picture before it goes behind the cliffs", sunIn.isBefore(dec11(16, 0)))
            val e = engineAt(sunIn)
        } while (e.glideFrames(e.update(), tile) == 0)
        println("NATURAL-SUN-IN wide, 11 Dec: the first glide is at ${DateTimeFormatter.ofPattern("h:mm a").format(sunIn.atZone(TileModel.zone))}")
        val moments = listOf(
            Triple(dec11(3, 0), "night-", "night: the real stars, turning (a new picture each quarter hour while seen)"),
            Triple(dec11(5, 45), "sky-", "first light, the first of the day's quarter hours"),
            Triple(dec11(6, 45), "sky-", "dawn"),
            Triple(dec11(7, 15), "sky-", "sunrise, behind you: the light reaches the cliff top"),
            Triple(dec11(9, 30), "sky-", "morning: the cliffs in full sun"),
            Triple(sunIn, "sky-", "the Sun comes into the picture; from here on the tile glides"),
            Triple(dec11(15, 7), "sky-", "afternoon"),
            Triple(dec11(15, 52), "sky-", "the last quarter hour before the Sun goes behind the cliffs"),
            Triple(dec11(16, 15), "dusk-", "behind the Palisades: the set marker"),
            Triple(dec11(16, 45), "dusk-", "after sunset"),
            Triple(dec11(17, 30), "dusk-", "dusk"),
            Triple(dec11(21, 0), "night-", "night: the stars of the evening sky"),
        )
        val time = DateTimeFormatter.ofPattern("h:mm a")
        val shots = moments.map { (t, slot, note) ->
            val e = engineAt(t)
            val s = e.update()
            assertTrue("${s.slot} at $t", s.slot.startsWith(slot))
            Triple(time.format(t.atZone(TileModel.zone)), note, decode(e.picture(s, tile, w, h, accent, Layer.FULL)).asImageBitmap())
        }
        captureRoboImage(File(outNatural, "day.png").path) {
            Box(Modifier.background(Color.Black).padding(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText("Natural colours through 11 December", style = style(22, light = true))
                    BasicText("Each picture is the one the app hands the launcher at that time, at the phone's wide size.", style = style(12, Color(0xFFBBBBBB)))
                    for (pair in shots.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((label, note, image) in pair) Column(Modifier.width((w / px).dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Image(image, null, Modifier.size((w / px).dp, (h / px).dp), contentScale = ContentScale.FillBounds)
                            BasicText("$label: $note", style = style(11, Color(0xFFDDDDDD)))
                        }
                    }
                }
            }
        }
    }

    /** PH1-04, GFX-08: the settings page with the look chosen each way, and with live updates off. */
    @Config(qualifiers = "w360dp-h1150dp-port-xxhdpi")   // taller than the phone, to show the whole page: on the phone it scrolls
    @Test fun settingsPage() {
        stillForScreenshots = true
        val e = engineAt(dec11(15, 7))
        val w = (TileSize.WIDE.w * px).toInt(); val h = (TileSize.WIDE.h * px).toInt()
        val pages = listOf(
            "settings" to TileSettings(),
            "settings-tile-colour" to v1,
            "settings-off" to TileSettings(Direction.B, solsticePaths = false, seasonal = false, live = false),
        )
        for ((name, settings) in pages) {
            SettingsStore(c).put(settings)
            val s = e.update()
            assertEquals(settings, s.settings)
            // The preview is the launcher's own picture of the wide tile.
            val preview = decode(e.picture(s, TileSize.WIDE, w, h, PalisadesTokens.Page.PREVIEW_ACCENT, Layer.FULL)).asImageBitmap()
            // The first page also shows where the phone reports its last redraw; the figure is an example
            // (the session machine's wide-tile glide), not a phone's.
            val cost = if (name == "settings") DrawCost(20, 2124) else null
            captureRoboImage(File(outNatural, "$name.png").path) {
                MetroTheme { SettingsPage(s.settings, preview, "0.1.20", cost) {} }
            }
        }
        SettingsStore(c).put(TileSettings())
    }
}
