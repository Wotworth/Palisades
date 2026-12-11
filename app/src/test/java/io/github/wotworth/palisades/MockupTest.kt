package io.github.wotworth.palisades

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.wotworth.palisades.ui.Direction
import io.github.wotworth.palisades.ui.Look
import io.github.wotworth.palisades.ui.PalisadesTile
import io.github.wotworth.palisades.ui.TileScene
import io.github.wotworth.palisades.ui.TileSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * PH0-05..PH0-09: every direction at every size for every mockup date, one overview per direction,
 * and the year strips. Written straight into /mockups at the S25's density (1 epx = 1 dp = 3 px).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w1300dp-h2400dp-port-xxhdpi")
class MockupTest {
    private val zone = ZoneId.of(PalisadesTokens.Viewpoint.ZONE)
    private val h = Fixtures.horizon
    private val june = Fixtures.day(2027, 6, 21)
    private val december = Fixtures.day(2026, 12, 21)
    private val equinox = Fixtures.day(2027, 3, 20)
    private val out = File(Fixtures.root, "mockups")

    /** A mockup moment: a date and when on it. */
    data class Moment(val key: String, val label: String, val date: LocalDate, val at: (SunDay) -> Instant)

    private val today = LocalDate.of(2026, 12, 11)
    private val moments = listOf(
        Moment("2026-12-11a-afternoon", "11 Dec 3:00 PM", today) { it.date.atTime(LocalTime.of(15, 0)).atZone(zone).toInstant() },
        Moment("2026-12-11b-before", "11 Dec, 3 min before", today) { it.behindCliffs.minusSeconds(180) },
        Moment("2026-12-11c-after", "11 Dec, 10 min after", today) { it.behindCliffs.plusSeconds(600) },
        Moment("2026-12-21", "21 Dec", LocalDate.of(2026, 12, 21)) { it.behindCliffs.minusSeconds(3600) },
        Moment("2027-03-20", "20 Mar", LocalDate.of(2027, 3, 20)) { it.behindCliffs.minusSeconds(3600) },
        Moment("2027-06-21", "21 Jun", LocalDate.of(2027, 6, 21)) { it.behindCliffs.minusSeconds(3600) },
        Moment("2027-09-23", "23 Sep", LocalDate.of(2027, 9, 23)) { it.behindCliffs.minusSeconds(3600) },
    )

    private fun scene(m: Moment): TileScene {
        val d = SunDay(m.date, h)
        return TileScene(d, m.at(d), h, june, december, equinox)
    }

    private val font = FontFamily(Font(R.font.selawik_regular))
    private val fontLight = FontFamily(Font(R.font.selawik_light))
    private fun style(size: Int, color: Color = Color.White, light: Boolean = false) =
        TextStyle(color = color, fontFamily = if (light) fontLight else font, fontSize = size.sp)

    /** The Start screen's black around the tiles. */
    @Composable
    private fun Start(content: @Composable () -> Unit) {
        Box(Modifier.background(Color.Black).padding(8.dp)) { content() }
    }

    @Test fun tiles() {
        for (d in Direction.entries) {
            val look = Look.of(d)
            for (m in moments) {
                val s = scene(m)
                for (size in TileSize.entries) {
                    captureRoboImage(File(out, "${d.letter}/${m.key}-${size.label}.png").path) {
                        PalisadesTile(s, look, size, 1f)
                    }
                }
            }
        }
    }

