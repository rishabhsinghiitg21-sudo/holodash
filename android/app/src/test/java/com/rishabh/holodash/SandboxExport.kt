package com.rishabh.holodash

import org.junit.Test
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Writes the real junction geometry the HUD computes (route and the junction's own roads, in metres, your direction up)
 * for the design sandbox. Runs only with HOLODASH_EXPORT=<file>; otherwise does nothing.
 */
class SandboxExport {
    private fun load(res: String, lat: Double, lon: Double) = RoadNetwork.parse(javaClass.getResource(res)!!.readText(), lat, lon)!!
    private fun coords(res: String) = org.json.JSONObject(javaClass.getResource(res)!!.readText()).getJSONArray("coordinates")
        .let { a -> (0 until a.length()).map { a.getJSONArray(it).let { p -> doubleArrayOf(p.getDouble(0), p.getDouble(1)) } } }

    /** Position and heading [back] metres before the route point nearest ([lat], [lon]). */
    private fun before(route: List<DoubleArray>, lat: Double, lon: Double, back: Double): Triple<Double, Double, Double> {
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
        error("short")
    }

    @Test fun export() {
        val out = System.getenv("HOLODASH_EXPORT") ?: return
        val indi = load("/osm-indiranagar.json", 12.97285, 77.64694)
        val neel = load("/osm-neelakantan.json", 12.9810194, 77.6157211)
        val drive = coords("/route-indiranagar.json"); val fork = coords("/fork-stem.json"); val ring = coords("/neelakantan-in.json")
        data class Case(val id: String, val g: RoadGraph, val route: List<DoubleArray>, val jLat: Double, val jLon: Double, val back: Double, val said: Double, val dir: Dir, val exit: Int?)
        val cases = listOf(
            Case("far", indi, drive, 12.973121, 77.646907, 280.0, 400.0, Dir.RIGHT, null),
            Case("right", indi, drive, 12.973121, 77.646907, 60.0, 60.0, Dir.RIGHT, null),
            Case("left", indi, drive, 12.970444, 77.647435, 140.0, 140.0, Dir.LEFT, null),
            Case("keepright", indi, fork, 12.9686412, 77.6481232, 50.0, 50.0, Dir.FORK_RIGHT, null),
            Case("roundabout", neel, ring, 12.9807641, 77.6158358, 60.0, 60.0, Dir.ROUNDABOUT, 2),
        )
        val sb = StringBuilder("{")
        for ((k, c) in cases.withIndex()) {
            val (lat, lon, h) = before(c.route, c.jLat, c.jLon, c.back)
            val f = RoadNetwork.find(c.g, lat, lon, (h + 360) % 360, c.dir, c.said, c.exit)!!
            val me = c.g.local(lat, lon)
            val th = Math.toRadians(f.upBearing)
            fun rot(p: DoubleArray): String { val dx = p[0] - f.centre[0]; val dy = p[1] - f.centre[1]
                return "[%.1f,%.1f]".format(dx * cos(th) - dy * sin(th), dx * sin(th) + dy * cos(th)) }
            fun line(ps: List<DoubleArray>) = ps.joinToString(",", "[", "]") { rot(it) }
            if (k > 0) sb.append(",")
            sb.append("\"${c.id}\":{\"near\":${f.near},\"scale\":${"%.3f".format(f.scale)},\"route\":${line(f.route)},\"me\":${rot(me)},")
            sb.append("\"ringCount\":${f.ringCount},\"arms\":[${f.arms.joinToString(",") { line(it) }}]}")
        }
        java.io.File(out).writeText(sb.append("}").toString())
    }
}
