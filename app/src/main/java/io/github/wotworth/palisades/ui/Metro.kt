// Copied from Wotworth/Traffic app/src/main/java/io/github/wotworth/commute/ui/Metro.kt at 2c9a8d6
// (the Commute app), trimmed to what the tile settings page uses; values moved to PalisadesTokens.
package io.github.wotworth.palisades.ui

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.wotworth.palisades.PalisadesTokens
import io.github.wotworth.palisades.PalisadesTokens.Motion
import io.github.wotworth.palisades.PalisadesTokens.Page
import io.github.wotworth.palisades.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The launcher's unit: 1 epx = window width / 360. */
@Immutable
data class Epx(val dpPerEpx: Float) {
    operator fun invoke(epx: Float): Dp = (epx * dpPerEpx).dp
}

val LocalEpx = staticCompositionLocalOf { Epx(1f) }

private fun argbColor(v: Long) = Color(v.toInt())
val White get() = argbColor(PalisadesTokens.Colors.TEXT)
val Secondary get() = argbColor(Page.TEXT_SECONDARY)

/** Selawik, one family per file so Light and Semilight never collide. */
enum class Weight(val res: Int) {
    Light(R.font.selawik_light), Semilight(R.font.selawik_semilight), Regular(R.font.selawik_regular), Semibold(R.font.selawik_semibold);

    val family: FontFamily by lazy { FontFamily(Font(res)) }
}

/** A text style in epx that ignores the system font scale, with trimmed line height. */
@Composable
fun metroStyle(sizeEpx: Float, weight: Weight, color: Color = White): TextStyle {
    val size = with(LocalDensity.current) { LocalEpx.current(sizeEpx).toSp() }
    return TextStyle(
        color = color,
        fontFamily = weight.family,
        fontSize = size,
        lineHeight = size,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None),
    )
}

/** Screenshot tests switch off motion so pages settle. */
@Volatile var stillForScreenshots = false
fun animationsOn() = !stillForScreenshots && ValueAnimator.areAnimatorsEnabled()

/** The root: black, edge to edge, with the epx unit for this window. */
@Composable
fun MetroTheme(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(argbColor(Page.BACKGROUND))) {
        CompositionLocalProvider(LocalEpx provides Epx(maxWidth.value / Page.EPX_PER_WIDTH)) { content() }
    }
}

/** The Windows Phone tilt: the item leans toward the finger and sinks a little. No ripple or highlight. */
fun Modifier.tilt(): Modifier = composed {
    var rx by remember { mutableFloatStateOf(0f) }
    var ry by remember { mutableFloatStateOf(0f) }
    var sink by remember { mutableFloatStateOf(0f) }
    this
        .pointerInput(Unit) {
            coroutineScope {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    fun apply(x: Float, y: Float, size: IntSize) {
                        if (!animationsOn()) return
                        val nx = ((x / size.width) * 2 - 1).coerceIn(-1f, 1f)
                        val ny = ((y / size.height) * 2 - 1).coerceIn(-1f, 1f)
                        val wide = (size.height.toFloat() / size.width).coerceIn(0.15f, 1f)
                        ry = nx * Motion.TILT_MAX_DEGREES * wide
                        rx = -ny * Motion.TILT_MAX_DEGREES * 0.5f
                        sink = Motion.TILT_MAX_SINK * (1 - maxOf(abs(nx), abs(ny)))
                    }
                    apply(down.position.x, down.position.y, size)
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        apply(c.position.x, c.position.y, size)
                    }
                    launch {
                        delay(Motion.TILT_RELEASE_DELAY_MS.toLong())
                        val steps = (Motion.TILT_RELEASE_MS / 16).coerceAtLeast(1)
                        val x0 = rx; val y0 = ry; val s0 = sink
                        for (i in 1..steps) {
                            val f = 1f - i.toFloat() / steps
                            rx = x0 * f; ry = y0 * f; sink = s0 * f
                            delay(16)
                        }
                        rx = 0f; ry = 0f; sink = 0f
                    }
                }
            }
        }
        .graphicsLayer {
            rotationX = rx; rotationY = ry
            val s = 1f - sink
            scaleX = s; scaleY = s
            cameraDistance = Motion.TILT_CAMERA * density
        }
}

