package io.github.wotworth.palisades

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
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

/** PH1-01: what the launcher reads, and that nobody else can. */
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

    @Before fun setUp() {
        val c: Context = ApplicationProvider.getApplicationContext()
        engine = TileEngine(c) { now }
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
            assertEquals(listOf("title", "version", "updated_at", "next_update_at", "sizes", "label", "glide_frames", "glide_ms", "glide_from"), c.columnNames.toList())
            assertEquals(1, c.count); c.moveToFirst()
            assertEquals("Palisades", c.getString(0))
            assertEquals(engine.state(now).first.version, c.getLong(1))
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
        for (b in listOf(g1, last)) { assertEquals(437, b.width); assertEquals(210, b.height); assertEquals(255, b.getPixel(0, 0) ushr 24) }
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
        val files = engine.glide(engine.state(now).first, io.github.wotworth.palisades.ui.TileSize.WIDE, 696, 342, PalisadesTokens.Colors.ACCENT)
        println("GLIDE-COST ms=${(System.nanoTime() - t0) / 1_000_000} kB=${files.sumOf { it.length() } / 1024} frames=${files.size}")
    }

    /** Section 2: exactly w x h, opaque, for every size the launcher may ask for. */
    @Test fun tileAtExactSize() {
        for ((size, w, h) in listOf(Triple("small", 100, 100), Triple("medium", 210, 210), Triple("wide", 437, 210), Triple("large", 437, 437))) {
            provider().openFile(Uri.parse("$base/tile?size=$size&w=$w&h=$h"), "r").use { fd ->
                val b = BitmapFactory.decodeFileDescriptor(fd.fileDescriptor)
                assertNotNull(size, b); assertEquals(size, w, b.width); assertEquals(size, h, b.height)
                for ((x, y) in listOf(0 to 0, w - 1 to 0, 0 to h - 1, w - 1 to h - 1)) assertEquals("$size corner", 255, b.getPixel(x, y) ushr 24)
            }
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
