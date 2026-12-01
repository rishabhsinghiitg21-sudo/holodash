package com.rishabh.holodash

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.Color

// Junction schematics, the fallback while real streets aren't loaded: drawn round (360, 250) and scaled into the
// Cluster symbol by JunctionSymbol.kt. Built from the junction type Google Maps reports, not the real street layout.
// The approach always comes up from the bottom at x = 360.

class Junction(
    /** Every road at the junction, drawn as single faint lines. */
    val roads: List<Path>,
    /** Your route, drawn as the hairline ribbon over the roads. */
    val route: Path,
    /** Roundabout ring: centre x, centre y, radius. */
    val ring: FloatArray? = null,
    /** A destination mark at the route's end (arrive). */
    val destination: FloatArray? = null,
)

private const val CX = 360f
private fun line(ax: Float, ay: Float, bx: Float, by: Float) = Path().apply { moveTo(ax, ay); lineTo(bx, by) }
private val MIRROR = Matrix().apply { setScale(-1f, 1f); postTranslate(2 * CX, 0f) }
private fun Path.mirrored() = Path(this).apply { transform(MIRROR) }
private fun Junction.mirrored() = Junction(roads.map { it.mirrored() }, route.mirrored(), ring, destination?.let { floatArrayOf(2 * CX - it[0], it[1]) })

private val crossroads = listOf(line(CX, 480f, CX, 250f), line(CX, 250f, CX, 40f), line(CX, 250f, 100f, 250f), line(CX, 250f, 620f, 250f))

/** Far from the turn: the road ahead and nothing else. */
fun roadAhead(): Junction = Junction(emptyList(), line(CX, 446f, CX, 74f))

fun junction(dir: Dir, exit: Int? = null): Junction = when (dir) {
    Dir.RIGHT -> Junction(crossroads, Path().apply { moveTo(CX, 446f); lineTo(CX, 302f); quadTo(CX, 250f, 412f, 250f); lineTo(590f, 250f) })
    Dir.LEFT -> junction(Dir.RIGHT).mirrored()
    Dir.STRAIGHT -> Junction(crossroads, line(CX, 446f, CX, 74f))

    Dir.SLIGHT_RIGHT -> {
        val branch = Path().apply { moveTo(CX, 262f); cubicTo(CX, 214f, 398f, 186f, 470f, 40f) }
        Junction(
            listOf(line(CX, 480f, CX, 262f), line(CX, 262f, CX, 40f), branch),
            Path().apply { moveTo(CX, 446f); lineTo(CX, 262f); cubicTo(CX, 214f, 398f, 186f, 456f, 72f) },
        )
    }
    Dir.SLIGHT_LEFT -> junction(Dir.SLIGHT_RIGHT).mirrored()

    Dir.FORK_LEFT -> Junction(
        listOf(
            line(CX, 480f, CX, 262f),
            Path().apply { moveTo(CX, 262f); cubicTo(CX, 200f, 300f, 170f, 250f, 40f) },
            Path().apply { moveTo(CX, 262f); cubicTo(CX, 200f, 420f, 170f, 470f, 40f) },
        ),
        Path().apply { moveTo(CX, 446f); lineTo(CX, 262f); cubicTo(CX, 200f, 300f, 170f, 263f, 74f) },
    )
    Dir.FORK_RIGHT -> junction(Dir.FORK_LEFT).mirrored()

    Dir.EXIT_RIGHT -> {
        // The ramp ends low (y >= 186) so its mirror, exit left, stays clear of the speed block (x 40 to 200, y 50 to 150).
        val ramp = Path().apply { moveTo(CX, 330f); cubicTo(CX, 280f, 398f, 254f, 480f, 228f); lineTo(620f, 186f) }
        Junction(
            listOf(line(CX, 480f, CX, 40f), ramp),
            Path().apply { moveTo(CX, 446f); lineTo(CX, 330f); cubicTo(CX, 280f, 398f, 254f, 480f, 228f); lineTo(590f, 195f) },
        )
    }
    Dir.EXIT_LEFT -> junction(Dir.EXIT_RIGHT).mirrored()

    Dir.MERGE -> {
        // A slip road from the lower left joins the main road.
        val main = line(410f, 480f, 410f, 40f)
        val slip = Path().apply { moveTo(250f, 480f); cubicTo(258f, 380f, 330f, 316f, 410f, 250f) }
        Junction(
            listOf(main, slip),
            Path().apply { moveTo(254f, 446f); cubicTo(262f, 372f, 332f, 312f, 410f, 250f); lineTo(410f, 74f) },
        )
    }

    // India drives on the left: you go up the left half and come back down the right half.
    Dir.UTURN -> Junction(
        listOf(line(365f, 480f, 365f, 60f)),
        Path().apply { moveTo(335f, 446f); lineTo(335f, 170f); arcTo(RectF(335f, 140f, 395f, 200f), 180f, 180f, false); lineTo(395f, 360f) },
    )

    Dir.ROUNDABOUT -> {
        val cy = 215f; val r = 58f
        val n = (exit ?: 2).coerceIn(1, 4)
        // Clockwise round the ring (left-hand traffic), from the south entry: 1st exit west, 2nd north, 3rd east.
        val route = Path().apply {
            moveTo(CX, 446f); lineTo(CX, cy + r)
            arcTo(RectF(CX - r, cy - r, CX + r, cy + r), 90f, 90f * n, false)
            when (n) {
                1 -> lineTo(130f, cy)
                2 -> lineTo(CX, 74f)
                3 -> lineTo(590f, cy)
                else -> {}
            }
        }
        Junction(
            listOf(line(CX, 480f, CX, cy + r), line(CX - r, cy, 100f, cy), line(CX, cy - r, CX, 40f), line(CX + r, cy, 620f, cy)),
            route,
            ring = floatArrayOf(CX, cy, r),
        )
    }

    Dir.ARRIVE -> Junction(listOf(line(CX, 480f, CX, 40f)), line(CX, 446f, CX, 152f), destination = floatArrayOf(CX, 136f))
}

/** Colour helper for the state block outline when there's no limit data. */
val noLimitOutline: Color get() = Factory.ink.copy(alpha = 0.6f)

