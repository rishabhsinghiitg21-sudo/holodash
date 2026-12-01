package com.rishabh.holodash

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

// The junction symbol (Cluster HUD, his pick on 1 Dec 2026, cleaned up at his ask the same day). The next turn only:
// your route as one heavy stroke ending in an arrowhead, every other road at that junction as a thin straight stub at
// its true angle, a roundabout as a true circle with its exits at their real angles. Real topology and angles, clean
// geometry. The approach line shortens as the turn comes closer, so the drawing itself counts down. Far from the turn
// it is the road ahead: one straight line, with its arrowhead.

/** Where the symbol sits on the artboard: centre and radius, in artboard units. */
class SymbolFrame(val cx: Float, val cy: Float, val r: Float) {
    /** The route's end, as a share of r: the arrowhead always sits in the fully bright part. */
    val tip get() = r * 0.62f
}

/** A symbol ready to draw, in artboard units. */
class SymbolShape(
    val roads: List<Path>,
    val route: Path,
    val ring: FloatArray? = null,
    val destination: Boolean = false,
)

/** A point at [radius] from the centre, at [deg] degrees from straight up, clockwise. */
private fun SymbolFrame.at(deg: Double, radius: Float): FloatArray {
    val a = Math.toRadians(deg)
    return floatArrayOf(cx + (radius * sin(a)).toFloat(), cy - (radius * cos(a)).toFloat())
}

/** How long the approach is drawn: about a quarter of the radius at the turn, nearly all of it 250 m out. */
private fun SymbolFrame.approach(distance: Double): Float {
    val d = if (distance.isNaN()) RoadNetwork.NEAR else distance.coerceIn(0.0, RoadNetwork.NEAR)
    return r * (0.26f + 0.66f * (d / RoadNetwork.NEAR).toFloat())
}

/** Far from the turn: the road ahead as one straight line, arrowhead up. */
fun roadAheadSymbol(f: SymbolFrame) = SymbolShape(emptyList(), Path().apply { moveTo(f.cx, f.cy + f.r); lineTo(f.cx, f.cy - f.tip) })

/** The schematic junctions (RoadShapes.kt, drawn round 360, 250) scaled into the frame; the fallback without streets. */
fun schematicSymbol(j: Junction, f: SymbolFrame): SymbolShape {
    val k = f.r / 275f
    val m = Matrix().apply { setScale(k, k, 360f, 250f); postTranslate(f.cx - 360f, f.cy - 250f) }
    fun t(p: Path) = Path(p).apply { transform(m) }
    val ring = j.ring?.let { r -> floatArrayOf(f.cx + (r[0] - 360f) * k, f.cy + (r[1] - 250f) * k, r[2] * k) }
    return SymbolShape(j.roads.map(::t), t(j.route), ring, destination = j.destination != null)
}

/**
 * Real streets (RoadNetwork.kt: metres, junction at the origin, you heading up) drawn clean, or null when the shape
 * doesn't suit a clean drawing (a U-turn through a junction), so the schematic shows instead.
 */
fun cleanSymbol(j: RealJunction, f: SymbolFrame, distance: Double): SymbolShape? {
    val len = f.approach(distance)
    if (j.ringCount > 0) return cleanRoundabout(j, f, len)
    val k = j.route.indices.minByOrNull { hypot(j.route[it][0], j.route[it][1]) } ?: return null
    val exit = angleAlong(j.route.subList(k, j.route.size)) ?: return null
    if (abs(exit) > 150) return null
    val arms = merge(j.arms.mapNotNull(::angleAlong))
    val roads = arms.map { a -> Path().apply { moveTo(f.cx, f.cy); f.at(a, f.r).let { lineTo(it[0], it[1]) } } }
    // Up the approach, one rounded corner, out along the exit's true angle.
    val c = f.r * 0.16f
    val route = Path().apply {
        moveTo(f.cx, f.cy + len)
        if (j.destination) { lineTo(f.cx, f.cy); return@apply }
        lineTo(f.cx, f.cy + c)
        val out = f.at(exit, c); quadTo(f.cx, f.cy, out[0], out[1])
        f.at(exit, f.tip).let { lineTo(it[0], it[1]) }
    }
    return SymbolShape(roads, route, destination = j.destination)
}

/**
 * A roundabout as a true circle, its roads at their real places round it: you join it where you really do, go round
 * clockwise (left-hand traffic) and leave where your exit really is.
 */
