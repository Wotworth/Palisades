package io.github.wotworth.palisades

import android.app.Application
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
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
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** PH-0 follow-up (Chris, 11 Dec): how to read the mockups: where you stand, what each design frames, what each mark is. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w1000dp-h2400dp-port-xxhdpi")
class ExplainerTest {
    private val h = Fixtures.horizon
    private val zone = ZoneId.of(PalisadesTokens.Viewpoint.ZONE)
    private val font = FontFamily(Font(R.font.selawik_regular))
    private val light = FontFamily(Font(R.font.selawik_light))
    private fun st(size: Int, c: Color = Color.White, l: Boolean = false) = TextStyle(color = c, fontFamily = if (l) light else font, fontSize = size.sp)

    @Test fun howToRead() {
        val dec = Fixtures.day(2026, 12, 21); val mar = Fixtures.day(2027, 3, 20); val jun = Fixtures.day(2027, 6, 21)
        val today = Fixtures.day(2026, 12, 11)
        val now = today.date.atTime(LocalTime.of(15, 0)).atZone(zone).toInstant()
        val scene = TileScene(today, now, h, jun, dec, mar)
        captureRoboImage(File(Fixtures.root, "mockups/how-to-read.png").path) {
            Box(Modifier.background(Color.Black).padding(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicText("How to read the mockups", style = st(28, l = true))
                    BasicText("Every tile is a picture of what you'd see standing at the Hastings waterfront, facing west across the Hudson toward " +
                        "the Palisades. Left is south (toward Yonkers and New York), right is north (toward Nyack). Up is height above the horizon. " +
                        "The designs differ only in how much of that view they frame.", style = st(14), modifier = Modifier.width(900.dp))

                    BasicText("1. The whole western view, true proportions (no design shows all of it)", style = st(18))
                    val measurer = rememberTextMeasurer()
                    Canvas(Modifier.width(900.dp).height(520.dp)) {
                        val k = size.width / 900f
                        val azFrom = 165.0; val azTo = 320.0
                        val s = 900.0 / (azTo - azFrom)       // dp per degree, same both ways
                        val yW = 455.0
                        fun x(az: Double) = ((az - azFrom) * s * k).toFloat()
                        fun y(el: Double) = ((yW - el * s) * k).toFloat()
                        drawRect(Color(PalisadesTokens.Colors.ACCENT.toInt()), Offset.Zero, Size(size.width, y(0.0)))
                        // Arcs: solar noon to sunset for three dates.
                        for ((d, a) in listOf(jun to 1f, mar to 0.8f, dec to 0.8f)) {
                            val p = Path(); var first = true
                            for (pt in d.path(d.solarNoon, d.centreCrossing)) { if (first) p.moveTo(x(pt.azimuth), y(pt.elevation)) else p.lineTo(x(pt.azimuth), y(pt.elevation)); first = false }
                            drawPath(p, Color.White.copy(alpha = a), style = Stroke(2f * k))
                        }
                        // Cliffs.
                        val cl = Path().apply { moveTo(0f, y(0.0)); var az = azFrom; while (az <= azTo) { lineTo(x(az), y(h.angleAt(az))); az += 0.25 }; lineTo(size.width, y(0.0)); close() }
                        drawPath(cl, Color(0xFF0B2A6E))
                        drawRect(Color(0xFF0A3590), Offset(0f, y(0.0)), Size(size.width, y(-5.0) - y(0.0)))
                        // Design frames (wide tile), outlined.
                        fun frame(label: String, az0: Double, az1: Double, el0: Double, el1: Double, c: Color, dash: Boolean, labelBelow: Boolean = false) {
                            drawRect(c, Offset(x(az0), y(el1)), Size(x(az1) - x(az0), y(el0) - y(el1)),
                                style = Stroke(2.5f * k, pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(10f * k, 6f * k)) else null))
                            val t = measurer.measure(label, st(13, c))
                            drawText(t, topLeft = Offset(x(az0) + 4f * k, if (labelBelow) y(el0) + 4f * k else y(el1) + 3f * k))
                        }
                        // a/c wide: 172..312, up to 90/1.657 deg.
                        frame("a and c (wide tile)", 172.0, 312.0, -4.8, 54.3, Color(0xFFFFD54F), false)
                        val spanB = 36.0; val elB = 90.0 / (232.0 / spanB)
                        for ((d, lab) in listOf(dec to "b in December", jun to "b in June")) {
                            val ca = d.pos(d.centreCrossing).azimuth
                            frame(lab, ca - 0.7 * spanB, ca + 0.3 * spanB, -3.7, elB, Color(0xFF7CF0A0), true)
                        }
                        frame("d (heights drawn x2)", 226.0, 314.0, -24.0 / (232.0 / 88.0) / 2, 90.0 / (232.0 / 88.0) / 2, Color(0xFFFF8A80), false, labelBelow = true)
                        // Labels: arcs and compass.
                        fun lbl(t: String, xx: Float, yy: Float, c: Color = Color.White) = drawText(measurer.measure(t, st(13, c)), topLeft = Offset(xx, yy))
                        lbl("21 Jun", x(167.0), y(73.6)); lbl("20 Mar", x(167.0), y(50.1)); lbl("21 Dec", x(167.0), y(26.7))
                        lbl("Palisades cliffs (from USGS data)", x(272.0), y(9.0), Color(0xFFCCCCCC))
                        lbl("Hudson, at your feet", x(166.0), y(-1.0), Color(0xFFCCCCCC))
                        for ((az, n) in listOf(180.0 to "S 180°", 225.0 to "SW 225°", 270.0 to "W 270°", 315.0 to "NW 315°")) {
                            drawLine(Color.White, Offset(x(az), y(-5.0)), Offset(x(az), y(-6.2)), 1.5f * k)
                            lbl(n, x(az) - 22f * k, y(-6.5))
                        }
                    }
                    BasicText("The cliffs are only 3 to 5.6 degrees high, a thin strip under a sky 70 degrees tall. That's why they look thin in a and c, " +
                        "which frame almost the whole view. b zooms in on the last few hours, and its frame moves along the cliffs with the season " +
                        "(December far left, June far right). d frames the whole run of cliffs where the Sun ever goes down, and draws heights twice as tall.",
                        style = st(14), modifier = Modifier.width(900.dp))

                    BasicText("2. What's on a tile (design b, wide tile, 11 Dec, 3:00 PM, enlarged)", style = st(18))
                    val e = 3.2f
                    Box {
                        PalisadesTile(scene, Look.of(Direction.B), TileSize.WIDE, e)
                        Canvas(Modifier.width((252 * e).dp).height((114 * e).dp)) {
                            val k = size.width / 252f
                            val span = 36.0; val sx = 232.0 / span
                            val ca = today.pos(today.centreCrossing).azimuth
                            val azFrom = ca - 0.7 * span
                            fun x(az: Double) = ((az - azFrom) * sx * k).toFloat()
                            fun y(el: Double) = ((90.0 - el * sx) * k).toFloat()
                            val sun = today.pos(now)
                            val later = today.pos(now.plusSeconds(1800))
                            val marks = listOf(
                                1 to Offset(x(sun.azimuth) + 7f * k, y(sun.elevation) - 7f * k),
                                2 to Offset(x(later.azimuth) + 7f * k, y(later.elevation) - 7f * k),
                                3 to Offset(x(ca) + 6f * k, y(h.angleAt(ca)) - 8f * k),
                                4 to Offset(x(ca - 15), y(h.angleAt(ca - 15)) - 10f * k),
                                5 to Offset(x(ca - 9), y(1.3)),
                                6 to Offset(224f * k, 95f * k),
                                7 to Offset(242f * k, 102f * k),
                            )
                            drawLine(Color(0xFFFF5252), Offset(216f * k, 102f * k), Offset(237.5f * k, 102f * k), 1f * k)
                            for ((n, o) in marks) {
                                drawCircle(Color(0xFFFF5252), 4.5f * k, o)
                                val t = measurer.measure("$n", st(12))
                                drawText(t, topLeft = Offset(o.x - t.size.width / 2f, o.y - t.size.height / 2f))
                            }
                        }
                    }
                    BasicText("1  The Sun now (the dot moves along the arc; it is gone once the Sun is behind the cliffs).\n" +
                        "2  Today's path of the Sun, coming down from the upper left (south) toward the right (north-west).\n" +
                        "3  Where today's path meets the cliff line: the Sun disappears here (\"Behind the Palisades 4:02\").\n" +
                        "4  The top of the Palisades, from the elevation data; small bare trees on top in winter.\n" +
                        "5  The cliff face. Snow streaks on its ledges in winter.\n" +
                        "6  The Hudson between you and the cliffs (with the cliffs' reflection); ice floes in midwinter.\n" +
                        "7  The times: when the Sun goes behind the cliffs, then official sunset (flat horizon).",
                        style = st(14), modifier = Modifier.width(900.dp))
                }
            }
        }
    }
}