/** A tap that a moving finger can't trigger, with the tilt and no highlight. */
fun Modifier.metroPress(onClick: () -> Unit): Modifier = composed {
    val click by rememberUpdatedState(onClick)
    this
        .semantics(mergeDescendants = true) { role = Role.Button; onClick { click(); true } }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val slop = viewConfiguration.touchSlop
                while (true) {
                    val e = awaitPointerEvent()
                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                    if ((c.position - down.position).getDistance() > slop) break
                    if (!c.pressed) { c.consume(); click(); break }
                }
            }
        }
        .tilt()
}

@Composable
fun MText(text: String, sizeEpx: Float, weight: Weight = Weight.Regular, color: Color = White, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    BasicText(text, modifier, style = metroStyle(sizeEpx, weight, color), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** The page top: the app's name in small capitals, then the page title, lowercase and Light. */
@Composable
fun PageTitle(app: String, title: String) {
    val epx = LocalEpx.current
    Column(Modifier.fillMaxWidth().padding(start = epx(Page.SIDE), end = epx(Page.SIDE), top = epx(Page.APP_TITLE_TOP))) {
        MText(app.uppercase(), Page.APP_TITLE_SIZE, Weight.Semibold)
        MText(title.lowercase(), Page.TITLE_SIZE, Weight.Light, maxLines = 1, modifier = Modifier.padding(top = epx(Page.TITLE_GAP)))
    }
}

@Composable
fun SectionHeader(title: String) {
    val epx = LocalEpx.current
    MText(
        title.lowercase(), Page.SECTION_SIZE, Weight.Light,
        modifier = Modifier.padding(start = epx(Page.SIDE), end = epx(Page.SIDE), top = epx(Page.SECTION_TOP), bottom = epx(Page.SECTION_BOTTOM)),
    )
}

/** A settings item: the name, and its value or a hint underneath at 60%. Tapping does [onClick]. */
@Composable
fun Item(title: String, detail: String? = null, titleColor: Color = White, onClick: (() -> Unit)? = null) {
    val epx = LocalEpx.current
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.metroPress(onClick) else Modifier)
            .heightIn(min = epx(Page.ITEM_MIN_HEIGHT))
            .padding(horizontal = epx(Page.SIDE), vertical = epx(Page.ITEM_PAD)),
        verticalArrangement = Arrangement.Center,
    ) {
        MText(title, Page.ITEM_SIZE, Weight.Regular, titleColor)
        if (!detail.isNullOrEmpty()) MText(detail, Page.ITEM_DETAIL_SIZE, Weight.Regular, Secondary)
    }
}

/**
 * A settings item with a Windows Phone toggle switch at the right (the launcher's: a 44 x 20 epx pill with a
 * 2 epx outline and a 10 epx knob). On: filled white with a black knob; off: outline only.
 */
@Composable
fun ToggleItem(title: String, detail: String, on: Boolean, onClick: () -> Unit) {
    val epx = LocalEpx.current
    Row(
        Modifier.fillMaxWidth().metroPress(onClick)
            .semantics { stateDescription = if (on) "on" else "off" }
            .heightIn(min = epx(Page.ITEM_MIN_HEIGHT))
            .padding(horizontal = epx(Page.SIDE), vertical = epx(Page.ITEM_PAD)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = epx(Page.SIDE))) {
            MText(title, Page.ITEM_SIZE, Weight.Regular)
            MText(detail, Page.ITEM_DETAIL_SIZE, Weight.Regular, Secondary)
        }
        Canvas(Modifier.width(epx(Page.TOGGLE_W)).height(epx(Page.TOGGLE_H))) {
            val stroke = epx(Page.TOGGLE_STROKE).toPx()
            val knob = epx(Page.TOGGLE_KNOB).toPx()
            val r = size.height / 2
            if (on) drawRoundRect(White, cornerRadius = CornerRadius(r, r))
            else drawRoundRect(White, topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(r, r), style = Stroke(stroke))
            val cx = if (on) size.width - r else r
            drawCircle(if (on) Color.Black else White, knob / 2, Offset(cx, r))
        }
    }
}
