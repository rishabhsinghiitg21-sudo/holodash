package com.rishabh.holodash

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// MARK: Location

class LocationFeed(private val context: Context) : LocationListener {
    private val manager = context.getSystemService(LocationManager::class.java)
    var onUpdate: ((Location) -> Unit)? = null
    private var active = false

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Returns false when location permission is missing. Updates arrive on the main thread, about once a second. */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (!hasPermission()) return false
        if (active) return true
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
        active = true
        return true
    }

    fun stop() {
        if (active) manager.removeUpdates(this)
        active = false
    }

    override fun onLocationChanged(location: Location) {
        if (active) onUpdate?.invoke(location)
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
}

// MARK: Speed limit (best-effort OpenStreetMap / Overpass)

object SpeedLimitService {
    /** A null `kmh` means the map has no limit here. */
    data class Result(val kmh: Int?)

    /** One OSM road with a speed limit, as a polyline. */
    class Way(val kmh: Int?, val lats: DoubleArray, val lons: DoubleArray)

    // The main Overpass server is often overloaded (502 "back off"), so try public mirrors in turn,
    // starting from the last one that answered.
    private val servers = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
    )
    @Volatile private var preferred = 0

    // Every road with a limit within FETCH_RADIUS of the last fetch point. Matching your position
    // against it happens on the phone, so the servers are asked about once every REFETCH_AFTER metres.
    private const val FETCH_RADIUS = 1000.0
    private const val REFETCH_AFTER = 600.0
    private const val MATCH_RADIUS = 25.0 // same as the iOS query's around:25
    @Volatile private var cache: List<Way>? = null
    @Volatile private var cacheLat = 0.0
    @Volatile private var cacheLon = 0.0

    /**
     * The limit of the nearest road within 25 m. Returns null when the area isn't loaded and every
     * server fails, so the caller keeps the last limit.
     */
    suspend fun lookup(lat: Double, lon: Double): Result? = withContext(Dispatchers.IO) {
        val c = cache
        val fromCentre = if (c == null) Double.MAX_VALUE else metres(lat, lon, cacheLat, cacheLon)
        if (c == null || fromCentre > REFETCH_AFTER) {
            val fresh = fetch(lat, lon)
            if (fresh != null) {
                cache = fresh; cacheLat = lat; cacheLon = lon
                return@withContext Result(nearest(fresh, lat, lon))
            }
            // Servers busy: keep using what we have while we're still inside the loaded area.
            if (c == null || fromCentre > FETCH_RADIUS - MATCH_RADIUS) return@withContext null
        }
        Result(nearest(c!!, lat, lon))
    }

    fun nearest(ways: List<Way>, lat: Double, lon: Double): Int? {
        var best = MATCH_RADIUS
        var limit: Int? = null
        // Equirectangular metres around the current point: plenty accurate over a kilometre.
        val ky = 111_320.0
        val kx = 111_320.0 * Math.cos(Math.toRadians(lat))
        for (w in ways) {
            for (i in 0 until w.lats.size - 1) {
                val ax = (w.lons[i] - lon) * kx; val ay = (w.lats[i] - lat) * ky
                val bx = (w.lons[i + 1] - lon) * kx; val by = (w.lats[i + 1] - lat) * ky
                val d = distToSegment(ax, ay, bx, by)
                if (d < best) { best = d; limit = w.kmh }
            }
        }
        return limit
    }

    /** Distance from the origin to the segment a–b. */
    private fun distToSegment(ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
        val px = ax + t * dx; val py = ay + t * dy
        return Math.sqrt(px * px + py * py)
    }

    private fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val out = FloatArray(1)
        android.location.Location.distanceBetween(lat1, lon1, lat2, lon2, out)
        return out[0].toDouble()
    }

    private fun fetch(lat: Double, lon: Double): List<Way>? {
        val query = "[out:json][timeout:20];way(around:${FETCH_RADIUS.toInt()},$lat,$lon)[\"maxspeed\"][\"highway\"];out tags geom;"
        val encoded = URLEncoder.encode(query, "UTF-8")
        for (i in servers.indices) {
            val idx = (preferred + i) % servers.size
            val ways = ask(servers[idx], encoded)
            if (ways != null) { preferred = idx; return ways }
        }
        return null
    }

    private fun ask(server: String, encoded: String): List<Way>? = try {
        val conn = (URL("$server?data=$encoded").openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 25000
            setRequestProperty("User-Agent", "HoloDash/1.0 (personal project)")
        }
        try {
            val code = conn.responseCode
            if (BuildConfig.DEBUG) android.util.Log.d("HoloDashLimit", "$server -> $code")
            if (code != 200) null
            else parseWays(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) android.util.Log.d("HoloDashLimit", "$server failed: $e")
        null
    }

    /** Reads `out tags geom` JSON into ways; null if it isn't an Overpass answer. */
    fun parseWays(body: String): List<Way>? {
        val elements = JSONObject(body).optJSONArray("elements") ?: return null
        val ways = ArrayList<Way>(elements.length())
        for (i in 0 until elements.length()) {
            val e = elements.optJSONObject(i) ?: continue
            val geom = e.optJSONArray("geometry") ?: continue
            if (geom.length() < 2) continue
            val raw = e.optJSONObject("tags")?.optString("maxspeed", "") ?: ""
            val lats = DoubleArray(geom.length()); val lons = DoubleArray(geom.length())
            for (j in 0 until geom.length()) {
                val p = geom.getJSONObject(j); lats[j] = p.getDouble("lat"); lons[j] = p.getDouble("lon")
            }
            ways += Way(if (raw.isEmpty()) null else parse(raw), lats, lons)
        }
        return ways
    }

    /** Parses OSM `maxspeed` values such as "50", "30 mph" or "50;30" (first number wins). "none", "walk" give null. */
    fun parse(s: String): Int? {
        val lower = s.lowercase()
        val digits = lower.dropWhile { !it.isDigit() }.takeWhile { it.isDigit() }
        val n = digits.toIntOrNull() ?: return null
        if (n <= 0 || n > 200) return null
        return if (lower.contains("mph")) Math.round(n * 1.60934).toInt() else n
    }
}

