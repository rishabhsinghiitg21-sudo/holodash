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
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.border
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

// The Factory HUD, Cluster layout (his pick, 1 Dec 2026, design/hud-v3 option C), with his follow-up the same day:
// portrait first on the Fold's inner screen, the direction on top and the numbers below. Everything is laid out on a
// fixed artboard in dp, scaled to fit: 704 x 932 when the screen is taller than wide (the inner screen in portrait),
// 932 x 704 otherwise (the cluster side by side). Everything else stays black.

/** Portrait: the direction on top, the road, distance and speed below. */
private object Portrait { const val W = 704f; const val H = 932f; const val X = 64f; const val RIGHT = 640f
    val frame = SymbolFrame(352f, 330f, 250f) }
/** Landscape: the symbol and the distance side by side at eye height. */
private object Landscape { const val W = 932f; const val H = 704f; const val TX = 540f
    val frame = SymbolFrame(330f, 300f, 170f) }
/** Labels a step brighter than the old 0.6, so the road reads clearly through the acrylic (his ask, 1 Dec 2026). */
private const val LABEL_ALPHA = 0.8f

@Composable
fun reduceMotionOn(): Boolean {
    val cr = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

@Composable
fun HudScreen(model: AppModel, onSearch: (String) -> Unit = {}) {
    var showSettings by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    val reduceMotion = reduceMotionOn()
    val day = !model.night

    // Keep the screen awake while the HUD is up.
    val view = LocalView.current
    DisposableEffect(model.keepAwake) {
        view.keepScreenOn = model.keepAwake
        onDispose { view.keepScreenOn = false }
    }
    // Full brightness setting (on by default): always maximum, since the acrylic only reflects about 9%. Off: dims at night.
    val window = (LocalContext.current as? Activity)?.window
    val bright = model.fullBrightness || day
    DisposableEffect(bright, window) {
        window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = if (bright) 1f else 0.35f } }
        onDispose { window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } } }
    }

    Box(Modifier.fillMaxSize().background(Factory.ground)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .graphicsLayer { scaleX = if (model.mirrored) -1f else 1f } // mirror for the reflection
        ) {
            val portrait = maxHeight > maxWidth
            val artW = if (portrait) Portrait.W else Landscape.W
            val artH = if (portrait) Portrait.H else Landscape.H
            val frame = if (portrait) Portrait.frame else Landscape.frame
            val m = model.maneuver
            if (m != null) {
                // A new turn: the route is laid down along its path in about 400 ms, easing out, the arrowhead riding
                // its tip. Cut straight to the finished drawing under Remove animations.
                // Far from the turn (over RoadNetwork.NEAR), only the road ahead: a straight line. Close in, the junction.
                val near = isNear(m)
                val key = listOf(m.dir, m.exit, near, portrait)
                val schematic = remember(key) { if (near) schematicSymbol(junction(m.dir, m.exit), frame) else roadAheadSymbol(frame) }
                val drawIn = remember(key) { Animatable(if (reduceMotion) 1f else 0f) }
                LaunchedEffect(key) { if (!reduceMotion) drawIn.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
                val real = model.realJunction
                Canvas(Modifier.fillMaxSize()) {
                    // Real streets when we have them (RoadNetwork.kt), the schematic otherwise.
                    val sym = (if (near && real != null && real.near) cleanSymbol(real, frame, m.distance) else null) ?: schematic
                    onArtboard(artW, artH) { drawIntoCanvas { drawSymbol(it.nativeCanvas, sym, frame, day, drawIn.value) } }
                }
            }
            val measurer = rememberTextMeasurer()
            Canvas(Modifier.fillMaxSize()) {
                onArtboard(artW, artH) {
                    when {
                        m == null -> drawSpeedOnly(model, measurer, day, portrait)
                        portrait -> drawNavigationPortrait(model, m, measurer, day)
                        else -> drawNavigation(model, m, measurer, day)
                    }
                }
            }
        }
        Controls(onSettings = { showSettings = true }, onSearch = { showSearch = true }, onMirror = { model.mirrored = !model.mirrored })
    }
    if (showSettings) SettingsDialog(model, onDismiss = { showSettings = false })
    if (showSearch) SearchDialog(onDismiss = { showSearch = false }, onSearch = { q -> showSearch = false; onSearch(q) })
}

