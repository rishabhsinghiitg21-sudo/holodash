package com.rishabh.holodash

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Replays the emulator drive of 1 Dec 2026 in Indiranagar against real OpenStreetMap streets
 * (fixture: Overpass, 600 m around 12.97285, 77.64694; © OpenStreetMap contributors, ODbL).
 */
class RoadNetworkTest {
    private val g = RoadNetwork.parse(javaClass.getResource("/osm-indiranagar.json")!!.readText(), 12.97285, 77.64694)!!

    private fun bearing(a: DoubleArray, b: DoubleArray) = Math.toDegrees(atan2(b[0] - a[0], b[1] - a[1]))
    private fun norm(d: Double): Double { var x = d % 360; if (x > 180) x -= 360; if (x < -180) x += 360; return x }

    // The drive's route (lon, lat), to place the car on the real road before each turn.
    private val route: List<DoubleArray> = org.json.JSONObject(javaClass.getResource("/route-indiranagar.json")!!.readText())
        .getJSONArray("coordinates").let { a -> (0 until a.length()).map { val p = a.getJSONArray(it); doubleArrayOf(p.getDouble(0), p.getDouble(1)) } }

    /** Walks back along the route [back] metres from the route point nearest ([lat], [lon]): position and heading there. */
    private fun before(lat: Double, lon: Double, back: Double): Triple<Double, Double, Double> {
        val kx = 111_320.0 * cos(Math.toRadians(lat))
        fun m(a: DoubleArray, b: DoubleArray) = hypot((b[0] - a[0]) * kx, (b[1] - a[1]) * 111_320.0)
        var i = route.indices.minByOrNull { m(route[it], doubleArrayOf(lon, lat)) }!!
        var left = back
        while (i > 0) {
            val d = m(route[i - 1], route[i])
            val h = Math.toDegrees(atan2((route[i][0] - route[i - 1][0]) * kx, (route[i][1] - route[i - 1][1]) * 111_320.0))
            if (d >= left) { val t = left / d; return Triple(route[i][1] + (route[i - 1][1] - route[i][1]) * t, route[i][0] + (route[i - 1][0] - route[i][0]) * t, h) }
            left -= d; i--
        }
        error("route too short")
    }

    private fun sideways(lat: Double, lon: Double, heading: Double, metres: Double): Pair<Double, Double> {
        val h = Math.toRadians(heading + 90)
        return (lat + metres * cos(h) / 111_320.0) to (lon + metres * kotlin.math.sin(h) / (111_320.0 * cos(Math.toRadians(lat))))
    }