    @Test fun overviews() {
        for (d in Direction.entries) {
            val look = Look.of(d)
            captureRoboImage(File(out, "${d.letter}-overview.png").path) {
                Start {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText("${d.letter}. ${d.title}", style = style(24, light = true))
                        BasicText(describe(look), style = style(12, Color(0xFFBBBBBB)), modifier = Modifier.width(640.dp))
                        for (m in moments) {
                            val s = scene(m)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                BasicText(m.label, style = style(12), modifier = Modifier.width(80.dp))
                                for (size in TileSize.entries) PalisadesTile(s, look, size, 1f)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun yearStrips() {
        for (d in Direction.entries) {
            val look = Look.of(d)
            captureRoboImage(File(out, "${d.letter}-year.png").path) {
                Start {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText("${d.letter}. ${d.title}: the 15th of each month, 1 hour before the Sun goes behind the cliffs", style = style(12), modifier = Modifier.width(330.dp))
                        for (month in 1..12) {
                            val date = LocalDate.of(if (month == 12) 2026 else 2027, month, 15)
                            val s = scene(Moment("y$month", "", date) { it.behindCliffs.minusSeconds(3600) })
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                BasicText(date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, style = style(12), modifier = Modifier.width(30.dp))
                                PalisadesTile(s, look, TileSize.WIDE, 1f)
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * ANI-01: the refresh animation as still frames (direction d, wide): the dot gliding 15 minutes along
     * the arc; the refresh at which it goes behind the trees; and fall leaves drifting.
     */
    @Test fun animationFrames() {
        val steps = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val dur = PalisadesTokens.Animation.DURATION_MS / 1000f
        fun at(d: LocalDate, hh: Int, mm: Int) = d.atTime(hh, mm).atZone(zone).toInstant()
        val dec = SunDay(today, h)
        val oct = SunDay(LocalDate.of(2027, 10, 20), h)
        val rows = listOf(
            Triple("11 Dec, refresh at 3:15 PM (Sun moves from 3:00)", dec, at(today, 15, 0) to at(today, 15, 15)),
            Triple("11 Dec, refresh at 4:05 PM (Sun goes behind the trees at ${java.time.format.DateTimeFormatter.ofPattern("h:mm").format(dec.behindCliffs.atZone(zone))})", dec,
                dec.behindCliffs.minusSeconds(600) to dec.behindCliffs.plusSeconds(300)),
            Triple("20 Oct, refresh: the Sun moves and the leaves drift down", oct, oct.behindCliffs.minusSeconds(4500) to oct.behindCliffs.minusSeconds(3600)),
        )
        captureRoboImage(File(out, "d-animation-frames.png").path) {
            Start {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText("d. Refresh animation, still frames (wide tile). Every 15 minutes the Sun glides from its last position to the new one in ${"%.1f".format(dur)} s, slowing to a stop; in fall the leaves drift down a little. Then nothing moves until the next refresh.",
                        style = style(12), modifier = Modifier.width(1200.dp))
                    for ((label, d, span) in rows) {
                        BasicText(label, style = style(12))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (p in steps) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    PalisadesTile(TileScene(d, span.second, h, june, december, equinox, animFrom = span.first, progress = p), Look.of(Direction.D), TileSize.WIDE, 1f)
                                    BasicText("${"%.2f".format(p * dur)} s", style = style(11, Color(0xFFBBBBBB)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** GFX-03: the two path endings side by side (direction b's wide tile on 21 Dec). */
    @Test fun pathEndings() {
        val m = moments[3]
        val s = scene(m)
        captureRoboImage(File(out, "path-endings.png").path) {
            Start {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicText("Path ending: stop at the cliffs (left) or continue faintly to the flat horizon (right)", style = style(12), modifier = Modifier.width(470.dp))
                    for (d in listOf(Direction.A, Direction.B)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PalisadesTile(s, Look.of(d).copy(belowCliffs = false), TileSize.WIDE, 1f)
                            PalisadesTile(s, Look.of(d).copy(belowCliffs = true), TileSize.WIDE, 1f)
                        }
                    }
                }
            }
        }
    }

    /** TER-06: the terrain horizon itself, 170-320 deg, vertical x5, with where the Sun goes behind it through the year. */
    @Test fun horizonProfile() {
        val w = 960f; val hh = 230f; val ex = 5f
        val sx = w / 150f
        captureRoboImage(File(out, "horizon-profile.png").path) {
            Start {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicText("Terrain horizon from USGS 3DEP 1/3 arc-second, azimuth 170-320 deg (south left, north right). Height x5. " +
                        "Marks: where the Sun goes behind the cliffs on 21 Dec, 20 Mar and 21 Jun. Grid: every 10 deg of azimuth, every 1 deg of height.",
                        style = style(12), modifier = Modifier.width(w.dp))
                    androidx.compose.foundation.Canvas(Modifier.width(w.dp).height(hh.dp)) {
                        val k = size.width / w
                        fun x(az: Double) = ((az - 170) * sx * k).toFloat()
                        fun y(el: Double) = ((hh - 30 - el * sx * ex) * k).toFloat()
                        drawRect(Color(PalisadesTokens.Colors.ACCENT.toInt()))
                        for (el in 0..7) drawLine(Color.White.copy(alpha = 0.15f), androidx.compose.ui.geometry.Offset(0f, y(el.toDouble())), androidx.compose.ui.geometry.Offset(size.width, y(el.toDouble())), 1f)
                        for (az in 170..320 step 10) drawLine(Color.White.copy(alpha = 0.25f), androidx.compose.ui.geometry.Offset(x(az.toDouble()), 0f), androidx.compose.ui.geometry.Offset(x(az.toDouble()), size.height), 1f)
                        val p = androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, y(0.0)); var az = 170.0
                            while (az <= 320.0) { lineTo(x(az), y(h.angleAt(az))); az += 0.25 }
                            lineTo(size.width, y(0.0)); close()
                        }
                        drawPath(p, Color(0xFF0B2A6E))
                        for (d in listOf(december, equinox, june)) {
                            val b = d.pos(d.behindCliffs)
                            drawCircle(Color(0xFFFFF3C4), 5f * k, androidx.compose.ui.geometry.Offset(x(b.azimuth), y(h.angleAt(b.azimuth))))
                        }
                    }
                    Row { for (az in 170..310 step 10) BasicText("$az", style = style(11), modifier = Modifier.width((10 * sx).dp)) }
                }
            }
        }
    }

    private fun describe(l: Look) = buildList {
        add(if (l.belowCliffs) "path continues faintly to the flat horizon" else "path stops at the cliffs")
        if (l.solsticePaths) add("June and December reference paths")
        add(if (l.paletteShift) "seasonal palette shift" else "no palette shift")
        if (l.direction == Direction.D) add("vertical scale x2")
    }.joinToString(" · ") + ". Columns: medium, wide, large."
}