/** Scales and centres the artboard in the canvas, then draws in artboard units. */
private inline fun DrawScope.onArtboard(artW: Float, artH: Float, crossinline block: DrawScope.() -> Unit) {
    val s = min(size.width / artW, size.height / artH)
    val ox = (size.width - artW * s) / 2
    val oy = (size.height - artH * s) / 2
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

/** The width [s] takes at [size] artboard units. */
private fun DrawScope.measureWidth(m: TextMeasurer, s: String, size: Float, weight: Int): Float {
    val toSp = 1f / (density * fontScale)
    val style = TextStyle(fontFamily = FactoryType.expanded, fontWeight = FontWeight(weight), fontSize = (size * toSp).sp, fontFeatureSettings = "tnum")
    return m.measure(s, style, softWrap = false, maxLines = 1).size.width.toFloat()
}

/** One weight step heavier by day, so the hairline type survives the sun. */
private fun w(weight: Int, day: Boolean) = if (day) min(weight + 200, 600) else weight

// ---------- layouts ----------

/** Close enough to the turn to draw its junction; further out (or with no distance) it's the road ahead. */
private fun isNear(m: Maneuver) = !m.distance.isNaN() && m.distance <= RoadNetwork.NEAR

private fun DrawScope.drawNavigation(model: AppModel, man: Maneuver, m: TextMeasurer, day: Boolean) {
    val t = if (model.largeText) 1.18f else 1f
    val tx = Landscape.TX
    val dim = Factory.ink.copy(alpha = LABEL_ALPHA)
    // The distance, light and large, beside the symbol; its unit in small caps right after it.
    val (value, unit) = distance(man.distance, model.useMph)
    val hasNumber = !man.distance.isNaN()   // no number at all when Maps gives none (for example "Head toward …")
    if (hasNumber) {
        val nw = text(m, value, tx - 6f, 372f, 128f * t, w(200, day))
        text(m, unit, tx - 6f + nw + 8f, 372f, 18f * t, w(500, day), dim, tracking = 3f)
    }
    // The move and the road above it, in whole words; far from the turn the move reads "THEN RIGHT".
    val lines = labelBlock(man)
    val last = if (hasNumber) 250f else 340f
    lines.forEachIndexed { i, l -> text(m, l, tx, last - (lines.size - 1 - i) * 24f * t, 16f * t, w(500, day), dim, tracking = 3.2f) }
    // A faint rule, then the speed, quiet until the red block appears.
    drawLine(Factory.ink.copy(alpha = 0.16f), Offset(tx, 412f), Offset(Landscape.W - 72f, 412f), 1.2f)
    drawSpeedBlock(model, m, day, x = tx, baseline = 474f, size = 40f * t)
    drawGps(model, m, day, Landscape.W)
}

/**
 * Portrait (his preference on the Fold, 1 Dec 2026): the direction fills the top; below it the move and the road, then
 * one row: the distance large on the left, the speed and limit on the right with a large coded block, so its colour
 * reads from across the car (his ask, same day). The route itself always stays white.
 */
private fun DrawScope.drawNavigationPortrait(model: AppModel, man: Maneuver, m: TextMeasurer, day: Boolean) {
    val t = if (model.largeText) 1.18f else 1f
    val x = Portrait.X; val right = Portrait.RIGHT; val base = 820f
    val dim = Factory.ink.copy(alpha = LABEL_ALPHA)
    val (value, unit) = distance(man.distance, model.useMph)
    val hasNumber = !man.distance.isNaN()
    if (hasNumber) {
        val nw = text(m, value, x - 8f, base, 150f * t, w(200, day))
        text(m, unit, x - 8f + nw + 10f, base, 20f * t, w(500, day), dim, tracking = 3f)
    }
    val lines = labelBlock(man)
    val last = if (hasNumber) 676f else base
    lines.forEachIndexed { i, l -> text(m, l, x, last - (lines.size - 1 - i) * 28f * t, 17f * t, w(500, day), dim, tracking = 3.4f) }
    drawLimitColumn(model, m, day, right, t)
    drawGps(model, m, day, Portrait.W)
}

/** Right of the distance: the unit, the speed with "/ limit", a large coded block, and its word. Right-aligned. */
private fun DrawScope.drawLimitColumn(model: AppModel, m: TextMeasurer, day: Boolean, right: Float, t: Float) {
    val quiet = Factory.ink.copy(alpha = 0.55f)
    text(m, model.unitLabel, right, 712f, 11f * t, w(500, day), quiet, tracking = 3f, anchor = Anchor.END)
    val lw = text(m, "/ ${model.displayLimit ?: "--"}", right, 768f, 26f * t, w(300, day), quiet, anchor = Anchor.END)
    text(m, "${model.displaySpeed}", right - lw - 10f, 768f, 64f * t, w(300, day), anchor = Anchor.END)
    // The block always comes with its word, so the state never rests on colour alone.
    val (word, col) = when {
        model.displayLimit == null -> "NO LIMIT" to Factory.ink.copy(alpha = 0.7f)
        model.isOver -> "OVER" to Factory.over
        else -> "WITHIN" to Factory.within
    }
    val bw = 132f * t; val bh = 20f * t; val by = 784f
    if (model.displayLimit == null) drawRect(col, Offset(right - bw + 1f, by + 1f), Size(bw - 2f, bh - 2f), style = Stroke(2f))
    else drawRect(col, Offset(right - bw, by), Size(bw, bh))
    text(m, word, right, by + bh + 26f, 14f * t, w(500, day), col, tracking = 3.2f, anchor = Anchor.END)
}

/** The move and the road in whole words, up to 26 characters a line (the road on at most two). */
private fun labelBlock(man: Maneuver): List<String> {
    val (move, road) = labelLines(man)
    val near = !man.distance.isNaN() && man.distance <= RoadNetwork.NEAR
    return wrap((if (near || man.distance.isNaN()) "" else "THEN ") + move, 26) + (road?.let { wrap(it, 26).take(2) } ?: emptyList())
}

/** Whole words up to [max] characters a line; never squeezed, never an ellipsis. */
private fun wrap(s: String, max: Int): List<String> {
    val out = mutableListOf<String>()
    for (word in s.split(" ")) {
        val cur = out.lastOrNull()
        if (cur != null && cur.length + 1 + word.length <= max) out[out.size - 1] = "$cur $word" else out += word
    }
    return out
}

private fun DrawScope.drawSpeedOnly(model: AppModel, m: TextMeasurer, day: Boolean, portrait: Boolean) {
    val t = if (model.largeText) 1.18f else 1f
    // Centred on the screen: the speed and its "/ limit" as one group.
    val size = 150f * t
    val group = measureWidth(m, "${model.displaySpeed}", size, w(300, day)) + 14f + measureWidth(m, "/ ${model.displayLimit ?: "--"}", 28f, w(300, day))
    val artW = if (portrait) Portrait.W else Landscape.W
    drawSpeedBlock(model, m, day, x = (artW - group) / 2, baseline = if (portrait) 500f else 400f, size = size)
    drawGps(model, m, day, if (portrait) Portrait.W else Landscape.W)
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

private fun DrawScope.drawGps(model: AppModel, m: TextMeasurer, day: Boolean, artW: Float) {
    // In demo mode the readings are simulated: say so, so no photo passes demo numbers off as a real drive.
    val g = when { model.demo -> "DEMO"; model.gpsBars == 0 -> "NO GPS"; else -> "GPS ${model.gpsBars}" }
    text(m, g, artW - 56f, 78f, 9.5f, w(500, day), Factory.ink.copy(alpha = Factory.labelAlpha), tracking = 3f, anchor = Anchor.END)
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
    if (d.isNaN()) return "--" to ""   // Maps gave the move but no distance (for example "Head toward …" at the start)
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
private fun Controls(onSettings: () -> Unit, onSearch: () -> Unit, onMirror: () -> Unit) {
    // (1 Dec 2026, his ask) clearly visible: settings and search top left, mirroring top right. Never mirrored themselves.
    val tint = Factory.ink.copy(alpha = 0.55f)
    Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 6.dp).padding(top = 2.dp)) {
        ControlButton(onSettings) { Icon(Icons.Outlined.Settings, "Settings", tint = tint, modifier = Modifier.size(22.dp)) }
        ControlButton(onSearch) { Icon(Icons.Outlined.Search, "Search a destination", tint = tint, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.weight(1f))
        ControlButton(onMirror) { MirrorGlyph(tint) }
    }
}

/** Search a destination from the HUD: the place is handed to Google Maps, which routes; the HUD follows. */
@Composable
private fun SearchDialog(onDismiss: () -> Unit, onSearch: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val go = { if (query.isNotBlank()) onSearch(query.trim()) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        FactoryTheme {
            androidx.compose.foundation.layout.Column(
                Modifier.background(Factory.ground).border(1.dp, Factory.ink.copy(alpha = Factory.contextAlpha)).padding(24.dp).fillMaxWidth()
            ) {
                FactoryLabel("DESTINATION")
                Spacer(Modifier.size(12.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { androidx.compose.material3.Text("Search address or place", color = Factory.ink.copy(alpha = Factory.contextAlpha)) },
                    trailingIcon = { androidx.compose.material3.IconButton(onClick = go) { Icon(Icons.Outlined.Search, "Search", tint = Factory.ink) } },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { go() }),
                    shape = FactoryControls.square,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Factory.ink, unfocusedTextColor = Factory.ink, focusedBorderColor = Factory.ink,
                        unfocusedBorderColor = Factory.ink.copy(alpha = Factory.contextAlpha), cursorColor = Factory.ink,
                        focusedContainerColor = Factory.ground, unfocusedContainerColor = Factory.ground,
                    ),
                )
                Spacer(Modifier.size(10.dp))
                androidx.compose.material3.Text("Google Maps finds the place and starts navigating. Come back to HoloDash to see the turns.",
                    color = Factory.ink.copy(alpha = Factory.labelAlpha), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
        }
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