// MARK: Compass (heading while parked)

/**
 * The direction the top of the screen faces, in degrees from north. In the rig the phone lies flat with the screen's
 * top towards the windscreen, so this is the car's heading. Used only when GPS gives no bearing (standing still):
 * a compass in a car is rough, GPS bearing wins whenever you're moving.
 */
class CompassFeed(private val context: Context) : android.hardware.SensorEventListener {
    private val sm = context.getSystemService(android.hardware.SensorManager::class.java)
    @Volatile var azimuth: Double? = null; private set
    private val r = FloatArray(9); private val out = FloatArray(9); private val o = FloatArray(3)

    fun start() {
        val s = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR) ?: return
        sm.registerListener(this, s, android.hardware.SensorManager.SENSOR_DELAY_UI)
    }
    fun stop() { sm?.unregisterListener(this); azimuth = null }

    override fun onSensorChanged(e: android.hardware.SensorEvent) {
        android.hardware.SensorManager.getRotationMatrixFromVector(r, e.values)
        val rot = context.getSystemService(android.hardware.display.DisplayManager::class.java)?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.rotation ?: 0
        val (ax, ay) = when (rot) {
            android.view.Surface.ROTATION_90 -> android.hardware.SensorManager.AXIS_Y to android.hardware.SensorManager.AXIS_MINUS_X
            android.view.Surface.ROTATION_180 -> android.hardware.SensorManager.AXIS_MINUS_X to android.hardware.SensorManager.AXIS_MINUS_Y
            android.view.Surface.ROTATION_270 -> android.hardware.SensorManager.AXIS_MINUS_Y to android.hardware.SensorManager.AXIS_X
            else -> android.hardware.SensorManager.AXIS_X to android.hardware.SensorManager.AXIS_Y
        }
        android.hardware.SensorManager.remapCoordinateSystem(r, ax, ay, out)
        android.hardware.SensorManager.getOrientation(out, o)
        azimuth = (Math.toDegrees(o[0].toDouble()) + 360) % 360
    }
    override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
}
