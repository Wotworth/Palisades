package io.github.wotworth.palisades

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import io.github.wotworth.palisades.ui.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDateTime

/**
 * PH1-02, ANI-01 with wp-launcher's tile contract 4 (its docs/tile-contract.md section 5b; Chris's choices of
 * 20 Dec, 1a 2a 3a): the tile changes only when it is seen, gliding from the picture last seen to now.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class TileSeenTest {
    private var now: Instant = at(11, 13, 7)
    private lateinit var engine: TileEngine
    private val base = "content://${PalisadesTokens.Launcher.AUTHORITY}"
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val dir get() = java.io.File(ctx.cacheDir, "tile")

    private fun at(day: Int, h: Int, m: Int) = LocalDateTime.of(2026, 12, day, h, m).atZone(TileModel.zone).toInstant()

    @Before fun setUp() {
        SettingsStore(ctx).put(TileSettings())
        engine = TileEngine(ctx, TileEngine.DIRECT) { now }
    }

    private fun provider() = Robolectric.buildContentProvider(TileProviderTest.Fake::class.java)
        .create(PalisadesTokens.Launcher.AUTHORITY).get().also { it.e = engine }

    data class Info(val version: Long, val next: LocalDateTime, val frames: Int, val glideMs: Long, val glideFrom: Long, val onView: Int)

    private fun info(p: TileProvider) = p.query(Uri.parse("$base/info"), null, null, null, null)!!.use { c ->
        c.moveToFirst()
        Info(c.getLong(1), Instant.ofEpochMilli(c.getLong(3)).atZone(TileModel.zone).toLocalDateTime(), c.getInt(6), c.getLong(7), c.getLong(8),
            c.getInt(c.getColumnIndexOrThrow("on_view")))
    }

    private fun seen(p: TileProvider, shown: Long, size: String = "wide", w: Int = 696, h: Int = 342): Long =
        p.call("seen", null, Bundle().apply { putLong("shown", shown); putString("size", size); putInt("w", w); putInt("h", h) })!!.getLong("version")

    private fun tile(p: TileProvider, q: String = ""): Bitmap =
        p.openFile(Uri.parse("$base/tile?size=wide&w=696&h=342$q"), "r").use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor) }

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    /** The launcher's first look: the picture of now, which it then reads, and nothing to glide from. */
    private fun start(p: TileProvider): Long {
        val v = info(p).version
        tile(p)
        assertEquals("the picture of now is already the one shown", v, seen(p, v))
        return v
    }

    @Test fun infoSaysOnView() {
        val p = provider()
        assertEquals(1, info(p).onView)
        assertFalse(engine.onView)
        start(p)
        assertTrue("the launcher has said the tile was seen", engine.onView)
        // The next change is the next quarter hour: the launcher calls again then if the tile is still on screen.
        assertEquals(LocalDateTime.of(2026, 12, 11, 13, 15), info(p).next)
    }

    /** Nothing changed since the picture shown: the same version straight back, nothing drawn. */
    @Test fun nothingNewIsQuick() {
        val p = provider()
        val v0 = start(p)
        now = at(11, 13, 14)
        val files = dir.list()!!.toSet()
        assertEquals(v0, seen(p, v0))
        assertEquals(files, dir.list()!!.toSet())
    }

    /** Away two hours: the Sun glides from where it was seen to now, longer than a quarter hour's glide (Chris's 2a). */
    @Test fun twoHoursAwayGlidesFromThePictureSeen() {
        val p = provider()
        val v0 = start(p)
        val old = tile(p)
        now = at(11, 15, 7)
        // Off screen meanwhile: reading /info (as the launcher does after a settings notify) draws nothing.
        assertEquals(v0, info(p).version)
        val resolver = Shadows.shadowOf(ctx.contentResolver)
        resolver.notifiedUris.clear()
        val t0 = System.nanoTime()
        val v1 = seen(p, v0)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue(v1 != v0)
        assertEquals("no notify for a version made inside seen", 0, resolver.notifiedUris.size)
        val i = info(p)
        assertEquals(v1, i.version); assertEquals(v0, i.glideFrom)
        // Two hours is 1.75 of the 3.75 hours between a quarter hour's glide and the longest: 25 pictures in 3.13 s.
        assertEquals(25, i.frames); assertEquals(3133L, i.glideMs)
        assertEquals("drawn before the answer: the glide and the tile", 26, dir.listFiles()!!.count { it.name.startsWith("v$v1-wide-696x342-") })
        val frames = (1..i.frames).map { tile(p, "&glide=$it") }
        val last = tile(p)
        assertTrue("the last glide picture is the tile", pixels(frames.last()).contentEquals(pixels(last)))
        val toNew = frames.map { differing(it, last) }
        // Nearer step by step. A pixel or two may flicker between neighbouring pictures (the land is blended between
        // its worked-out moments, the rock fall's boulders included), so a step may go back by 0.1% of the picture.
        val slack = 696 * 342 / 1000
        assertTrue("each picture nearer the new one: $toNew", toNew.zipWithNext().all { (a, b) -> b <= a + slack } && toNew.first() > toNew.last())
        assertTrue("the first starts near the old picture", differing(frames.first(), old) < differing(last, old))
        println("SEEN-COST wide 696x342, 2 h away: ${i.frames} pictures, seen answered in $ms ms (this machine, not the phone)")
        // The launcher plays it, then calls again (held version, or the next quarter hour): nothing new.
        assertEquals(v1, seen(p, v1))
        // A second call for the old picture that waited while the first drew: the first one's pictures.
        assertEquals(v1, seen(p, v0))
    }

    /** Chris's 3a: a picture from an earlier day glides from today's dark sky before first light. */
    @Test fun anEarlierDayStartsFromTodaysNight() {
        val p = provider()
        val v0 = start(p)
        now = at(12, 9, 0)
        val t0 = System.nanoTime()
        val v1 = seen(p, v0)
        println("SEEN-COST-MORNING wide 696x342, from the night before first light: seen answered in ${(System.nanoTime() - t0) / 1_000_000} ms (this machine)")
        val s = engine.shown()
        assertEquals(v0, s.glideFromVersion)
        assertEquals(LocalDateTime.of(2026, 12, 12, 0, 1), Instant.ofEpochMilli(s.glideFrom!!).atZone(TileModel.zone).toLocalDateTime())
        val i = info(p)
        assertEquals(v1, i.version)
        assertEquals(30, i.frames); assertEquals(5000L, i.glideMs)
        val first = tile(p, "&glide=1").getPixel(348, 20)
        val sky = tile(p).getPixel(348, 20)
        fun light(c: Int) = (0..2).sumOf { k -> c shr (8 * k) and 0xFF }
        assertTrue("the glide starts dark (%08X) and ends in daylight (%08X)".format(first, sky), light(first) < light(sky) / 2)
    }

    /** Version 2 glides into dusk and night too: the change from day to twilight to night is what Chris wants to see. */
    @Test fun glidesIntoTheNight() {
        val p = provider()
        val v0 = start(p)
        now = at(11, 19, 30)
        val v1 = seen(p, v0)
        val i = info(p)
        assertEquals(v0, i.glideFrom); assertTrue(i.frames > 20)
        // SKY-01: night to later the same night: the stars turn, a glide.
        now = at(11, 22, 0)
        val t0 = System.nanoTime()
        val v2 = seen(p, v1)
        println("SEEN-COST-NIGHT wide 696x342, 7:30 to 10 PM: seen answered in ${(System.nanoTime() - t0) / 1_000_000} ms (this machine)")
        assertTrue(v2 != v1)
        val j = info(p)
        assertEquals(v1, j.glideFrom); assertTrue(j.frames >= 20)
    }

    /** A picture this app doesn't know (from before an update): the latest picture, without a glide. */
    @Test fun anUnknownPictureSwaps() {
        val p = provider()
        start(p)
        now = at(11, 14, 7)
        val v = seen(p, 12345L)
        val i = info(p)
        assertEquals(v, i.version); assertEquals(0, i.frames); assertEquals(0L, i.glideFrom)
    }

    /** A settings change is drawn at once and notified (contract 4 rule 3), as a swap, not a glide. */
    @Test fun settingsStillNotify() {
        val p = provider()
        val v0 = start(p)
        val resolver = Shadows.shadowOf(ctx.contentResolver)
        resolver.notifiedUris.clear()
        engine.saveSettings(TileSettings(solsticePaths = false))
        val i = info(p)
        assertTrue(i.version != v0); assertEquals(0, i.frames)
        assertEquals(1, resolver.notifiedUris.size)
        // But time passing alone, with a look (the old schedule, or a clock change), draws nothing.
        now = at(11, 15, 0)
        engine.update()
        assertEquals(i.version, info(p).version)
    }

    /** Version 1: the dot glides along the day's path from where it was seen. */
    @Test fun version1Glides() {
        SettingsStore(ctx).put(TileSettings(palette = Palette.ACCENT))
        val p = provider()
        val v0 = start(p)
        now = at(11, 15, 7)
        seen(p, v0)
        val i = info(p)
        assertEquals(v0, i.glideFrom); assertEquals(25, i.frames)
        assertEquals(696, tile(p, "&glide=25").width)
        // The next day the dot starts afresh: no glide from yesterday's path.
        now = at(12, 13, 7)
        seen(p, i.version)
        assertEquals(0, info(p).frames)
    }

    private fun differing(a: Bitmap, b: Bitmap): Int {
        val pa = pixels(a); val pb = pixels(b)
        return pa.indices.count { pa[it] != pb[it] }
    }
}
