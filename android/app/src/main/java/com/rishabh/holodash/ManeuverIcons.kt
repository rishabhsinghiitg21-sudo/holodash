package com.rishabh.holodash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.util.Log

/**
 * Reads the turn from the arrow picture in Google Maps' notification.
 *
 * Maps' notification text is only the road name ("12th Main Rd"); the kind of turn is drawn in the large icon. Maps ships
 * its arrows as named drawables (`maneuver_turn_normal_left`, `maneuver_fork_right`, …), so on first use this loads them
 * from the installed Maps, draws each as a small mask, and later picks the one closest to the notification's arrow.
 * Nothing of Maps' is bundled with HoloDash. When Maps isn't installed, the names change, or nothing matches well,
 * [classify] returns null and the word parser decides.
 */
object ManeuverIcons {
    data class Read(val dir: Dir, val exit: Int?, val name: String, val score: Double)

    private const val N = 32
    private const val MIN_SCORE = 0.72

    /** Maps' drawable name → our junction type, and a roundabout exit (left-hand traffic: left 1st, ahead 2nd, right 3rd). */
    internal val names: List<Triple<String, Dir, Int?>> = buildList {
        add(Triple("maneuver_straight", Dir.STRAIGHT, null))
        add(Triple("maneuver_depart", Dir.STRAIGHT, null))
        add(Triple("maneuver_name_change", Dir.STRAIGHT, null))
        for (s in listOf("", "_left", "_right", "_straight")) add(Triple("maneuver_destination$s", Dir.ARRIVE, null))
        for ((side, l) in listOf("left" to true, "right" to false)) {
            fun lr(a: Dir, b: Dir) = if (l) a else b
            add(Triple("maneuver_turn_normal_$side", lr(Dir.LEFT, Dir.RIGHT), null))
            add(Triple("maneuver_turn_sharp_$side", lr(Dir.LEFT, Dir.RIGHT), null))
            add(Triple("maneuver_turn_slight_$side", lr(Dir.SLIGHT_LEFT, Dir.SLIGHT_RIGHT), null))
            add(Triple("maneuver_u_turn_$side", Dir.UTURN, null))
            add(Triple("maneuver_keep_$side", lr(Dir.FORK_LEFT, Dir.FORK_RIGHT), null))
            add(Triple("maneuver_fork_$side", lr(Dir.FORK_LEFT, Dir.FORK_RIGHT), null))
            add(Triple("maneuver_merge_$side", Dir.MERGE, null))
            for (ramp in listOf("off_ramp", "on_ramp")) {
                for (k in listOf("keep", "normal", "slight", "sharp")) add(Triple("maneuver_${ramp}_${k}_$side", lr(Dir.EXIT_LEFT, Dir.EXIT_RIGHT), null))
                add(Triple("maneuver_${ramp}_u_turn_$side", Dir.UTURN, null))
            }
        }
        add(Triple("maneuver_merge", Dir.MERGE, null))
        for (rot in listOf("cw", "ccw")) {
            val ex = listOf("slight_left" to 1, "normal_left" to 1, "sharp_left" to 1, "straight" to 2,
                "slight_right" to 3, "normal_right" to 3, "sharp_right" to 3, "u_turn" to 4)
            for ((k, n) in ex) add(Triple("maneuver_roundabout_enter_and_exit_${rot}_$k", Dir.ROUNDABOUT, n))
            add(Triple("maneuver_roundabout_enter_and_exit_$rot", Dir.ROUNDABOUT, null))
            add(Triple("maneuver_roundabout_enter_$rot", Dir.ROUNDABOUT, null))
            add(Triple("maneuver_roundabout_exit_$rot", Dir.ROUNDABOUT, null))
        }
    }

    private class Template(val name: String, val dir: Dir, val exit: Int?, val mask: BooleanArray)

    @Volatile private var templates: List<Template>? = null

