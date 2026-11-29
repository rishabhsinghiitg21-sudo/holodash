package com.rishabh.holodash

import android.app.Activity
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

// The Factory HUD. Everything is laid out on a 751 x 475 artboard (the cover screen in landscape,
// in dp) and scaled to fit whichever screen it runs on, so positions match the approved sandbox exactly.

private const val ART_W = 751f
private const val ART_H = 475f

@Composable
fun reduceMotionOn(): Boolean {
    val cr = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

@Composable
fun HudScreen(model: AppModel) {
    var showSettings by remember { mutableStateOf(false) }
    val reduceMotion = reduceMotionOn()
    val day = !model.night

    // Keep the screen awake while the HUD is up.
    val view = LocalView.current
    DisposableEffect(model.keepAwake) {
        view.keepScreenOn = model.keepAwake
        onDispose { view.keepScreenOn = false }
    }
    // Full brightness by day (the acrylic only reflects about 9%), dimmed at night so it doesn't dazzle.
    val window = (LocalContext.current as? Activity)?.window
    DisposableEffect(day, window) {
        window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = if (day) 1f else 0.35f } }
        onDispose { window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } } }
    }

    Box(Modifier.fillMaxSize().background(Factory.ground)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .graphicsLayer { scaleX = if (model.mirrored) -1f else 1f } // mirror for the reflection
        ) {
            val m = model.maneuver
            if (m != null) {
                // A new turn: the road skeleton appears and the route ribbon is laid down along its path in about
                // 400 ms, easing out. Cut straight to the finished drawing under Remove animations.
                val key = m.dir to m.exit
                val j = remember(key) { junction(m.dir, m.exit) }
                val drawIn = remember(key) { Animatable(if (reduceMotion) 1f else 0f) }
                LaunchedEffect(key) { if (!reduceMotion) drawIn.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
                Canvas(Modifier.fillMaxSize()) {
                    onArtboard { drawIntoCanvas { drawJunction(it.nativeCanvas, j, day, drawIn.value) } }
                }
            }
            val measurer = rememberTextMeasurer()
            Canvas(Modifier.fillMaxSize()) {
                onArtboard { if (m != null) drawNavigation(model, m, measurer, day) else drawSpeedOnly(model, measurer, day) }
            }
        }
        Controls(onSettings = { showSettings = true }, onMirror = { model.mirrored = !model.mirrored })
    }
    if (showSettings) SettingsDialog(model, onDismiss = { showSettings = false })
}

/** Scales and centres the 751 x 475 artboard in the canvas, then draws in artboard units. */
private inline fun DrawScope.onArtboard(crossinline block: DrawScope.() -> Unit) {
    val s = min(size.width / ART_W, size.height / ART_H)
    val ox = (size.width - ART_W * s) / 2
    val oy = (size.height - ART_H * s) / 2
    withTransform({ translate(ox, oy); scale(s, s, Offset.Zero) }) { block() }
}

// ---------- text on the artboard ----------

private enum class Anchor { START, END }

/** Draws text with its baseline at [y], sized in artboard units (the artboard transform scales it to the screen). */
private fun DrawScope.text(
    m: TextMeasurer, s: String, x: Float, y: Float, size: Float, weight: Int,
    color: Color = Factory.ink, tracking: Float = 0f, anchor: Anchor = Anchor.START,
): Float {
    val toSp = 1f / (density * fontScale)
    val style = TextStyle(
        fontFamily = FactoryType.expanded, fontWeight = FontWeight(weight),
        fontSize = (size * toSp).sp, letterSpacing = (tracking * toSp).sp, color = color,
        fontFeatureSettings = "tnum",
    )
    val r = m.measure(s, style, softWrap = false, maxLines = 1)
    val left = if (anchor == Anchor.END) x - r.size.width else x
    drawText(r, topLeft = Offset(left, y - r.firstBaseline))
    return r.size.width.toFloat()
}

/** One weight step heavier by day, so the hairline type survives the sun. */
private fun w(weight: Int, day: Boolean) = if (day) min(weight + 200, 600) else weight

// ---------- layouts ----------

