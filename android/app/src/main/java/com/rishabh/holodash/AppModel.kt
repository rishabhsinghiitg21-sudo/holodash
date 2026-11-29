package com.rishabh.holodash

import android.app.Application
import android.content.Context
import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

class HoloDashApp : Application() {
    lateinit var model: AppModel
        private set

    override fun onCreate() {
        super.onCreate()
        model = AppModel(this)
    }
}

class AppModel(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("holodash", Context.MODE_PRIVATE)
    private val scope = MainScope()
    private val location = LocationFeed(app)

    // Live HUD state
    var speedKmh by mutableStateOf(0.0); private set
    var hasSpeed by mutableStateOf(false); private set
    var limitKmh by mutableStateOf<Int?>(null); private set
    var maneuver by mutableStateOf<Maneuver?>(null); private set
    var warning by mutableStateOf<String?>(null); private set
    /** GPS signal strength 0..4, from the fix's horizontal accuracy. */
    var gpsBars by mutableIntStateOf(0); private set

    // Flow
    var running by mutableStateOf(false); private set
    var demo by mutableStateOf(false); private set
    var authDenied by mutableStateOf(false)
    var mapsAccess by mutableStateOf(false); private set

    // Settings (persisted)
    private var persistMirror = true
    private var _mirrored by mutableStateOf(prefs.getBoolean("mirrored", true))
    var mirrored: Boolean
        get() = _mirrored
        set(v) { _mirrored = v; if (persistMirror) prefs.edit { putBoolean("mirrored", v) } }

    private var _useMph by mutableStateOf(prefs.getBoolean("useMph", false))
    var useMph: Boolean
        get() = _useMph
        set(v) { _useMph = v; prefs.edit { putBoolean("useMph", v) } }

    private var _keepAwake by mutableStateOf(prefs.getBoolean("keepAwake", true))
    var keepAwake: Boolean
        get() = _keepAwake
        set(v) { _keepAwake = v; prefs.edit { putBoolean("keepAwake", v) } }

    private var _overThreshold by mutableIntStateOf(prefs.getInt("overThreshold", 3))
    var overThreshold: Int
        get() = _overThreshold
        set(v) { _overThreshold = v.coerceIn(0, 10); prefs.edit { putInt("overThreshold", _overThreshold) } }

    private var _largeText by mutableStateOf(prefs.getBoolean("largeText", false))
    var largeText: Boolean
        get() = _largeText
        set(v) { _largeText = v; prefs.edit { putBoolean("largeText", v) } }

    /** Auto switches with sunset and sunrise; Day and Night pin one look. */
    enum class Look { AUTO, DAY, NIGHT }

    private var _look by mutableStateOf(runCatching { Look.valueOf(prefs.getString("look", "AUTO")!!) }.getOrDefault(Look.AUTO))
    var look: Look
        get() = _look
        set(v) { _look = v; prefs.edit { putString("look", v.name) }; refreshSun() }

    /** Whether the sun is down where you are (Bengaluru until the first GPS fix). */
    var sunDown by mutableStateOf(false); private set
    /** The look in use right now. */
    val night: Boolean get() = when (look) { Look.DAY -> false; Look.NIGHT -> true; Look.AUTO -> sunDown }

    private var sunLat = 12.9716
    private var sunLon = 77.5946

    fun refreshSun() {
        sunDown = Sun.isNight(sunLat, sunLon)
    }

    private var demoJob: Job? = null
    private var navJob: Job? = null
    private var lastLimitLookup = 0L
    private var limitLookupInFlight = false
    private var lastLoc: Location? = null

    // Distance estimate between Maps updates: Maps changes its text in 50 m / 0.1 km steps,
    // so the metres driven since the last update are taken off.
    private var mapsStep: NavBus.Posted? = null
    private var travelledSinceStep = 0.0

    init {
        location.onUpdate = ::handle
        refreshMapsAccess()
        refreshSun()
        scope.launch { while (true) { delay(60_000); refreshSun() } }
    }

    fun refreshMapsAccess() {
        mapsAccess = NavBus.hasAccess(app)
        if (warning == NO_MAPS_ACCESS && mapsAccess) warning = null
    }

    /** Turns mirroring off for this run only (the `noMirror` launch extra); the saved setting is untouched. */
    fun disableMirrorForSession() {
        persistMirror = false
        mirrored = false
        persistMirror = true
    }

    // Derived display values (unit-aware)
    val displaySpeed: Int get() = (if (useMph) speedKmh / 1.60934 else speedKmh).roundToInt()
    val displayLimit: Int? get() = limitKmh?.let { if (useMph) (it / 1.60934).roundToInt() else it }
    val unitLabel: String get() = if (useMph) "MPH" else "KM/H"
    /** The over-limit margin is entered in the display unit; compare in km/h. */
    private val thresholdKmh: Double get() = overThreshold * (if (useMph) 1.60934 else 1.0)
    val isOver: Boolean get() = limitKmh?.let { speedKmh > it + thresholdKmh } ?: false

    // MARK: Start modes

    /** Clears anything left over from a previous run (demo values, old GPS fix, old step). */
    private fun resetFeeds() {
        demoJob?.cancel(); demoJob = null
        navJob?.cancel(); navJob = null
        location.stop()
        speedKmh = 0.0; hasSpeed = false; limitKmh = null; maneuver = null
        gpsBars = 0; lastLoc = null; lastLimitLookup = 0L
        mapsStep = null; travelledSinceStep = 0.0
    }

    /** Speed + limit, and directions whenever Google Maps is navigating. */
    fun startLive(fromDestinationSearch: Boolean = false) {
        resetFeeds()
        demo = false; running = true; warning = null
        refreshMapsAccess()
        if (fromDestinationSearch && !mapsAccess) warning = NO_MAPS_ACCESS
        authDenied = !location.start()
        followMaps()
    }

    fun startDemo() {
        resetFeeds()
        demo = true; running = true; warning = null
        startDemoFeed()
    }

    fun stop() {
        running = false; demo = false
        resetFeeds()
        warning = null
    }

    /** Called after the location permission prompt, so a run started before the answer gets GPS. */
    fun locationPermissionChanged(granted: Boolean) {
        authDenied = !granted
        if (granted && running && !demo) location.start()
    }

    // MARK: Live data

    private fun followMaps() {
        navJob = scope.launch {
            NavBus.step.collect { posted ->
                if (!running || demo) return@collect
                if (posted == null) {
                    mapsStep = null; maneuver = null
                } else {
                    if (posted != mapsStep) { mapsStep = posted; travelledSinceStep = 0.0 }
                    updateManeuverFromMaps()
                }
            }
        }
    }

    private fun updateManeuverFromMaps() {
        val s = mapsStep?.step ?: return
        // Never run more than halfway below what Maps last said, in case Maps is slow to update.
        maneuver = Maneuver(s.dir, max(s.distance * 0.5, s.distance - travelledSinceStep), s.primary, exit = s.exit)
    }

    private fun handle(loc: Location) {
        gpsBars = bars(if (loc.hasAccuracy()) loc.accuracy.toDouble() else -1.0)
        val prev = lastLoc
        if (loc.hasSpeed()) {
            speedKmh = loc.speed * 3.6; hasSpeed = true
        } else if (prev != null) { // derive speed from GPS deltas
            val dt = (loc.elapsedRealtimeNanos - prev.elapsedRealtimeNanos) / 1e9
            if (dt > 0.1) { speedKmh = loc.distanceTo(prev) / dt * 3.6; hasSpeed = true }
        }
        // Count metres only while moving, so GPS wander at a standstill doesn't eat into the distance.
        if (prev != null && mapsStep != null && speedKmh > 3) {
            travelledSinceStep += loc.distanceTo(prev)
            updateManeuverFromMaps()
        }
        if (prev == null) { sunLat = loc.latitude; sunLon = loc.longitude; refreshSun() }
        lastLoc = loc
        val now = System.currentTimeMillis()
        if (now - lastLimitLookup > 3_000 && !limitLookupInFlight) {
            lastLimitLookup = now
            limitLookupInFlight = true
            scope.launch {
                val r = try { SpeedLimitService.lookup(loc.latitude, loc.longitude) } finally { limitLookupInFlight = false }
                if (r == null) return@launch
                if (!running || demo) return@launch
                limitKmh = r.kmh
                updateWarning()
            }
        }
        updateWarning()
    }

    private fun updateWarning() {
        if (isOver) warning = OVER_LIMIT
        else if (warning == OVER_LIMIT) warning = null
    }

    // MARK: Demo feed

    private fun startDemoFeed() {
        val legs = listOf(
            Triple(Dir.RIGHT, "MG Road", "Ring Road"),
            Triple(Dir.FORK_RIGHT, "NH-48", "Exit 12"),
            Triple(Dir.ROUNDABOUT, "Field Marshal Rd", "3rd Ave"),
            Triple(Dir.LEFT, "Brigade Rd", "Residency Rd"),
            Triple(Dir.STRAIGHT, "ahead", "Church St"),
            Triple(Dir.MERGE, "NH-48", "Toll Plaza"),
            Triple(Dir.EXIT_RIGHT, "Exit 9", "Service Rd"),
            Triple(Dir.UTURN, "MG Road", "city centre"),
            Triple(Dir.SLIGHT_RIGHT, "Hosur Rd", "Silk Board"),
            Triple(Dir.SLIGHT_LEFT, "Old Airport Rd", "Indiranagar"),
            Triple(Dir.FORK_LEFT, "Outer Ring Rd", "Marathahalli"),
            Triple(Dir.EXIT_LEFT, "Exit 14", "Sarjapur Rd"),
            Triple(Dir.ARRIVE, "Destination", ""),
        )
        var dist = 400.0
        var li = 0
        var limit = 50
        speedKmh = 48.0; hasSpeed = true; limitKmh = limit
        gpsBars = 3 // simulated
        maneuver = Maneuver(legs[0].first, dist, legs[0].second, legs[1].third)

        demoJob = scope.launch {
            while (true) {
                delay(850)
                val target = limit + 4.0
                speedKmh += (target - speedKmh) * 0.12 + Random.nextDouble(-3.0, 3.0)
                speedKmh = max(8.0, min(130.0, speedKmh))
                dist -= Random.nextDouble(18.0, 44.0)
                if (dist <= 0) {
                    li = (li + 1) % legs.size
                    dist = (200 + Random.nextInt(0, 8) * 100).toDouble()
                    limit = listOf(30, 40, 50, 60, 80, 100).random()
                    limitKmh = limit
                }
                val leg = legs[li]
                maneuver = Maneuver(leg.first, dist, leg.second, legs[(li + 1) % legs.size].second, exit = if (leg.first == Dir.ROUNDABOUT) 2 else null)
                updateWarning()
            }
        }
    }

    companion object {
        const val OVER_LIMIT = "OVER LIMIT"
        const val NO_MAPS_ACCESS = "NO MAPS ACCESS"

        /** Maps horizontal accuracy (metres) to 0..4 signal bars. A negative value means no fix. */
        fun bars(a: Double): Int = when {
            a < 0 -> 0
            a <= 10 -> 4
            a <= 30 -> 3
            a <= 100 -> 2
            else -> 1
        }
    }
}