    private fun load(context: Context): List<Template> {
        templates?.let { return it }
        val t = try {
            val maps = context.createPackageContext(NavBus.MAPS, 0)
            val res = maps.resources
            names.mapNotNull { (name, dir, exit) ->
                val id = res.getIdentifier(name, "drawable", NavBus.MAPS)
                if (id == 0) return@mapNotNull null
                val d = try { maps.getDrawable(id) } catch (_: Exception) { null } ?: return@mapNotNull null
                mask(render(d, 128))?.let { Template(name, dir, exit, it) }
            }
        } catch (_: Exception) { emptyList() }
        if (BuildConfig.DEBUG) Log.d(MapsListener.TAG, "icon templates: ${t.size} of ${names.size}")
        templates = t
        return t
    }

    /** Debug only: Maps' arrows as HoloDash sees them, to check the matching. */
    fun renderTemplates(context: Context): List<Pair<String, Bitmap>> = try {
        val maps = context.createPackageContext(NavBus.MAPS, 0)
        names.mapNotNull { (name, _, _) ->
            val id = maps.resources.getIdentifier(name, "drawable", NavBus.MAPS)
            if (id == 0) null else name to render(maps.getDrawable(id)!!, 128)
        }
    } catch (_: Exception) { emptyList() }

    fun classify(context: Context, icon: Icon?): Read? {
        icon ?: return null
        val d = try { icon.loadDrawable(context) } catch (_: Exception) { null } ?: return null
        val m = mask(render(d, 0)) ?: return null
        var best: Template? = null; var bestScore = 0.0
        for (t in load(context)) {
            val s = score(m, t.mask)
            if (s > bestScore) { best = t; bestScore = s }
        }
        if (BuildConfig.DEBUG) Log.d(MapsListener.TAG, "icon match ${best?.name} ${"%.2f".format(bestScore)}")
        val b = best ?: return null
        return if (bestScore >= MIN_SCORE) Read(b.dir, b.exit, b.name, bestScore) else null
    }

    /** Draws [d] at its own size (or [size] when it has none, as vectors scaled up for detail). */
    private fun render(d: Drawable, size: Int): Bitmap {
        val w = (if (size > 0) size else d.intrinsicWidth).coerceIn(16, 512)
        val h = (if (size > 0) size else d.intrinsicHeight).coerceIn(16, 512)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, w, h); d.draw(Canvas(bmp))
        return bmp
    }

    /** The opaque part of [bmp], cropped to its bounds, centred in a square and scaled to N × N. */
    private fun mask(bmp: Bitmap): BooleanArray? {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
        val on = BooleanArray(w * h) { (px[it] ushr 24) > 128 }
        return Masks.normalise(on, w, h, N)
    }

    private fun score(a: BooleanArray, b: BooleanArray) = Masks.iou(a, b)
}

/** Plain mask maths, kept apart from Android so it can be unit-tested. */
object Masks {
    fun normalise(on: BooleanArray, w: Int, h: Int, n: Int): BooleanArray? {
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) for (x in 0 until w) if (on[y * w + x]) {
            if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
        }
        if (x1 < 0) return null
        val side = maxOf(x1 - x0 + 1, y1 - y0 + 1).toDouble()
        val cx = (x0 + x1 + 1) / 2.0; val cy = (y0 + y1 + 1) / 2.0
        val out = BooleanArray(n * n)
        // Each output cell is on when most of the source pixels under it are on (area sampling, 3 × 3 per cell).
        for (j in 0 until n) for (i in 0 until n) {
            var hits = 0
            for (sy in 0 until 3) for (sx in 0 until 3) {
                val x = (cx - side / 2 + (i + (sx + 0.5) / 3) * side / n).toInt()
                val y = (cy - side / 2 + (j + (sy + 0.5) / 3) * side / n).toInt()
                if (x in 0 until w && y in 0 until h && on[y * w + x]) hits++
            }
            out[j * n + i] = hits >= 4
        }
        return out
    }

    fun iou(a: BooleanArray, b: BooleanArray): Double {
        var both = 0; var either = 0
        for (i in a.indices) { if (a[i] && b[i]) both++; if (a[i] || b[i]) either++ }
        return if (either == 0) 0.0 else both.toDouble() / either
    }
}