private fun cleanRoundabout(j: RealJunction, f: SymbolFrame, len: Float): SymbolShape? {
    val rr = f.r * 0.3f
    val ringPts = j.arms.take(j.ringCount).flatten()
    if (ringPts.isEmpty()) return null
    val rm = ringPts.map { hypot(it[0], it[1]) }.average()          // the ring's radius in metres
    fun deg(p: DoubleArray) = Math.toDegrees(atan2(p[0], p[1]))
    val near = j.route.indices.filter { hypot(j.route[it][0], j.route[it][1]) <= rm * 1.3 }
    if (near.isEmpty()) return null
    val entry = deg(j.route[near.first()])
    val exit = deg(j.route[near.last()])
    // The road you come in on is drawn by the route itself, so its thin twin is left out.
    val exits = merge(j.arms.drop(j.ringCount).mapNotNull { a -> a.firstOrNull()?.let(::deg) })
        .filter { abs(((it - entry + 540) % 360) - 180) > 20 }
    val roads = exits.map { a -> Path().apply { f.at(a, rr).let { moveTo(it[0], it[1]) }; f.at(a, f.r).let { lineTo(it[0], it[1]) } } }
    // Clockwise on screen from where you join to where you leave, forwards and less than one whole turn.
    var sweep = exit - entry
    while (sweep <= 5) sweep += 360.0
    while (sweep >= 360) sweep -= 360.0
    val join = f.at(entry, rr)
    val route = Path().apply {
        // You drive straight up into the ring where you join it (on its lower half), as you would in the car.
        if (abs(((entry - 180 + 540) % 360) - 180) <= 80) moveTo(join[0], maxOf(f.cy + len, join[1] + f.r * 0.16f))
        else f.at(entry, maxOf(len, rr + f.r * 0.16f)).let { moveTo(it[0], it[1]) }
        lineTo(join[0], join[1])
        arcTo(RectF(f.cx - rr, f.cy - rr, f.cx + rr, f.cy + rr), (entry - 90).toFloat(), sweep.toFloat(), false)
        f.at(exit, f.tip).let { lineTo(it[0], it[1]) }
    }
    return SymbolShape(roads, route, ring = floatArrayOf(f.cx, f.cy, rr))
}

/** The direction a polyline leaves its first point, judged 25 m along it (degrees from up, clockwise). */
private fun angleAlong(p: List<DoubleArray>): Double? {
    if (p.size < 2) return null
    var left = 25.0; var a = p[0]
    for (i in 1 until p.size) {
        val d = hypot(p[i][0] - a[0], p[i][1] - a[1])
        if (d >= left) { val t = left / d; a = doubleArrayOf(a[0] + (p[i][0] - a[0]) * t, a[1] + (p[i][1] - a[1]) * t); break }
        left -= d; a = p[i]
    }
    val dx = a[0] - p[0][0]; val dy = a[1] - p[0][1]
    return if (hypot(dx, dy) < 4) null else Math.toDegrees(atan2(dx, dy))
}

/** One stub per road: the two carriageways of a divided road, a few degrees apart, become one line. */
private fun merge(angles: List<Double>): List<Double> {
    val out = mutableListOf<Double>()
    for (a in angles.sorted()) if (out.none { abs(((a - it + 540) % 360) - 180) < 14 }) out += a
    return out
}

/** Draws the symbol. [progress] lays the route down along its path when a new turn arrives (0 to 1). */
fun drawSymbol(canvas: android.graphics.Canvas, sym: SymbolShape, f: SymbolFrame, day: Boolean, progress: Float = 1f) {
    val ink = Factory.ink.toArgb()
    val w = if (day) 11f else 9f
    val box = RectF(f.cx - f.r - 4, f.cy - f.r - 4, f.cx + f.r + 4, f.cy + f.r + 4)
    val layer = canvas.saveLayer(box, null)

    val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = if (day) 3.2f else 2.6f; strokeCap = Paint.Cap.BUTT
        color = Factory.ink.copy(alpha = if (day) 0.7f else 0.5f).toArgb()
    }
    sym.roads.forEach { canvas.drawPath(it, thin) }
    sym.ring?.let { canvas.drawCircle(it[0], it[1], it[2], thin) }

    val pm = PathMeasure(sym.route, false)
    val total = tipLength(pm, f)
    val end = total * progress.coerceIn(0f, 1f)
    val heavy = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.BUTT; strokeJoin = Paint.Join.ROUND; color = ink }
    val head = w * 2.8f; val half = w * 1.85f
    val arrow = !sym.destination && end > head
    val body = Path()
    pm.getSegment(0f, if (arrow) end - head * 0.9f else end, body, true)
    canvas.drawPath(body, heavy)
    val pos = FloatArray(2); val tan = FloatArray(2)
    if (arrow) {
        // The arrowhead rides the tip as the route is laid down, and is always there once it is.
        pm.getPosTan(end, pos, tan)
        val bx = pos[0] - tan[0] * head; val by = pos[1] - tan[1] * head
        val tri = Path().apply {
            moveTo(pos[0], pos[1]); lineTo(bx - tan[1] * half, by + tan[0] * half); lineTo(bx + tan[1] * half, by - tan[0] * half); close()
        }
        canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = ink })
    }
    if (sym.destination && progress >= 1f) {
        pm.getPosTan(total, pos, null)
        canvas.drawCircle(pos[0], pos[1], w * 1.7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w * 0.55f; color = ink })
    }

    // Soft edge: full strength to 60% of the radius, gone at the circle.
    val mask = Paint().apply {
        shader = android.graphics.RadialGradient(f.cx, f.cy, f.r, intArrayOf(0xFF000000.toInt(), 0xFF000000.toInt(), 0x00000000),
            floatArrayOf(0f, 0.6f, 1f), android.graphics.Shader.TileMode.CLAMP)
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
    }
    canvas.drawRect(box, mask)
    canvas.restoreToCount(layer)
}

/**
 * How far along [pm] to draw so the route ends where it first leaves the frame's tip radius after having been inside
 * it: the arrowhead then always sits in the fully bright part, whatever the drawing.
 */
private fun tipLength(pm: PathMeasure, f: SymbolFrame): Float {
    val len = pm.length; val pos = FloatArray(2); var inside = false; var d = 0f
    while (d <= len) {
        pm.getPosTan(d, pos, null)
        val r = hypot(pos[0] - f.cx, pos[1] - f.cy)
        if (r <= f.tip + 0.5f) inside = true else if (inside) return d
        d += 2f
    }
    return len
}
