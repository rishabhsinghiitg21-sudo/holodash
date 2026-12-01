package com.rishabh.holodash

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

// Real streets around the next turn (1 Dec 2026, his pick over richer schematics): the roads near you come from
// OpenStreetMap; the turn's junction is found by walking the road network forward from your position by the
// distance Google Maps reports; the route then leaves the junction by the road whose angle best matches Maps'
// instruction. Everything is drawn turned so your direction is up. Where any step fails, the HUD falls back
// to the schematic drawing (RoadShapes.kt).

/** A road network in local metres (x east, y north) around [lat0]/[lon0]. */
class RoadGraph(
    val lat0: Double, val lon0: Double,
    val xy: Map<Long, DoubleArray>,
    val ways: List<OsmWay>,
) {
    val adj: Map<Long, List<Long>>
    val ringNodes: Set<Long>
    init {
        val a = HashMap<Long, MutableSet<Long>>()
        val ring = HashSet<Long>()
        for (w in ways) {
            for (i in 0 until w.nodes.size - 1) {
                val p = w.nodes[i]; val q = w.nodes[i + 1]
                if (p == q || p !in xy || q !in xy) continue
                a.getOrPut(p) { mutableSetOf() }.add(q); a.getOrPut(q) { mutableSetOf() }.add(p)
            }
            if (w.roundabout) ring.addAll(w.nodes.toList())
        }
        adj = a.mapValues { it.value.toList() }
        ringNodes = ring
    }

    private val byNode: Map<Long, List<OsmWay>> by lazy {
        val m = HashMap<Long, MutableList<OsmWay>>()
        for (w in ways) for (n in w.nodes.toSet()) m.getOrPut(n) { mutableListOf() }.add(w)
        m
    }
    fun waysAt(n: Long): List<OsmWay> = byNode[n].orEmpty()

    /** Whether some way lets you drive straight from node [a] to its neighbour [b]. */
    fun canDrive(a: Long, b: Long): Boolean = waysAt(a).any { w ->
        w.nodes.indices.any { i ->
            w.nodes[i] == a && ((i + 1 < w.nodes.size && w.nodes[i + 1] == b && w.oneway >= 0) || (i > 0 && w.nodes[i - 1] == b && w.oneway <= 0))
        }
    }

    private val ky = 111_320.0
    private val kx = 111_320.0 * cos(Math.toRadians(lat0))
    fun local(lat: Double, lon: Double) = doubleArrayOf((lon - lon0) * kx, (lat - lat0) * ky)
    fun metresFromCentre(lat: Double, lon: Double) = local(lat, lon).let { hypot(it[0], it[1]) }
}

/** [minor]: driveways, parking aisles and the like (OSM highway=service), left out of the junction drawing. */
/** [oneway]: 1 = only in node order, -1 = only against it, 0 = both ways. */
class OsmWay(val id: Long, val nodes: LongArray, val roundabout: Boolean, val minor: Boolean = false, val oneway: Int = 0)

/**
 * A junction ready to draw, in metres with the junction at (0, 0) and your direction up (x right, y up).
 * [near] = within [RoadNetwork.NEAR] of the turn; [me] = where you are; [destination] = the route ends here (arrive).
 * The HUD (JunctionSymbol.kt) picks the scale, so the drawing can zoom in as the turn comes closer.
 */
class RealJunction(
    val route: List<DoubleArray>,
    val arms: List<List<DoubleArray>>,
    val me: DoubleArray,
    val near: Boolean,
    val destination: Boolean = false,
    /** A roundabout: the first [ringCount] of [arms] are the ring itself, the rest are the roads off it. */
    val ringCount: Int = 0,
)

