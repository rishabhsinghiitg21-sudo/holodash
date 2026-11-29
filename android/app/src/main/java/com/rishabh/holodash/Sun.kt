package com.rishabh.holodash

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/** Day or night from the sun's height, so the HUD switches at sunset and sunrise wherever you are. */
object Sun {
    /** Solar elevation in degrees at [timeMillis] (UTC epoch) for a place. NOAA approximation, good to about a degree. */
    fun elevation(lat: Double, lon: Double, timeMillis: Long): Double {
        val days = timeMillis / 86_400_000.0 - 10957.5 // days since J2000.0 (2000-01-01 12:00 UTC)
        val g = Math.toRadians((357.529 + 0.98560028 * days) % 360) // mean anomaly
        val q = (280.459 + 0.98564736 * days) % 360 // mean longitude
        val l = Math.toRadians(q + 1.915 * sin(g) + 0.020 * sin(2 * g)) // ecliptic longitude
        val e = Math.toRadians(23.439 - 0.00000036 * days) // obliquity
        val dec = asin(sin(e) * sin(l))
        val ra = Math.toDegrees(Math.atan2(cos(e) * sin(l), cos(l)))
        val gmst = (18.697374558 + 24.06570982441908 * days) % 24 // hours
        val hourAngle = Math.toRadians(((gmst * 15 + lon - ra) % 360 + 540) % 360 - 180)
        val phi = Math.toRadians(lat)
        return Math.toDegrees(asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(hourAngle)))
    }

    /** Night once the sun is below the horizon (the usual -0.833° that includes refraction). */
    fun isNight(lat: Double, lon: Double, timeMillis: Long = System.currentTimeMillis()) =
        elevation(lat, lon, timeMillis) < -0.833
}
