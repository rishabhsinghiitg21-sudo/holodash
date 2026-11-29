package com.rishabh.holodash

/** The 13 junction types the HUD can draw. */
enum class Dir(val verb: String) {
    LEFT("TURN LEFT"),
    RIGHT("TURN RIGHT"),
    SLIGHT_LEFT("SLIGHT LEFT"),
    SLIGHT_RIGHT("SLIGHT RIGHT"),
    STRAIGHT("CONTINUE"),
    MERGE("MERGE"),
    UTURN("U-TURN"),
    ARRIVE("ARRIVE"),
    FORK_LEFT("KEEP LEFT"),
    FORK_RIGHT("KEEP RIGHT"),
    ROUNDABOUT("ROUNDABOUT"),
    EXIT_LEFT("EXIT LEFT"),
    EXIT_RIGHT("EXIT RIGHT");

    companion object {
        /** Reads the junction type from an English instruction (same rules as iOS, plus Google Maps' wording). */
        fun parse(s: String): Dir {
            val t = s.lowercase()
            if (t.contains("roundabout") || t.contains("rotary") || t.contains("traffic circle")) return ROUNDABOUT
            if (t.contains("u-turn") || t.contains("u turn") || t.contains("make a u")) return UTURN
            if (t.contains("exit") || t.contains("ramp")) return if (t.contains("left")) EXIT_LEFT else EXIT_RIGHT
            if (t.contains("keep") || t.contains("fork")) return if (t.contains("left")) FORK_LEFT else FORK_RIGHT
            if (t.contains("slight")) return if (t.contains("left")) SLIGHT_LEFT else SLIGHT_RIGHT
            if (t.contains("merge")) return MERGE
            if (t.contains("arrive") || t.contains("destination")) return ARRIVE
            if (t.contains("left")) return LEFT
            if (t.contains("right")) return RIGHT
            return STRAIGHT
        }
    }
}

data class Maneuver(
    val dir: Dir,
    /** Metres to the manoeuvre. */
    val distance: Double,
    /** Short label, e.g. "MG Road". */
    val primary: String,
    val next: String? = null,
    /** Roundabout exit number (1st, 2nd...) when Maps says it. */
    val exit: Int? = null,
)

/** One step read from Google Maps' navigation notification. */
data class MapsStep(val dir: Dir, val distance: Double, val primary: String, val instruction: String, val exit: Int? = null)

object MapsParser {
    // Longer units first so "mi" isn't read as "m"; the word boundary stops "12 min" matching.
    private val distanceAtStart = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*(km|mi|ft|yd|m)\b\.?\s*[·•\-–—,]?\s*""", RegexOption.IGNORE_CASE)

    private val exitNumber = Regex("""\b(\d)(?:st|nd|rd|th) exit""", RegexOption.IGNORE_CASE)

    /** Metres for a distance such as "350 m", "1.2 km", "0.3 mi" or "500 ft" at the start of [s]. */
    fun distanceMetres(s: String): Pair<Double, String>? {
        val m = distanceAtStart.find(s) ?: return null
        val n = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val metres = when (m.groupValues[2].lowercase()) {
            "km" -> n * 1000
            "mi" -> n * 1609.34
            "ft" -> n * 0.3048
            "yd" -> n * 0.9144
            else -> n
        }
        return metres to s.substring(m.range.last + 1).trim()
    }

    /**
     * Google Maps puts the distance to the next turn in one text field and the instruction in another
     * (which one has varied between versions), so look at title, text and big text and take whichever fits.
     * Returns null when there's no distance (for example "Rerouting…"), so the last step stays on screen.
     */
    fun parse(title: String?, text: String?, bigText: String?): MapsStep? {
        val fields = listOf(title, text, bigText).mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        var distance: Double? = null
        var instruction: String? = null
        for (f in fields) {
            val d = distanceMetres(f)
            if (d != null && distance == null) {
                distance = d.first
                if (d.second.any(Char::isLetter) && instruction == null) instruction = d.second
            } else if (d == null && instruction == null && f.any(Char::isLetter)) {
                instruction = f
            }
        }
        if (distance == null) return null
        val instr = instruction ?: "Continue"
        val exit = exitNumber.find(instr)?.groupValues?.get(1)?.toIntOrNull()
        return MapsStep(Dir.parse(instr), distance, shorten(instr), instr, exit)
    }

    /** The road name from an instruction: what follows "onto", then "toward", then " on ", else the whole thing. */
    fun shorten(s: String): String {
        val t = s.trim().trimEnd('.')
        for (k in listOf("onto ", "towards ", "toward ", " on ")) {
            val i = t.indexOf(k, ignoreCase = true)
            if (i >= 0) return t.substring(i + k.length).trim()
        }
        return t
    }
}