private fun DrawScope.drawNavigation(model: AppModel, man: Maneuver, m: TextMeasurer, day: Boolean) {
    val t = if (model.largeText) 1.18f else 1f
    drawSpeedBlock(model, m, day, x = 44f, baseline = 96f, size = 50f * t)
    // The move and the road on two short lines, then the distance, bottom right.
    val (move, road) = labelLines(man)
    val dim = Factory.ink.copy(alpha = Factory.labelAlpha)
    if (road != null) {
        text(m, move, 709f, 312f, 11f * t, w(500, day), dim, tracking = 3f, anchor = Anchor.END)
        text(m, fit(road, 30), 709f, 330f, 11f * t, w(500, day), dim, tracking = 3f, anchor = Anchor.END)
    } else {
        text(m, move, 709f, 330f, 11f * t, w(500, day), dim, tracking = 3f, anchor = Anchor.END)
    }
    val (value, unit) = distance(man.distance, model.useMph)
    val unitW = text(m, unit, 709f, 420f, 16f * t, w(300, day), Factory.ink.copy(alpha = Factory.labelAlpha), anchor = Anchor.END)
    text(m, value, 709f - unitW - 6f, 420f, 100f * t, w(200, day), anchor = Anchor.END)
    drawGps(model, m, day)
}

private fun DrawScope.drawSpeedOnly(model: AppModel, m: TextMeasurer, day: Boolean) {
    val t = if (model.largeText) 1.18f else 1f
    drawSpeedBlock(model, m, day, x = 120f, baseline = 290f, size = 150f * t)
    drawGps(model, m, day)
}

/** Speed set light, the limit beside it, the unit in small caps, then the coded state block. */
private fun DrawScope.drawSpeedBlock(model: AppModel, m: TextMeasurer, day: Boolean, x: Float, baseline: Float, size: Float) {
    val k = size / 50f
    // Labels stay small caps: they grow at most 1.4 times when the numeral is set large (speed-only).
    val lk = min(k, 1.4f)
    val sw = text(m, "${model.displaySpeed}", x, baseline, size, w(300, day))
    text(m, "/ ${model.displayLimit ?: "--"}", x + sw + 10f * lk, baseline, 20f * lk, w(300, day), Factory.ink.copy(alpha = 0.5f))
    val unitBase = baseline + 12f * k + 10f * lk
    text(m, model.unitLabel, x + 2f * k, unitBase, 9.5f * lk, w(500, day), Factory.ink.copy(alpha = 0.5f), tracking = 3f * lk)
    val top = unitBase + 10f * lk
    val bx = x + 2f * k
    val bw = 30f * lk; val bh = 8f * lk
    // The block always comes with its word, so the state never rests on colour alone.
    val wordX = bx + bw + 8f * lk
    when {
        model.displayLimit == null -> {
            drawRect(noLimitOutline, Offset(bx, top), Size(bw, bh), style = Stroke(1.1f))
            text(m, "NO LIMIT", wordX, top + bh, 9.5f * lk, w(500, day), Factory.ink.copy(alpha = 0.5f), tracking = 3f * lk)
        }
        model.isOver -> {
            drawRect(Factory.over, Offset(bx, top), Size(bw, bh))
            text(m, "OVER", wordX, top + bh, 9.5f * lk, w(500, day), Factory.over, tracking = 3f * lk)
        }
        else -> {
            drawRect(Factory.within, Offset(bx, top), Size(bw, bh))
            text(m, "WITHIN", wordX, top + bh, 9.5f * lk, w(500, day), Factory.within, tracking = 3f * lk)
        }
    }
}

private fun DrawScope.drawGps(model: AppModel, m: TextMeasurer, day: Boolean) {
    // In demo mode the readings are simulated: say so, so no photo passes demo numbers off as a real drive.
    val g = when { model.demo -> "DEMO"; model.gpsBars == 0 -> "NO GPS"; else -> "GPS ${model.gpsBars}" }
    text(m, g, 709f, 70f, 9.5f, w(500, day), Factory.ink.copy(alpha = Factory.labelAlpha), tracking = 3f, anchor = Anchor.END)
}

// ---------- copy ----------

