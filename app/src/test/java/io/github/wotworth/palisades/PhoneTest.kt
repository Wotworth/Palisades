package io.github.wotworth.palisades

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Layer
import io.github.wotworth.palisades.ui.MetroTheme
import io.github.wotworth.palisades.ui.SettingsPage
import io.github.wotworth.palisades.ui.TileSize
import io.github.wotworth.palisades.ui.dotRadius
import io.github.wotworth.palisades.ui.dotTrack
import io.github.wotworth.palisades.ui.stillForScreenshots
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import kotlin.math.abs

/**
 * PH1-01, PH1-04, ANI-01: what the phone shows, drawn by the app's own off-screen renderer (the
 * provider's pictures) and its settings page. Images go to docs/reports for the PH-1 report.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w360dp-h780dp-port-xxhdpi")
class PhoneTest {
    private val out = File(Fixtures.root, "docs/reports/PH-1").apply { mkdirs() }
    private val c: Context get() = ApplicationProvider.getApplicationContext()
    private val px = 3f   // the S25: 1080 px / 360 epx

    private fun at(m: Int, d: Int, h: Int, min: Int) = LocalDateTime.of(2027, m, d, h, min).atZone(TileModel.zone).toInstant()

    private fun engineAt(t: Instant) = TileEngine(c) { t }

    /**
     * The launcher's job, done here: back layer, the dot gliding along its track (eased), the front
     * layer, the leaves drifting down. Returns the frame at [progress] (0..1).
     */
    private fun launcherFrame(e: TileEngine, tile: TileSize, progress: Float, accent: Long): Bitmap {
        val s = e.state().first
        val w = (tile.w * px).toInt(); val h = (tile.h * px).toInt()
        val back = TileEngine.render(c, e.scene(s, accent), s.settings, tile, w, h, Layer.BACK)
        val front = TileEngine.render(c, e.scene(s, accent), s.settings, tile, w, h, Layer.FRONT)
        val leaves = TileEngine.render(c, e.scene(s, accent), s.settings, tile, w, h, Layer.LEAVES)
        val out = back.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val track = dotTrack(e.scene(s, accent), s.settings.look(), tile, s.glideFrom?.let { Instant.ofEpochMilli(it) }, Instant.ofEpochMilli(s.dotAt ?: 0))
        val eased = 1f - (1f - progress).let { it * it * it }
        if (track.isNotEmpty()) {
            val t0 = track.first().t.toEpochMilli(); val t1 = track.last().t.toEpochMilli()
            val t = t0 + ((t1 - t0) * eased).toLong()
            val i = track.indexOfLast { it.t.toEpochMilli() <= t }.coerceAtLeast(0)
            val a = track[i]; val b = track[minOf(i + 1, track.size - 1)]
            val f = if (b.t == a.t) 0f else (t - a.t.toEpochMilli()).toFloat() / (b.t.toEpochMilli() - a.t.toEpochMilli())
            val x = a.x + (b.x - a.x) * f; val y = a.y + (b.y - a.y) * f
            // The dot as the handoff describes it: a halo (radial gradient), then the disc.
            val r = dotRadius(tile) * px
            val sun = PalisadesTokens.Colors.SUN.toInt()
            val l = PalisadesTokens.Light
            fun withAlpha(a: Float) = (sun and 0xFFFFFF) or ((a * 255).toInt() shl 24)
            canvas.drawCircle(x * px, y * px, r * l.HALO_RADIUS, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.RadialGradient(x * px, y * px, r * l.HALO_RADIUS,
                    intArrayOf(withAlpha(l.HALO_ALPHA), withAlpha(l.HALO_ALPHA * 0.45f), 0), floatArrayOf(0f, 0.35f, 1f), android.graphics.Shader.TileMode.CLAMP)
            })
            canvas.drawCircle(x * px, y * px, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sun })
        }
        canvas.drawBitmap(front, 0f, 0f, null)
        canvas.drawBitmap(leaves, 0f, -PalisadesTokens.Animation.LEAF_DRIFT_EPX * px * (1f - eased), null)
        return out
    }

    @Test fun layersMakeTheFullPicture() {
        // A fall afternoon with leaves, the dot mid-path.
        val e = engineAt(at(10, 20, 16, 50))
        val s = e.state().first
        val tile = TileSize.WIDE
        val w = (tile.w * px).toInt(); val h = (tile.h * px).toInt()
        val full = TileEngine.render(c, e.scene(s, PalisadesTokens.Colors.ACCENT), s.settings, tile, w, h, Layer.FULL)
        val layered = launcherFrame(e, tile, 1f, PalisadesTokens.Colors.ACCENT)
        var differ = 0
        for (y in 0 until h) for (x in 0 until w) {
            val p = full.getPixel(x, y); val q = layered.getPixel(x, y)
            val d = (0..2).maxOf { k -> abs(((p shr (8 * k)) and 0xFF) - ((q shr (8 * k)) and 0xFF)) }
            if (d > 24) differ++
        }
        // Only edge pixels may differ (anti-aliasing of the dot, and leaves drawn over a tick mark).
        assertTrue("$differ of ${w * h} pixels differ", differ < w * h / 200)
    }

    /** ANI-01 as the launcher would play it: 4:45 to 5:00 PM on 20 Oct, five frames, plus all three sizes on Start's accent. */
    @Test fun phonePictures() {
        val e0 = engineAt(at(10, 20, 16, 45)); e0.state()
        val e = engineAt(at(10, 20, 17, 0))
        e.state()
        val frames = listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { launcherFrame(e, TileSize.WIDE, it, PalisadesTokens.Colors.ACCENT) }
        val gap = 12
        val strip = Bitmap.createBitmap(frames[0].width, frames.size * (frames[0].height + gap) - gap, Bitmap.Config.ARGB_8888)
        Canvas(strip).apply { drawColor(0xFF000000.toInt()); frames.forEachIndexed { i, f -> drawBitmap(f, 0f, (i * (f.height + gap)).toFloat(), null) } }
        File(out, "glide-frames.png").outputStream().use { strip.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // The three sizes as the provider draws them, on another accent (the launcher passes the tile's colour).
        val d = engineAt(LocalDateTime.of(2026, 12, 11, 15, 7).atZone(TileModel.zone).toInstant())
        val st = d.state().first
        val pics = TileSize.entries.map { t -> TileEngine.render(c, d.scene(st, 0xFFE51400), st.settings, t, (t.w * px).toInt(), (t.h * px).toInt(), Layer.FULL) }
        val sheet = Bitmap.createBitmap(pics.sumOf { it.width } + gap * 2, pics.maxOf { it.height }, Bitmap.Config.ARGB_8888)
        Canvas(sheet).apply { drawColor(0xFF000000.toInt()); var x = 0f; pics.forEach { drawBitmap(it, x, 0f, null); x += it.width + gap } }
        File(out, "provider-sizes.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun settingsPage() {
        stillForScreenshots = true
        val e = engineAt(LocalDateTime.of(2026, 12, 11, 15, 7).atZone(TileModel.zone).toInstant())
        for ((name, settings) in listOf("settings" to TileSettings(), "settings-off" to TileSettings(Direction.B, solsticePaths = false, seasonal = false, live = false))) {
            SettingsStore(c).put(settings)
            val s = e.state().first
            captureRoboImage(File(out, "$name.png").path) {
                MetroTheme { SettingsPage(s.settings, e.scene(s, PalisadesTokens.Page.PREVIEW_ACCENT), "0.1.1") {} }
            }
        }
        SettingsStore(c).put(TileSettings())
    }
}
