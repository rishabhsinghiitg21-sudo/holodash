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
    private val distanceAtStart = Regex("""^[\s  ]*(\d+(?:[.,]\d+)?)[\s  ]*(km|mi|ft|yd|m)\b\.?[\s  ]*[·•\-–—,]?[\s  ]*""", RegexOption.IGNORE_CASE)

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

    // An instruction has a move in it; "Rerouting…" or an ETA doesn't, so those keep the last step on screen.
    private val move = Regex("""\b(turn|head|keep|continue|slight|sharp|take|exit|ramp|merge|make|u-turn|roundabout|rotary|arrive|destination|toward|onto)\b""", RegexOption.IGNORE_CASE)

    /**
     * Google Maps (1 Dec 2026, real Fold, One UI 9): an Android 16 progress-style notification. The instruction is the title
     * ("Head toward Old Airport Rd/…"), the arrival time is the sub text, and a short status-chip text ([chip]) carries the
     * distance when a turn is coming. Older versions put the distance in the title and the road in the text, so every
     * field is checked. Mid-route, Maps' text is often just the road name ("12th Main Rd"): the kind of turn is only in
     * its arrow, read by [ManeuverIcons] and passed in as [icon], which wins over the words.
     * With no distance anywhere, the step comes back with distance NaN (the HUD shows "--").
     * Returns null when there's nothing to show (no move, no distance, no recognised arrow), so the last step stays.
     */
    fun parse(title: String?, text: String?, bigText: String?, chip: String? = null, icon: ManeuverIcons.Read? = null): MapsStep? {
        val fields = listOf(chip, title, text, bigText).mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        var distance: Double? = null
        var instruction: String? = null
        var road: String? = null
        for (f in fields) {
            val d = distanceMetres(f)
            if (d != null && distance == null) {
                distance = d.first
                if (move.containsMatchIn(d.second) && instruction == null) instruction = d.second
                else if (d.second.isNotEmpty() && road == null) road = d.second
            } else if (d == null && instruction == null && move.containsMatchIn(f)) {
                instruction = f
            } else if (d == null && road == null) {
                road = f
            }
        }
        // An arrow alone counts (the destination step has no distance), but not on a status line such as
        // "Rerouting..." or "Starting navigation…": Maps leaves the old arrow on those.
        val status = fields.any { it.endsWith("...") || it.endsWith("…") }
        if (instruction == null && distance == null && (icon == null || status)) return null
        val instr = instruction ?: road ?: "Continue"
        val exit = exitNumber.find(instr)?.groupValues?.get(1)?.toIntOrNull() ?: icon?.exit?.takeIf { icon.dir == Dir.ROUNDABOUT }
        return MapsStep(icon?.dir ?: Dir.parse(instr), distance ?: Double.NaN, shorten(instr), instr, exit)
    }

    /**
     * The road name from an instruction: what follows "onto", then "toward", then " on ", else the whole thing. Maps lists
     * several names for one road ("Old Airport Rd/HAL Airport Rd/…"): the first is kept, and its " - " joins become spaces.
     */
    fun shorten(s: String): String {
        var t = s.trim().trimEnd('.')
        for (k in listOf("onto ", "towards ", "toward ", " on ")) {
            val i = t.indexOf(k, ignoreCase = true)
            if (i >= 0) { t = t.substring(i + k.length).trim(); break }
        }
        return t.split("/").first().trim().replace(Regex("""\s+[-–—]\s+"""), " ")
    }
}