/** The move in a word or two, and the road when Maps names one ("RIGHT" and "100 FEET RD"). */
fun labelLines(m: Maneuver): Pair<String, String?> {
    val move = when (m.dir) {
        Dir.LEFT -> "LEFT"
        Dir.RIGHT -> "RIGHT"
        Dir.SLIGHT_LEFT -> "SLIGHT LEFT"
        Dir.SLIGHT_RIGHT -> "SLIGHT RIGHT"
        Dir.FORK_LEFT -> "KEEP LEFT"
        Dir.FORK_RIGHT -> "KEEP RIGHT"
        Dir.EXIT_LEFT -> "EXIT LEFT"
        Dir.EXIT_RIGHT -> "EXIT RIGHT"
        Dir.MERGE -> "MERGE"
        Dir.STRAIGHT -> "STRAIGHT ON"
        Dir.UTURN -> "U-TURN"
        Dir.ARRIVE -> "ARRIVE"
        Dir.ROUNDABOUT -> "ROUNDABOUT" + (m.exit?.let { ", ${ordinal(it)} EXIT" } ?: "")
    }
    val road = shortRoad(m.primary)
    val isInstruction = Regex("^(turn|keep|continue|head|slight|take|exit|merge|make|at the|arrive|your|destination|ahead)", RegexOption.IGNORE_CASE)
        .containsMatchIn(m.primary.trim())
    val isSide = Regex("^(THE )?(LEFT|RIGHT)$").matches(road) // "on the left" is a side, not a road
    return move to road.takeUnless { it.isBlank() || isInstruction || isSide }
}

/** One line for logs and tests: "RIGHT, 100 FEET RD". */
fun label(m: Maneuver): String = labelLines(m).let { (move, road) -> if (road == null) move else "$move, $road" }

/** Keeps a road name to its place: whole words while they fit, never squeezed. */
private fun fit(s: String, max: Int): String {
    if (s.length <= max) return s
    val words = s.split(" ")
    var out = ""
    for (w in words) { val next = if (out.isEmpty()) w else "$out $w"; if (next.length > max) break; out = next }
    return out.ifEmpty { s.take(max) }
}

private fun ordinal(n: Int) = when (n) { 1 -> "1ST"; 2 -> "2ND"; 3 -> "3RD"; else -> "${n}TH" }

/** Road names in caps with the usual short forms, so they fit their place without shrinking. */
fun shortRoad(s: String): String {
    var r = s.trim().uppercase(Locale.US)
    listOf("ROAD" to "RD", "STREET" to "ST", "AVENUE" to "AVE", "CROSS" to "CR", "MAIN" to "MAIN", "NATIONAL HIGHWAY" to "NH", "HIGHWAY" to "HWY")
        .forEach { (long, short) -> r = r.replace(Regex("\\b$long\\b"), short) }
    return r
}

/** Distance to the manoeuvre in the user's units: m / km, or ft / mi in mph mode. */
fun distance(d: Double, mph: Boolean): Pair<String, String> {
    if (mph) {
        val feet = d * 3.28084
        if (feet >= 1000) return String.format(Locale.US, "%.1f", d / 1609.34) to "MI"
        val step = if (feet < 100) 10.0 else 50.0
        return "${((feet / step).roundToInt() * step).toInt()}" to "FT"
    }
    if (d >= 995) return String.format(Locale.US, "%.1f", d / 1000) to "KM"
    return "${(d / 10).roundToInt() * 10}" to "M"
}

// ---------- controls (never mirrored) ----------

@Composable
private fun Controls(onSettings: () -> Unit, onMirror: () -> Unit) {
    val tint = Factory.ink.copy(alpha = 0.18f)
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 6.dp).padding(top = 2.dp)) {
        ControlButton(onSettings) { Icon(Icons.Outlined.Settings, "Settings", tint = tint, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.weight(1f))
        ControlButton(onMirror) { MirrorGlyph(tint) }
    }
}

@Composable
private fun ControlButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    // 48 dp touch target around a small, quiet glyph.
    Box(
        Modifier
            .size(48.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** A double-headed horizontal arrow: flips the mirroring. */
@Composable
private fun MirrorGlyph(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val u = density
        val y = size.height / 2
        val sw = 1.8f * u
        val l = 1.5f * u; val r = size.width - 1.5f * u; val a = 4.5f * u
        drawLine(tint, Offset(l, y), Offset(r, y), sw, StrokeCap.Round)
        drawLine(tint, Offset(l, y), Offset(l + a, y - a), sw, StrokeCap.Round)
        drawLine(tint, Offset(l, y), Offset(l + a, y + a), sw, StrokeCap.Round)
        drawLine(tint, Offset(r, y), Offset(r - a, y - a), sw, StrokeCap.Round)
        drawLine(tint, Offset(r, y), Offset(r - a, y + a), sw, StrokeCap.Round)
    }
}