    /** Checks the drawn junction is the real one and the route leaves it to the expected side. */
    /** [leg]: metres from the previous turn, so the car is always on the road leading to this one. */
    private fun check(jLat: Double, jLon: Double, dir: Dir, expectTurn: Double, label: String, leg: Double) {
        val bad = mutableListOf<String>()
        // Real conditions: Maps lags between updates (it says 80 to 120% of the truth near the turn, 90 to 110% from
        // 200 m out, where its 10 m steps are relatively finer), GPS sits a few metres to the side, the heading wobbles.
        // Known limit: 250 m out with Maps 20% high, a block grid has two right turns that fit equally; it picks the far one.
        for (back in listOf(250.0, 150.0, 100.0, 70.0, 50.0, 30.0, 15.0).filter { it < leg - 20 }) for (k in if (back >= 200) listOf(0.9, 1.0, 1.1) else listOf(0.8, 1.0, 1.2)) for (side in listOf(-6.0, 0.0, 6.0)) for (dh in listOf(-8.0, 8.0)) {
            val (lat0, lon0, heading) = before(jLat, jLon, back)
            val (lat, lon) = sideways(lat0, lon0, heading, side)
            val said = Math.round(back * k / 10.0) * 10.0
            val f = RoadNetwork.find(g, lat, lon, heading + dh, dir, said, null)
            if (f == null) { bad += "$label at $back m (Maps says $said, side $side, heading ${dh.toInt()}): no junction (schematic)"; continue }
            if (said > RoadNetwork.NEAR) {
                // Far from the turn: only the road ahead, as one line, pointing your way.
                if (f.near || f.arms.isNotEmpty()) bad += "$label at $back m (Maps says $said): far, but drew the junction"
                val bend = f.route.zipWithNext().maxOf { (a, b) -> kotlin.math.abs(norm(bearing(a, b) - heading)) }
                if (bend > 50) bad += "$label at $back m (Maps says $said): road ahead bends ${bend.toInt()}°"
                continue
            }
            // Close in: the junction, with only its own roads, each starting at it.
            if (f.arms.size !in 2..5 || f.arms.any { it.first()[0] != f.centre[0] || it.first()[1] != f.centre[1] })
                bad += "$label at $back m (Maps says $said): ${f.arms.size} roads drawn, not just the junction's"
            val real = g.local(jLat, jLon)
            val off = hypot(f.centre[0] - real[0], f.centre[1] - real[1])
            val i = f.route.indexOfFirst { it === f.centre || (it[0] == f.centre[0] && it[1] == f.centre[1]) }
            val out = f.route.getOrNull(i + 1)
            val turn = if (out == null) Double.NaN else norm(bearing(f.centre, out) - f.upBearing)
            val upVsHeading = norm(f.upBearing - heading)
            if (off > 20 || kotlin.math.abs(norm(turn - expectTurn)) > 50 || kotlin.math.abs(upVsHeading) > 40)
                bad += "$label at $back m (Maps says $said, side $side, heading ${dh.toInt()}): junction ${off.toInt()} m off, turn ${turn.toInt()}°, up ${upVsHeading.toInt()}° from heading"
        }
        assertTrue("${bad.size} wrong:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun rightOntoThippasandraMainRd() = check(12.973121, 77.646907, Dir.RIGHT, 90.0, "right onto Thippasandra", leg = 303.0)
    @Test fun rightOnto12thMainRd() = check(12.970376, 77.645557, Dir.RIGHT, 90.0, "right onto 12th Main Rd (end of road)", leg = 184.0)
    @Test fun leftOnto80FeetRd() = check(12.970444, 77.647435, Dir.LEFT, -90.0, "left onto 80 Feet Rd", leg = 204.0)

    @Test fun keepLeftAndKeepRightTakeDifferentBranches() {
        // A real Y fork whose branches leave at about 0° and 60°: the fixed ±20° aim picked the same branch for both.
        val stem = org.json.JSONObject(javaClass.getResource("/fork-stem.json")!!.readText()).getJSONArray("coordinates")
        val bad = mutableListOf<String>()
        for (back in listOf(80.0, 50.0, 25.0)) {
            // walk back along the stem (listed from far to the fork)
            val pts = (0 until stem.length()).map { stem.getJSONArray(it).let { p -> doubleArrayOf(p.getDouble(0), p.getDouble(1)) } }.reversed()
            val kx = 111_320.0 * cos(Math.toRadians(pts[0][1]))
            var left = back; var pos = pts[0]; var h = 0.0
            for (i in 1 until pts.size) {
                val a = pts[i - 1]; val b = pts[i]; val d = hypot((b[0] - a[0]) * kx, (b[1] - a[1]) * 111_320.0)
                h = Math.toDegrees(atan2((a[0] - b[0]) * kx, (a[1] - b[1]) * 111_320.0))
                if (d >= left) { val t = left / d; pos = doubleArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t); break }
                left -= d
            }
            fun exitTurn(dir: Dir): Double? {
                val f = RoadNetwork.find(g, pos[1], pos[0], h, dir, back, null) ?: return null
                val i = f.route.indexOfFirst { it[0] == f.centre[0] && it[1] == f.centre[1] }
                return f.route.getOrNull(i + 1)?.let { norm(bearing(f.centre, it) - f.upBearing) }
            }
            val l = exitTurn(Dir.FORK_LEFT); val r = exitTurn(Dir.FORK_RIGHT)
            if (l == null || r == null || l >= r - 15) bad += "at $back m: keep left leaves at $l°, keep right at $r°"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun roundaboutExitsCountOnlyRoadsOut() {
        // Neelakantan Circle (Bengaluru), entered on the one-way lane of Gangadhar Chetty Road from the south-east. Traffic
        // goes clockwise: the 1st exit is Gangadhar Chetty Road west, the 2nd Annaswamy Mudaliar Road north-west, the 3rd
        // the U-turn back out on Gangadhar Chetty Road's other lane, east. One-way roads leading in are not exits, and the
        // footpath that meets the ring just after the entry is not an exit (the saved data has it; the app never fetches it).
        val n = RoadNetwork.parse(javaClass.getResource("/osm-neelakantan.json")!!.readText(), 12.9810194, 77.6157211)!!
        val c = org.json.JSONObject(javaClass.getResource("/neelakantan-in.json")!!.readText()).getJSONArray("coordinates")
        val pts = (0 until c.length()).map { c.getJSONArray(it).let { p -> n.local(p.getDouble(1), p.getDouble(0)) } }.reversed()
        val bad = mutableListOf<String>()
        // Every few metres along the lane, with Maps' distance off by up to 20% (it lags between updates).
        for (back in listOf(100.0, 80.0, 60.0, 45.0, 30.0, 20.0)) for (k in listOf(0.8, 1.0, 1.2)) {
            var left = back; var me = pts[0]; var h = 0.0
            for (i in 1 until pts.size) {
                val a = pts[i - 1]; val b = pts[i]; val d = hypot(b[0] - a[0], b[1] - a[1])
                h = Math.toDegrees(atan2(a[0] - b[0], a[1] - b[1]))
                if (d >= left) { val t = left / d; me = doubleArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t); break }
                left -= d
            }
            val lat = 12.9810194 + me[1] / 111_320.0; val lon = 77.6157211 + me[0] / (111_320.0 * cos(Math.toRadians(12.9810194)))
            for ((exit, want) in listOf(1 to 260.0, 2 to 340.0, 3 to 115.0)) {
                val said = Math.round(back * k / 10.0) * 10.0
                val f = RoadNetwork.find(n, lat, lon, (h + 360) % 360, Dir.ROUNDABOUT, said, exit)
                if (f == null) { bad += "at $back m (Maps says $said), exit $exit: no junction"; continue }
                val out = bearing(f.route[f.route.size - 2], f.route.last())
                if (kotlin.math.abs(norm(out - want)) > 45) bad += "at $back m (Maps says $said), exit $exit leaves at ${out.toInt()}°, expected ${want.toInt()}°"
                if (f.scale < 2.0) bad += "at $back m: ring drawn too small (scale ${f.scale})"
            }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }
}
