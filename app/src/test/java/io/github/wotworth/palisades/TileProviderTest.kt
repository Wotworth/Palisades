package io.github.wotworth.palisades

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import io.github.wotworth.palisades.ui.Palette
import io.github.wotworth.palisades.ui.TileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDateTime

/** PH1-01, PH1-02: what the launcher reads and when it changes, and that nobody else can read it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class TileProviderTest {
    private var now: Instant = LocalDateTime.of(2026, 12, 11, 15, 7).atZone(TileModel.zone).toInstant()
    private lateinit var engine: TileEngine
    private val base = "content://${PalisadesTokens.Launcher.AUTHORITY}"

    class Fake : TileProvider() {
        var who: String? = "io.github.wotworth.wplauncher"
        var signed = true
        lateinit var e: TileEngine
        override fun caller() = who
        override fun hasCertificate(pkg: String, sha256: ByteArray) = signed && sha256.contentEquals(CERT)
        override fun engine() = e
    }

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        // The first tests are version 1's (the tile colour); version 2, the default, has its own further down.
        SettingsStore(ctx).put(TileSettings(palette = Palette.ACCENT))
        // Drawing at once, on the caller's thread: a test has no background thread to wait for.
        engine = TileEngine(ctx, TileEngine.DIRECT) { now }
    }

    private fun provider() = Robolectric.buildContentProvider(Fake::class.java).create(PalisadesTokens.Launcher.AUTHORITY).get().also { it.e = engine }

    @Test fun stateRow() {
        provider().query(Uri.parse("$base/state"), null, null, null, null)!!.use { c ->
            assertEquals(TileProvider.STATE_COLUMNS.toList(), c.columnNames.toList())
            assertTrue(c.moveToFirst())
            assertEquals(now.toEpochMilli(), c.getLong(c.getColumnIndexOrThrow("dot_at")))
            assertTrue(c.isNull(c.getColumnIndexOrThrow("glide_from")))
            val behind = Instant.ofEpochMilli(c.getLong(c.getColumnIndexOrThrow("behind_at")))
            // TER-07: 4:00:59 PM on 11 Dec with the tree line.
            assertEquals(LocalDateTime.of(2026, 12, 11, 16, 0, 59), behind.atZone(TileModel.zone).toLocalDateTime().withNano(0))
            assertEquals(1500L, c.getLong(c.getColumnIndexOrThrow("glide_ms")))
        }
    }

    @Test fun pictureAtTheAskedSize() {
        for (layer in listOf("full", "back", "front", "leaves")) {
            provider().openFile(Uri.parse("$base/picture?size=wide&w=696&h=342&accent=FF1BA1E2&layer=$layer"), "r").use { fd ->
                val b = BitmapFactory.decodeFileDescriptor(fd.fileDescriptor)
                assertNotNull(layer, b); assertEquals(696, b.width); assertEquals(342, b.height)
                // The back and full pictures are opaque sky in the top-left corner; the front and leaves transparent.
                val alpha = b.getPixel(4, 4) ushr 24
                if (layer == "full" || layer == "back") assertEquals(255, alpha) else assertEquals(0, alpha)
            }
        }
    }

    @Test fun glideBetweenQuarters() {
        val p = provider()
        p.query(Uri.parse("$base/state"), null, null, null, null)!!.close()
        val first = now
        now = now.plusSeconds(15 * 60)
        p.query(Uri.parse("$base/dot?size=wide"), null, null, null, null)!!.use { c ->
            assertEquals(TileProvider.DOT_COLUMNS.toList(), c.columnNames.toList())
            assertEquals(16, c.count)                         // 15:07 to 15:22, a point a minute, both ends
            c.moveToFirst(); assertEquals(first.toEpochMilli(), c.getLong(0))
            val x0 = c.getFloat(1); val y0 = c.getFloat(2)
            c.moveToLast(); assertEquals(now.toEpochMilli(), c.getLong(0))
            assertTrue("the Sun moves right (north) and down", c.getFloat(1) > x0 && c.getFloat(2) > y0)
        }
    }

    @Test fun noDotAfterTheCliffs() {
        now = LocalDateTime.of(2026, 12, 11, 17, 0).atZone(TileModel.zone).toInstant()
        provider().query(Uri.parse("$base/dot?size=large"), null, null, null, null)!!.use { assertEquals(0, it.count) }
        provider().query(Uri.parse("$base/info"), null, null, null, null)!!.use { it.moveToFirst(); assertEquals(0, it.getInt(it.getColumnIndexOrThrow("glide_frames"))) }
        expectMissing { provider().openFile(Uri.parse("$base/tile?size=wide&w=437&h=210&glide=1"), "r") }
    }

    /** wp-launcher docs/external-tiles.md section 2: the info row. */
    @Test fun infoRow() {
        provider().query(Uri.parse("$base/info"), null, null, null, null)!!.use { c ->
            assertEquals(listOf("title", "version", "updated_at", "next_update_at", "sizes", "label", "glide_frames", "glide_ms", "glide_from", "on_view"), c.columnNames.toList())
            assertEquals(1, c.count); c.moveToFirst()
            assertEquals("Palisades", c.getString(0))
            assertEquals(engine.shown().version, c.getLong(1))
            assertEquals(now.toEpochMilli(), c.getLong(2))
            // 3:07 PM: the next quarter hour.
            assertEquals(LocalDateTime.of(2026, 12, 11, 15, 15), Instant.ofEpochMilli(c.getLong(3)).atZone(TileModel.zone).toLocalDateTime())
            assertEquals("medium,wide,large", c.getString(4))
            assertEquals(0, c.getInt(5))
            assertEquals("first dot of the session: nothing to glide from", 0, c.getInt(6))
        }
    }

    /** ANI-01: the glide's pictures, from the previous quarter hour's picture to the new one. */
    @Test fun glidePictures() {
        val p = provider()
        val first = engine.update().version
        now = now.plusSeconds(15 * 60)
        engine.update()
        p.query(Uri.parse("$base/info"), null, null, null, null)!!.use { c ->
            c.moveToFirst()
            assertEquals(PalisadesTokens.Animation.GLIDE_FRAMES, c.getInt(c.getColumnIndexOrThrow("glide_frames")))
            assertEquals(1500L, c.getLong(c.getColumnIndexOrThrow("glide_ms")))
            assertEquals("starts from the picture shown before", first, c.getLong(c.getColumnIndexOrThrow("glide_from")))
        }
        fun open(q: String) = p.openFile(Uri.parse("$base/tile?size=wide&w=437&h=210$q"), "r").use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor) }
        val tile = open("")
        val n = PalisadesTokens.Animation.GLIDE_FRAMES
        val g1 = open("&glide=1"); val last = open("&glide=$n")
        for (b in listOf(g1, last)) { assertEquals(437, b.width); assertEquals(210, b.height); assertEquals("see-through pixels", 0, pixels(b).count { it ushr 24 != 255 }) }
        fun differing(a: android.graphics.Bitmap, b: android.graphics.Bitmap): Int {
            var d = 0
            for (y in 0 until a.height) for (x in 0 until a.width) {
                val p1 = a.getPixel(x, y); val p2 = b.getPixel(x, y)
                if ((0..2).any { k -> kotlin.math.abs((p1 shr (8 * k) and 0xFF) - (p2 shr (8 * k) and 0xFF)) > 24 }) d++
            }
            return d
        }
        assertTrue("the last glide picture is the tile", differing(last, tile) < 437 * 210 / 200)
        assertTrue("the first glide picture has the dot elsewhere", differing(g1, last) > 10)
        expectMissing { p.openFile(Uri.parse("$base/tile?size=wide&w=437&h=210&glide=${n + 1}"), "r") }
        // Cost at the S25's wide size (printed for the report; not a pass mark).
        val t0 = System.nanoTime()
        val files = engine.glide(engine.shown(), TileSize.WIDE, 696, 342, PalisadesTokens.Colors.ACCENT)
        println("GLIDE-COST ms=${(System.nanoTime() - t0) / 1_000_000} kB=${files.sumOf { it.length() } / 1024} frames=${files.size}")
    }

    /** Section 2: exactly w x h, opaque, for every size the launcher may ask for, in both looks. */
    @Test fun tileAtExactSize() {
        for (palette in Palette.entries) {
            SettingsStore(ctx).put(TileSettings(palette = palette))
            // Sizes that aren't a whole number of pixels to the epx among them (the launcher's "more tiles" layout: 519 x 254).
            for ((size, w, h) in listOf(Triple("small", 100, 100), Triple("medium", 210, 210), Triple("wide", 437, 210), Triple("large", 437, 437), Triple("wide", 519, 254), Triple("medium", 254, 254))) {
                provider().openFile(Uri.parse("$base/tile?size=$size&w=$w&h=$h"), "r").use { fd ->
                    val b = BitmapFactory.decodeFileDescriptor(fd.fileDescriptor)
                    assertNotNull(size, b); assertEquals(size, w, b.width); assertEquals(size, h, b.height)
                    assertEquals("$palette $size: see-through pixels", 0, pixels(b).count { it ushr 24 != 255 })
                }
            }
            assertEquals(palette, engine.shown().settings.palette)
        }
        expectMissing { provider().openFile(Uri.parse("$base/tile?size=wide&w=8&h=8"), "r") }
        expectMissing { provider().openFile(Uri.parse("$base/tile?size=wide&w=4000&h=210"), "r") }
    }

    /** Section 3: a new picture is drawn for the asked size before the launcher is told. */
    @Test fun redrawThenNotify() {
        val p = provider()
        p.openFile(Uri.parse("$base/tile?size=wide&w=437&h=210"), "r").close()
        engine.update()
        val c: Context = ApplicationProvider.getApplicationContext()
        val resolver = org.robolectric.Shadows.shadowOf(c.contentResolver)
        resolver.notifiedUris.clear()
        now = now.plusSeconds(15 * 60)
        val v = engine.update().version
        assertEquals(Uri.parse(base), resolver.notifiedUris.single().uri)
        val dir = java.io.File(c.cacheDir, "tile")
        assertTrue("wide picture drawn ahead: v=$v " + dir.list()!!.toList(), dir.listFiles()!!.any { it.name.startsWith("v$v-wide-437x210-") })
        resolver.notifiedUris.clear()
        engine.update()                                   // nothing changed: no notice
        assertEquals(0, resolver.notifiedUris.size)
    }

    // ---- Version 2, natural colours: the default (GFX-08), redrawn through the whole day (PH1-02).

    private class Info(val version: Long, val next: LocalDateTime, val frames: Int, val glideMs: Long, val glideFrom: Long)

    private fun info(p: Fake) = p.query(Uri.parse("$base/info"), null, null, null, null)!!.use { c ->
        c.moveToFirst()
        Info(c.getLong(1), Instant.ofEpochMilli(c.getLong(3)).atZone(TileModel.zone).toLocalDateTime().withNano(0), c.getInt(6), c.getLong(7), c.getLong(8))
    }

    private fun wide(p: Fake, q: String = "") =
        p.openFile(Uri.parse("$base/tile?size=wide&w=696&h=342$q"), "r").use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor) }

    private fun pixels(b: android.graphics.Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    /** How many pixels differ by more than a little in any colour. */
    private fun differing(a: android.graphics.Bitmap, b: android.graphics.Bitmap): Int {
        val p = pixels(a); val q = pixels(b)
        return p.indices.count { i -> (0..2).any { k -> kotlin.math.abs((p[i] shr (8 * k) and 0xFF) - (q[i] shr (8 * k) and 0xFF)) > 24 } }
    }

    private fun dec11(h: Int, m: Int) = LocalDateTime.of(2026, 12, 11, h, m).atZone(TileModel.zone).toInstant()

    @Test fun naturalIsTheDefault() {
        // Nothing ever chosen: a new install.
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
        assertEquals(Palette.NATURAL, SettingsStore(ctx).get().palette)
        val p = provider()
        val b = wide(p)
        assertEquals(696, b.width); assertEquals(342, b.height)
        assertTrue(engine.shown().settings.natural)
        // 3:07 PM on 11 Dec in natural colours: a pale winter sky, more blue than green, where version 1 is the tile's green.
        val sky = b.getPixel(348, 20)
        assertTrue("sky %08X".format(sky), (sky and 0xFF) > (sky shr 8 and 0xFF))
        assertEquals(LocalDateTime.of(2026, 12, 11, 15, 15), info(p).next)
    }

    /** A build from before the choice saved neither a look nor a state with one: its tile was version 1, and the default takes over. */
    @Test fun anOlderBuildsTileMovesToTheDefault() {
        val p = provider()
        wide(p)
        val before = engine.shown()
        assertEquals(Palette.ACCENT, before.settings.palette)
        for (name in listOf("settings", "tile")) ctx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().remove("palette").commit()
        assertEquals("the saved tile is still version 1's", before, engine.shown())
        val resolver = org.robolectric.Shadows.shadowOf(ctx.contentResolver)
        resolver.notifiedUris.clear()
        val after = engine.update()
        assertEquals(Palette.NATURAL, after.settings.palette)
        assertTrue(after.version != before.version)
        assertEquals("no glide from the other look", 0, info(p).frames)
        assertEquals(1, resolver.notifiedUris.size)
    }

    /** ANI-01 in version 2: 3:07 to 3:22 PM, the Sun in the picture. Each glide picture is drawn whole for its own moment. */
    @Test fun naturalGlidePictures() {
        SettingsStore(ctx).put(TileSettings())
        val p = provider()
        val old = wide(p)                                  // the launcher has the 3:07 PM picture at this size
        val first = engine.shown().version
        now = now.plusSeconds(15 * 60)
        engine.update()                                    // draws the glide and the new picture, then raises the version
        val cost = engine.lastDrawCost()!!
        val i = info(p)
        val n = PalisadesTokens.Animation.GLIDE_FRAMES
        assertEquals(n, i.frames); assertEquals(1500L, i.glideMs)
        assertEquals("starts from the picture shown before", first, i.glideFrom)
        assertTrue(i.version != first)
        val dir = java.io.File(ctx.cacheDir, "tile")
        assertEquals("drawn ahead: the $n glide pictures and the tile", n + 1, dir.listFiles()!!.count { it.name.startsWith("v${i.version}-wide-696x342-") && it.name.endsWith(".png") })
        assertEquals("the old state's pictures are gone", 0, dir.listFiles()!!.count { it.name.startsWith("v$first-") })
        val tile = wide(p)
        val frames = (1..n).map { wide(p, "&glide=$it") }
        for (b in frames) { assertEquals(696, b.width); assertEquals(342, b.height) }
        assertTrue("every glide picture is opaque", frames.all { b -> pixels(b).all { it ushr 24 == 255 } })
        // The launcher's rule: picture N must equal the new front picture. Here it is the same file's worth of pixels.
        assertTrue("the last glide picture is the tile, to the pixel", pixels(frames.last()).contentEquals(pixels(tile)))
        // The Sun moves from where it was to where it is, most of the way early (the easing is in the pictures).
        val toNew = frames.map { differing(it, tile) }
        val fromOld = frames.map { differing(it, old) }
        assertTrue("the first glide picture is still near the old one: $fromOld", fromOld.first() < fromOld.last() && fromOld.first() > 0)
        assertTrue("each picture is nearer the new one: $toNew", toNew.zipWithNext().all { (a, b) -> b <= a } && toNew.first() > 10 && toNew.last() == 0)
        expectMissing { wide(p, "&glide=${n + 1}") }
        // Asked for in the other order, at a size not drawn ahead (a tile just resized): the picture, then its glide.
        fun other(q: String) = p.openFile(Uri.parse("$base/tile?size=wide&w=519&h=254$q"), "r").use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor) }
        val resized = other("")
        assertTrue("the same picture whichever is drawn first", pixels(other("&glide=$n")).contentEquals(pixels(resized)))
        // What that redraw cost here (printed for the report; not a pass mark, and not the phone).
        println("NATURAL-GLIDE-COST wide 696x342: pictures=${cost.pictures} ms=${cost.ms} kB=${dir.listFiles()!!.filter { it.name.contains("-wide-696x342-") && it.name.contains("-g") }.sumOf { it.length() } / 1024}")
    }

    /**
     * ANI-01, PH1-02: Android may hold the app back for hours (the phone asleep, an app seldom opened). The
     * tile then catches up in one picture, without a glide across the gap; the next step glides again.
     */
    @Test fun aLongGapIsCaughtUpInOnePicture() {
        for (palette in Palette.entries) {
            SettingsStore(ctx).put(TileSettings(palette = palette))
            val p = provider()
            now = dec11(13, 7)
            engine.update()
            wide(p)                                         // the launcher has the 1:07 PM picture
            val before = info(p).version
            now = dec11(15, 7)                              // nothing ran for two hours
            engine.update()
            val late = info(p)
            assertTrue("$palette", late.version != before)
            assertEquals("$palette: no glide across the gap", 0, late.frames); assertEquals(0L, late.glideFrom)
            assertEquals("$palette: one picture drawn", 1, engine.lastDrawCost()!!.pictures)
            expectMissing { wide(p, "&glide=1") }
            assertEquals(696, wide(p).width)
            now = dec11(15, 22)                             // back in step: the Sun glides from 3:07 to 3:22
            engine.update()
            val next = info(p)
            assertEquals("$palette", PalisadesTokens.Animation.GLIDE_FRAMES, next.frames)
            assertEquals("$palette", late.version, next.glideFrom)
        }
    }

    /** Version 2 redraws all day but glides only while the Sun is in the picture; night is one picture. */
    @Test fun naturalThroughTheDay() {
        SettingsStore(ctx).put(TileSettings())
        val p = provider()
        // Morning: the Sun is behind you, out of the picture. The light changes; nothing glides.
        now = dec11(9, 0)
        wide(p)
        val a = info(p)
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 15), a.next)
        now = dec11(9, 15)
        val t0 = System.nanoTime()
        engine.update()
        val ms = (System.nanoTime() - t0) / 1_000_000
        val b = info(p)
        assertTrue(b.version != a.version)
        assertEquals(0, b.frames); assertEquals(0L, b.glideFrom)
        assertEquals(1, engine.lastDrawCost()!!.pictures)
        println("NATURAL-PICTURE-COST wide 696x342: pictures=1 ms=${engine.lastDrawCost()!!.ms} (whole update ${ms} ms)")
        expectMissing { wide(p, "&glide=1") }
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 30), b.next)
        // Dusk: a new picture every quarter hour, the Sun gone, no glide.
        now = dec11(16, 45)
        engine.update()
        val c = info(p)
        assertEquals(0, c.frames); assertEquals(LocalDateTime.of(2026, 12, 11, 17, 0), c.next)
        // Night: without the launcher's "seen", the next look is still just after midnight (SKY-01: the stars turn,
        // so a look in between draws them where they are now).
        now = dec11(19, 0)
        engine.update()
        val d = info(p)
        assertTrue(d.version != c.version)
        assertEquals(LocalDateTime.of(2026, 12, 12, 0, 1), d.next)
        now = dec11(22, 30)
        engine.update()
        assertTrue(d.version != info(p).version)
        val night = wide(p)
        val sky = night.getPixel(348, 20)
        assertTrue("a dark sky at night: %08X".format(sky), (0..2).all { k -> (sky shr (8 * k) and 0xFF) < 90 })
    }

    /**
     * What a redraw costs on the machine running this test, for the report (not a pass mark, and not the phone, whose
     * own figure the settings page shows): at each of the S25's tile sizes, a quarter hour's glide and a change of
     * one picture, in each look.
     */
    @Test fun redrawCosts() {
        val lines = mutableListOf<String>()
        for ((tile, w, h) in listOf(Triple(TileSize.MEDIUM, 342, 342), Triple(TileSize.WIDE, 696, 342), Triple(TileSize.LARGE, 696, 696))) {
            for (palette in listOf(Palette.NATURAL, Palette.ACCENT)) {
                ctx.getSharedPreferences("tile", Context.MODE_PRIVATE).edit().clear().commit()
                SettingsStore(ctx).put(TileSettings(palette = palette))
                now = dec11(15, 7)
                engine.remember(tile, w, h)
                engine.update()
                now = dec11(15, 22)
                engine.update()
                val glide = engine.lastDrawCost()!!
                assertEquals(if (palette == Palette.NATURAL) 20 else 21, glide.pictures)
                engine.saveSettings(TileSettings(palette = palette, solsticePaths = false))
                val single = engine.lastDrawCost()!!
                assertEquals(1, single.pictures)
                lines += "${tile.label} ${w}x$h $palette: glide ${glide.pictures} pictures ${glide.ms} ms, one picture ${single.ms} ms"
            }
        }
        println("REDRAW-COST " + lines.joinToString("; "))
    }

    /** How much of a day glides, for each tile size (printed for the report): only the looks with the Sun in the picture. */
    @Test fun naturalGlideHours() {
        SettingsStore(ctx).put(TileSettings())
        val time = java.time.format.DateTimeFormatter.ofPattern("h:mm a")
        val lines = mutableListOf<String>()
        for (date in listOf(java.time.LocalDate.of(2026, 12, 11), java.time.LocalDate.of(2027, 6, 21))) {
            val day = engine.days(date)[0]
            val end = date.plusDays(1).atStartOfDay(TileModel.zone).toInstant()
            for (size in TileSize.entries) {
                // Each size's day starts afresh. No size has been asked for, so nothing is drawn.
                ctx.getSharedPreferences("tile", Context.MODE_PRIVATE).edit().clear().commit()
                val looks = mutableListOf<Instant>(); val glides = mutableListOf<Instant>()
                var t = date.atStartOfDay(TileModel.zone).toInstant().plusSeconds(60)
                while (t.isBefore(end)) {
                    now = t
                    val s = engine.update()
                    looks += t
                    if (engine.glideFrames(s, size) > 0) glides += t
                    t = TileModel.nextUpdate(t, day, s.settings)
                }
                assertTrue("$date $size", glides.isNotEmpty() && glides.all { it.isAfter(day.solarNoon) && it.isBefore(day.behindCliffs) })
                // Once the Sun is in the picture it stays there until it goes behind the cliffs: the glides are consecutive looks.
                val first = looks.indexOf(glides.first())
                assertEquals("$date $size", glides, looks.subList(first, first + glides.size))
                assertTrue("$date $size: glides up to the cliffs", !looks[first + glides.size].isBefore(day.behindCliffs))
                lines += "$date ${size.label}: ${glides.size} of ${looks.size} looks glide, ${time.format(glides.first().atZone(TileModel.zone))} to ${time.format(glides.last().atZone(TileModel.zone))}"
            }
        }
        println("NATURAL-GLIDE-HOURS " + lines.joinToString("; "))
    }

    /**
     * The launcher's rule (tile-contract.md section 5): draw first, then raise the version, then notify. While the new
     * pictures are being drawn the launcher goes on being given the old version and its picture.
     */
    @Test fun theOldPictureStaysUntilTheNewOneIsDrawn() {
        SettingsStore(ctx).put(TileSettings())
        val waiting = ArrayDeque<Runnable>()
        engine = TileEngine(ctx, { waiting.add(it) }) { now }
        val p = provider()
        val resolver = org.robolectric.Shadows.shadowOf(ctx.contentResolver)
        val old = wide(p)
        val v0 = info(p).version
        assertEquals("nothing to draw yet", 0, waiting.size)
        now = now.plusSeconds(15 * 60)
        resolver.notifiedUris.clear()
        // The scheduled look was late and Start is shown: the launcher reads /info after next_update_at.
        assertEquals("still the old version", v0, info(p).version)
        assertEquals("the new one is on its way, once", 1, waiting.size)
        assertEquals(v0, info(p).version); assertEquals(1, waiting.size)
        assertTrue("and still the old picture", pixels(wide(p)).contentEquals(pixels(old)))
        assertEquals(0, resolver.notifiedUris.size)
        val dir = java.io.File(ctx.cacheDir, "tile")
        assertEquals(0, dir.listFiles()!!.count { !it.name.startsWith("v$v0-") })
        waiting.removeFirst().run()                        // the drawing thread gets to it
        assertEquals("told once the pictures are drawn", Uri.parse(base), resolver.notifiedUris.single().uri)
        val i = info(p)
        assertTrue(i.version != v0)
        assertEquals(v0, i.glideFrom); assertEquals(PalisadesTokens.Animation.GLIDE_FRAMES, i.frames)
        assertEquals("the new pictures are there, the old ones gone", 0, dir.listFiles()!!.count { it.name.startsWith("v$v0-") })
        assertEquals(PalisadesTokens.Animation.GLIDE_FRAMES + 1, dir.listFiles()!!.count { it.name.startsWith("v${i.version}-wide-696x342-") })
        // A look that finds nothing new draws nothing and tells nobody.
        resolver.notifiedUris.clear()
        engine.update()
        while (waiting.isNotEmpty()) waiting.removeFirst().run()
        assertEquals(0, resolver.notifiedUris.size)
        assertEquals(i.version, info(p).version)
    }

    /** Two settings changes in quick succession: the drawing thread draws what is wanted when it gets there, once. */
    @Test fun quickChangesAreDrawnOnce() {
        SettingsStore(ctx).put(TileSettings())
        val waiting = ArrayDeque<Runnable>()
        engine = TileEngine(ctx, { waiting.add(it) }) { now }
        val p = provider()
        wide(p)
        val v0 = info(p).version
        engine.saveSettings(TileSettings(seasonal = false))
        engine.saveSettings(TileSettings(seasonal = false, solsticePaths = false))
        assertEquals(1, waiting.size)
        assertEquals("the chosen settings show at once on the page", TileSettings(seasonal = false, solsticePaths = false), engine.settings())
        assertEquals(v0, info(p).version)
        waiting.removeFirst().run()
        assertEquals(TileSettings(seasonal = false, solsticePaths = false), engine.shown().settings)
        assertEquals(1, engine.lastDrawCost()!!.pictures)
        assertEquals(0, waiting.size)
    }

    @Test fun othersAreRefused() {
        val p = provider().apply { who = "com.example.other" }
        expectRefusal { p.query(Uri.parse("$base/state"), null, null, null, null) }
        expectRefusal { p.openFile(Uri.parse("$base/picture?w=10&h=10"), "r") }
        expectRefusal { p.query(Uri.parse("$base/info"), null, null, null, null) }
        expectRefusal { p.openFile(Uri.parse("$base/tile?size=wide&w=437&h=210"), "r") }
        val unsigned = provider().apply { signed = false }
        expectRefusal { unsigned.query(Uri.parse("$base/state"), null, null, null, null) }
        expectRefusal { unsigned.call("refresh", null, null) }
    }

    @Test fun readOnly() {
        val p = provider()
        runCatching { p.delete(Uri.parse("$base/state"), null, null) }.onSuccess { fail("delete allowed") }
    }

    private fun expectMissing(block: () -> Unit) {
        try { block(); fail("not refused") } catch (_: java.io.FileNotFoundException) {}
    }

    private fun expectRefusal(block: () -> Unit) {
        try { block(); fail("not refused") } catch (_: SecurityException) {}
    }
}