object RoadNetwork {
    /** Closer than this to the turn, the HUD shows the junction; further out, only the road ahead (his ask, 1 Dec 2026). */
    const val NEAR = 250.0
    /** How much of each road at the junction is drawn, in metres. */
    private const val ARM = 60.0
    /** The old artboard's units per metre; still the floor for a roundabout's zoom hint. */
    private const val SCALE = 1.25
    private const val FETCH_RADIUS = 600.0
    private const val REFETCH_AFTER = 300.0
    @Volatile var graph: RoadGraph? = null; private set
    @Volatile private var inFlight = false

    private val servers = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
    )
    @Volatile private var preferred = 0

    fun needsFetch(lat: Double, lon: Double): Boolean {
        if (inFlight) return false
        val g = graph ?: return true
        return g.metresFromCentre(lat, lon) > REFETCH_AFTER
    }

    /** Loads the streets around a point; returns true when a new network arrived. */
    suspend fun fetch(lat: Double, lon: Double): Boolean = withContext(Dispatchers.IO) {
        if (inFlight) return@withContext false
        inFlight = true
        try {
            val q = "[out:json][timeout:25];way(around:${FETCH_RADIUS.toInt()},$lat,$lon)[\"highway\"~\"^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|service|road|motorway_link|trunk_link|primary_link|secondary_link|tertiary_link)$\"];out body geom;"
            val enc = URLEncoder.encode(q, "UTF-8")
            for (i in servers.indices) {
                val idx = (preferred + i) % servers.size
                val body = get(servers[idx], enc) ?: continue
                val g = parse(body, lat, lon) ?: continue
                preferred = idx
                graph = g
                return@withContext true
            }
            false
        } finally {
            inFlight = false
        }
    }

    private fun get(server: String, enc: String): String? = try {
        val c = (URL("$server?data=$enc").openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000; readTimeout = 30000
            setRequestProperty("User-Agent", "HoloDash/1.0 (personal project)")
        }
        try { if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null } finally { c.disconnect() }
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) android.util.Log.d("HoloDashRoads", "$server failed: $e")
        null
    }

    fun parse(body: String, lat0: Double, lon0: Double): RoadGraph? {
        val els = JSONObject(body).optJSONArray("elements") ?: return null
        val ky = 111_320.0; val kx = 111_320.0 * cos(Math.toRadians(lat0))
        val xy = HashMap<Long, DoubleArray>()
        val ways = ArrayList<OsmWay>()
        for (i in 0 until els.length()) {
            val e = els.optJSONObject(i) ?: continue
            val nodes = e.optJSONArray("nodes") ?: continue
            val geom = e.optJSONArray("geometry") ?: continue
            if (nodes.length() != geom.length() || nodes.length() < 2) continue
            val ids = LongArray(nodes.length())
            for (j in 0 until nodes.length()) {
                ids[j] = nodes.getLong(j)
                val p = geom.optJSONObject(j) ?: continue
                xy[ids[j]] = doubleArrayOf((p.getDouble("lon") - lon0) * kx, (p.getDouble("lat") - lat0) * ky)
            }
            val tags = e.optJSONObject("tags")
            // Roads you can drive only: a footpath meeting a roundabout must never count as one of its exits.
            if (tags != null && tags.optString("highway", "") !in DRIVABLE) continue
            val ring = tags?.optString("junction", "") in setOf("roundabout", "circular")
            val ow = when (tags?.optString("oneway", "")) { "yes", "true", "1" -> 1; "-1", "reverse" -> -1; else -> if (ring) 1 else 0 }
            ways += OsmWay(e.optLong("id"), ids, ring, tags?.optString("highway", "") == "service", ow)
        }
        return if (ways.isEmpty()) null else RoadGraph(lat0, lon0, xy, ways)
    }

    /** The OSM highway types fetched (see the query in [fetch]); anything else (footways, paths, steps) is ignored. */
    private val DRIVABLE = setOf("motorway", "trunk", "primary", "secondary", "tertiary", "unclassified", "residential", "living_street",
        "service", "road", "motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link")

    // ---------- finding the turn ----------

    private fun bearingOf(a: DoubleArray, b: DoubleArray): Double = Math.toDegrees(atan2(b[0] - a[0], b[1] - a[1]))   // 0 = north, clockwise
    private fun norm(d: Double): Double { var x = d % 360; if (x > 180) x -= 360; if (x < -180) x += 360; return x }
    private fun dist(a: DoubleArray, b: DoubleArray) = hypot(b[0] - a[0], b[1] - a[1])

    /** How far right (+) or left (-) of straight ahead each move leaves the junction. */
    private fun targetAngle(dir: Dir): Double? = when (dir) {
        Dir.RIGHT -> 90.0; Dir.LEFT -> -90.0
        Dir.SLIGHT_RIGHT -> 40.0; Dir.SLIGHT_LEFT -> -40.0
        Dir.FORK_RIGHT -> 20.0; Dir.FORK_LEFT -> -20.0
        Dir.EXIT_RIGHT -> 30.0; Dir.EXIT_LEFT -> -30.0
        Dir.STRAIGHT, Dir.MERGE -> 0.0
        Dir.UTURN -> 180.0
        Dir.ARRIVE, Dir.ROUNDABOUT -> null
    }

    /**
     * Builds the drawing for the next turn, or null to fall back to the schematic.
     * [heading] is your direction of travel (degrees from north); [distance] Maps' metres to the turn (NaN = none).
     */
    fun junction(g: RoadGraph, lat: Double, lon: Double, heading: Double, dir: Dir, distance: Double, exit: Int?): RealJunction? {
        val f = find(g, lat, lon, heading, dir, distance, exit) ?: return null
        return draw(f, g.local(lat, lon))
    }

    /** The route to draw, in local metres: [centre] is the junction (or you, with no turn), [upBearing] points up. */
    class Found(
        val route: List<DoubleArray>, val centre: DoubleArray, val upBearing: Double, val destination: DoubleArray?, val centreBelow: Boolean,
        /** The junction's own roads (empty far from the turn). */
        val arms: List<List<DoubleArray>> = emptyList(),
        /** Artboard units per metre. */
        val scale: Double = SCALE,
        /** A roundabout: how many of [arms] (at the start) are the ring. */
        val ringCount: Int = 0,
    ) { val near get() = !centreBelow }

    internal fun find(g: RoadGraph, lat: Double, lon: Double, heading: Double, dir: Dir, distance: Double, exit: Int?): Found? {
        val me = g.local(lat, lon)
        // 1. Snap to the nearest road segment and pick the end that lies ahead.
        var best = Double.MAX_VALUE; var snap: DoubleArray? = null; var ahead = -1L; var behind = -1L
        for (w in g.ways) for (i in 0 until w.nodes.size - 1) {
            val a = g.xy[w.nodes[i]] ?: continue; val b = g.xy[w.nodes[i + 1]] ?: continue
            val dx = b[0] - a[0]; val dy = b[1] - a[1]; val l2 = dx * dx + dy * dy
            val t = if (l2 == 0.0) 0.0 else (((me[0] - a[0]) * dx + (me[1] - a[1]) * dy) / l2).coerceIn(0.0, 1.0)
            val p = doubleArrayOf(a[0] + t * dx, a[1] + t * dy)
            // Prefer the road that runs the way you're heading: a crossing street a few metres nearer mustn't win.
            val along = abs(norm(bearingOf(a, b) - heading)).let { minOf(it, 180 - it) }
            val d = dist(p, me) + along * 0.4
            if (d < best) {
                best = d; snap = p
                val fwd = abs(norm(bearingOf(a, b) - heading)) < 90
                ahead = if (fwd) w.nodes[i + 1] else w.nodes[i]; behind = if (fwd) w.nodes[i] else w.nodes[i + 1]
            }
        }
        if (snap == null || best > 40 + 36) return null
        if (dist(snap, me) > 40) return null

        // 2. Walk forward along the road you're on: the same OSM way where it goes on, else straight on through the
        //    crossing (within 45°). Maps' "in 80 m turn right" means "stay on this road, then turn", so side streets
        //    are never searched (that drew junctions round a corner and turned the whole drawing, 1 Dec 2026).
        val limit = if (distance.isNaN()) 260.0 else distance + 160
        val walk = mutableListOf(snap); val walkIds = mutableListOf(-1L); val walkCost = mutableListOf(0.0)
        run {
            var cur = ahead; var back = behind; var c = dist(snap, g.xy[ahead]!!)
            val seen = HashSet<Long>()
            while (c <= limit && seen.add(cur)) {
                walk += g.xy[cur]!!; walkIds += cur; walkCost += c
                val next = continuation(g, cur, back) ?: break
                c += dist(g.xy[cur]!!, g.xy[next]!!); back = cur; cur = next
            }
        }

        // No distance from Maps ("Head toward …"), or the turn is still far: just the road ahead, as one line,
        // centred a little in front of you. Nothing else is drawn.
        if (distance.isNaN() || distance > NEAR) {
            val path = straightest(g, ahead, behind, 200.0, listOf(snap, g.xy[ahead]!!).toMutableList(), maxBend = 45.0)
            return Found(path, path[0], heading, null, centreBelow = true)
        }

        // 3. The junction: a crossing on that walk at about Maps' distance that has a road leaving on Maps' side
        //    (or the roundabout you drive into, or any point for the destination).
        val tol = maxOf(35.0, distance * 0.25)
        val isRing = dir == Dir.ROUNDABOUT
        val target0 = targetAngle(dir)
        var jIdx = -1; var jScore = Double.MAX_VALUE
        for (k in 1 until walk.size) {
            val n = walkIds[k]; val off = abs(walkCost[k] - distance)
            if (off > tol) continue
            val score = when {
                isRing -> if (n in g.ringNodes) off else continue
                dir == Dir.ARRIVE -> off
                else -> {
                    if ((g.adj[n]?.size ?: 0) < 3) continue
                    val inB = bearingOf(walk[k - 1], walk[k])
                    val err = g.adj[n].orEmpty().filter { it != walkIds[k - 1] || dir == Dir.UTURN }
                        .minOfOrNull { abs(norm(norm(bearingOf(g.xy[n]!!, g.xy[it]!!) - inB) - (target0 ?: 0.0))) } ?: continue
                    if (err > 55) continue
                    off + err * 0.3
                }
            }
            if (score < jScore) { jScore = score; jIdx = k }
            if (isRing && n in g.ringNodes) break   // the first ring node is where you enter
        }
        if (jIdx < 1) return null
        val j = walkIds[jIdx]
        val approach = walk.subList(0, jIdx + 1).toList()
        // The way you're driving towards the junction: over the last 30 m, not the final few metres, which can curve
        // hard where a lane bends into a roundabout (turning the whole drawing; Neelakantan Circle, 1 Dec 2026).
        val inBearing = run {
            var k = approach.size - 2; var run = 0.0
            while (k > 0 && run < 30) { run += dist(approach[k], approach[k + 1]); k-- }
            bearingOf(approach[k], approach.last())
        }
        val prev = mapOf(j to walkIds[jIdx - 1])

        // 4. Leave the junction.
        val exitPath: List<DoubleArray> = when {
            dir == Dir.ARRIVE -> emptyList()
            isRing -> ringExit(g, j, prev[j], exit ?: 1) ?: return null
            else -> {
                val target = targetAngle(dir) ?: 0.0
                val from = walkIds[jIdx - 1]
                val options = g.adj[j].orEmpty().filter { it != from || dir == Dir.UTURN }
                fun rel(n: Long) = norm(bearingOf(g.xy[j]!!, g.xy[n]!!) - inBearing)
                // Keep left/right and exits: the leftmost or rightmost road going forward, whatever its angle (a Y fork
                // can split at 0° and 60°). Turns aim for their angle, since a crossroads also has a road straight on.
                val forward = options.filter { abs(rel(it)) <= 100 }
                val pick = when (dir) {
                    Dir.FORK_LEFT, Dir.EXIT_LEFT -> forward.minByOrNull(::rel)
                    Dir.FORK_RIGHT, Dir.EXIT_RIGHT -> forward.maxByOrNull(::rel)
                    else -> null
                } ?: options.minByOrNull { abs(norm(rel(it) - target)) } ?: return null
                straightest(g, pick, j, 130.0, mutableListOf(g.xy[j]!!, g.xy[pick]!!))
            }
        }
        val route = approach + exitPath.drop(1)
        if (isRing) {
            // A roundabout is drawn round its own centre and scaled so the ring is about 140 units across:
            // a small Bengaluru circle (20 m) would otherwise be narrower than the route ribbon.
            val ring = ringWays(g, j).flatMap { w -> w.nodes.toList().mapNotNull { g.xy[it] } }
            val c = doubleArrayOf(ring.sumOf { it[0] } / ring.size, ring.sumOf { it[1] } / ring.size)
            val r = ring.sumOf { dist(it, c) } / ring.size
            val sc = (70.0 / r.coerceAtLeast(1.0)).coerceIn(SCALE, 6.0)
            return Found(route, c, inBearing, null, centreBelow = false, arms = arms(g, j, true, ARM.coerceAtMost(130.0 / sc * 1.4)), scale = sc, ringCount = ringWays(g, j).size)
        }
        return Found(route, g.xy[j]!!, inBearing, if (dir == Dir.ARRIVE) g.xy[j] else null, centreBelow = false, arms = arms(g, j, false))
    }

    /** Every OSM way of the roundabout through [j] (a ring is often split into several ways). */
    private fun ringWays(g: RoadGraph, j: Long): List<OsmWay> {
        val found = LinkedHashSet<OsmWay>(); val nodes = HashSet<Long>(listOf(j)); var grew = true
        while (grew) {
            grew = false
            for (w in g.ways) if (w.roundabout && w !in found && w.nodes.any { it in nodes }) { found += w; nodes += w.nodes.toList(); grew = true }
        }
        return found.toList()
    }

    /**
     * Only the roads that meet at junction [j], each followed for [ARM] metres: enough to see which one is yours
     * (the other branch of a fork, the other exits of a roundabout). For a roundabout, the ring and every road off it.
     */
    private fun arms(g: RoadGraph, j: Long, isRing: Boolean, length: Double = ARM): List<List<DoubleArray>> {
        fun major(a: Long, b: Long) = g.waysAt(a).any { w -> !w.minor && w.nodes.indices.any { i ->
            w.nodes[i] == a && ((i > 0 && w.nodes[i - 1] == b) || (i + 1 < w.nodes.size && w.nodes[i + 1] == b)) } }
        fun stub(from: Long, first: Long) = straightest(g, first, from, length, mutableListOf(g.xy[from]!!, g.xy[first]!!), maxBend = 60.0)
        if (!isRing) return g.adj[j].orEmpty().filter { major(j, it) }.map { stub(j, it) }
        val ring = ringWays(g, j)
        val out: MutableList<List<DoubleArray>> = ring.map { w -> w.nodes.toList().mapNotNull { g.xy[it] } }.toMutableList()
        val ringIds = ring.flatMap { it.nodes.toList() }.toSet()
        for (n in ringIds) for (m in g.adj[n].orEmpty()) if (m !in g.ringNodes && major(n, m)) out += stub(n, m)
        return out
    }

    /** Where the road goes on after [cur] when arriving from [back]: the same way if it continues, else straight on. */
    private fun continuation(g: RoadGraph, cur: Long, back: Long): Long? {
        val inB = bearingOf(g.xy[back]!!, g.xy[cur]!!)
        for (w in g.waysAt(cur)) {
            val i = w.nodes.indexOf(cur)
            val nxt = when {
                i > 0 && w.nodes[i - 1] == back && i + 1 < w.nodes.size -> w.nodes[i + 1]
                i + 1 < w.nodes.size && w.nodes[i + 1] == back && i > 0 -> w.nodes[i - 1]
                else -> null
            } ?: continue
            if (nxt in g.xy && abs(norm(bearingOf(g.xy[cur]!!, g.xy[nxt]!!) - inB)) <= 100) return nxt
        }
        return g.adj[cur].orEmpty().filter { it != back }
            .minByOrNull { abs(norm(bearingOf(g.xy[cur]!!, g.xy[it]!!) - inB)) }
            ?.takeIf { abs(norm(bearingOf(g.xy[cur]!!, g.xy[it]!!) - inB)) <= 45 }
    }

    /** Follows the road from [from] (arrived via [via]) as straight as possible for [length] metres. */
    private fun straightest(g: RoadGraph, from: Long, via: Long, length: Double, pts: MutableList<DoubleArray>, maxBend: Double = 60.0): List<DoubleArray> {
        var cur = from; var back = via; var run = dist(pts[0], pts.last()); var turned = 0.0
        while (run < length) {
            val inB = bearingOf(g.xy[back]!!, g.xy[cur]!!)
            val next = g.adj[cur].orEmpty().filter { it != back }.minByOrNull { abs(norm(bearingOf(g.xy[cur]!!, g.xy[it]!!) - inB)) } ?: break
            val bend = abs(norm(bearingOf(g.xy[cur]!!, g.xy[next]!!) - inB))
            if (bend > maxBend || turned + bend > 120) break   // the road ends in a turn, or would curl back: stop there
            turned += bend
            run += dist(g.xy[cur]!!, g.xy[next]!!); pts.add(g.xy[next]!!); back = cur; cur = next
        }
        return pts
    }

    /** Round a roundabout in its drawing (traffic) direction to the [n]th exit, then out along that road. */
    private fun ringExit(g: RoadGraph, entry: Long, from: Long?, n: Int): List<DoubleArray>? {
        val pts = mutableListOf(g.xy[entry]!!)
        var cur = entry; var exits = 0; var guard = 0
        while (guard++ < 400) {
            val ring = g.ways.firstOrNull { w -> w.roundabout && w.nodes.indexOf(cur).let { it >= 0 && (it < w.nodes.size - 1 || w.nodes.first() == w.nodes.last()) } } ?: return null
            val i = ring.nodes.indexOf(cur)
            val next = if (i < ring.nodes.size - 1) ring.nodes[i + 1] else ring.nodes[1]
            pts.add(g.xy[next] ?: return null)
            // Only roads you can drive out on count as exits (Maps counts them that way): not one-way streets coming in.
            val outs = g.adj[next].orEmpty().filter { it !in g.ringNodes && it != from && g.canDrive(next, it) }
            if (outs.isNotEmpty()) {
                exits++
                if (exits >= n) {
                    val out = outs.first()
                    return straightest(g, out, next, 130.0, (pts + listOf(g.xy[out]!!)).toMutableList())
                }
            }
            cur = next
            if (cur == entry) return null
        }
        return null
    }

    // ---------- handing over ----------

    /** Turns [f] so your direction is up, with the junction at the origin, still in metres. */
    private fun draw(f: Found, me: DoubleArray): RealJunction {
        val th = Math.toRadians(f.upBearing)
        fun r(p: DoubleArray): DoubleArray {
            val dx = p[0] - f.centre[0]; val dy = p[1] - f.centre[1]
            return doubleArrayOf(dx * cos(th) - dy * sin(th), dx * sin(th) + dy * cos(th))
        }
        return RealJunction(f.route.map(::r), f.arms.map { a -> a.map(::r) }, r(me), f.near, f.destination != null, f.ringCount)
    }

    @Suppress("unused") private fun len(a: DoubleArray) = sqrt(a[0] * a[0] + a[1] * a[1])
}
