package com.rishabh.holodash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParserTest {
    @Test fun mapsTitleDistanceTextInstruction() {
        val s = MapsParser.parse("350 m", "Turn right onto 100 Feet Rd", null)!!
        assertEquals(Dir.RIGHT, s.dir); assertEquals(350.0, s.distance, 0.1); assertEquals("100 Feet Rd", s.primary)
    }
    @Test fun instructionFirstThenDistance() {
        val s = MapsParser.parse("Keep left at the fork", "1.2 km", null)!!
        assertEquals(Dir.FORK_LEFT, s.dir); assertEquals(1200.0, s.distance, 0.1)
    }
    @Test fun distanceAndInstructionInOneField() {
        val s = MapsParser.parse("200 m · Slight left toward Indiranagar", null, null)!!
        assertEquals(Dir.SLIGHT_LEFT, s.dir); assertEquals(200.0, s.distance, 0.1); assertEquals("Indiranagar", s.primary)
    }
    @Test fun miles() { assertEquals(482.8, MapsParser.parse("0.3 mi", "Take exit 12 toward Hosur", null)!!.distance, 0.5) }
    @Test fun etaIsNotADistance() { assertNull(MapsParser.parse("Rerouting…", "12 min", null)) }
    @Test fun roundabout() { assertEquals(Dir.ROUNDABOUT, MapsParser.parse("100 m", "At the roundabout, take the 2nd exit onto MG Rd", null)!!.dir) }
    @Test fun uturn() { assertEquals(Dir.UTURN, MapsParser.parse("50 m", "Make a U-turn", null)!!.dir) }
    @Test fun arrive() { assertEquals(Dir.ARRIVE, MapsParser.parse("80 m", "Your destination is on the right", null)!!.dir) }
    @Test fun exitLeft() { assertEquals(Dir.EXIT_LEFT, MapsParser.parse("400 m", "Take the ramp on the left", null)!!.dir) }
    @Test fun headOn() { assertEquals("MG Rd", MapsParser.parse("1 km", "Head north on MG Rd", null)!!.primary) }
    @Test fun speedLimitParse() {
        assertEquals(50, SpeedLimitService.parse("50;30")); assertEquals(48, SpeedLimitService.parse("30 mph")); assertNull(SpeedLimitService.parse("none"))
    }
    @Test fun distanceFormat() {
        assertEquals("1.2" to "KM", distance(1200.0, false)); assertEquals("350" to "M", distance(347.0, false)); assertEquals("0.3" to "MI", distance(482.8, true))
    }

    @Test fun nearestWayWithin25m() {
        val body = """{"elements":[
          {"type":"way","tags":{"maxspeed":"20","highway":"residential"},"geometry":[{"lat":12.93454,"lon":77.62462},{"lat":12.93600,"lon":77.62462}]},
          {"type":"way","tags":{"maxspeed":"60","highway":"primary"},"geometry":[{"lat":12.93454,"lon":77.62700},{"lat":12.93600,"lon":77.62700}]}]}"""
        val ways = SpeedLimitService.parseWays(body)!!
        assertEquals(20, SpeedLimitService.nearest(ways, 12.9350, 77.62470)) // ~9 m off the 20 road
        assertEquals(60, SpeedLimitService.nearest(ways, 12.9350, 77.62695))
        assertNull(SpeedLimitService.nearest(ways, 12.9350, 77.62580)) // between, >25 m from both
    }

    @Test fun roundaboutExitNumber() {
        val s = MapsParser.parse("120 m", "At the roundabout, take the 3rd exit onto Brigade Road", null)!!
        assertEquals(Dir.ROUNDABOUT, s.dir); assertEquals(3, s.exit)
    }
    @Test fun labelsTwoLines() {
        assertEquals("RIGHT" to "100 FEET RD", labelLines(Maneuver(Dir.RIGHT, 260.0, "100 Feet Road")))
        assertEquals("EXIT LEFT" to null, labelLines(Maneuver(Dir.EXIT_LEFT, 700.0, "the left")))
        assertEquals("ROUNDABOUT, 2ND EXIT" to "MG RD", labelLines(Maneuver(Dir.ROUNDABOUT, 120.0, "MG Road", exit = 2)))
        assertEquals("KEEP RIGHT" to null, labelLines(Maneuver(Dir.FORK_RIGHT, 450.0, "Keep right at the fork")))
    }
    @Test fun sunsetInBengaluru() {
        // 29 Nov 2026: 12:30 IST is day, 19:30 IST is night.
        assertEquals(false, Sun.isNight(12.97, 77.59, 1795937400000L - 1_800_000L))
        assertEquals(true, Sun.isNight(12.97, 77.59, 1795937400000L + 23_400_000L))
    }

    @Test fun realMapsFoldFormat() {
        // 1 Dec 2026, Google Maps on the Fold: title = instruction, no text, chip empty at the start of a route
        val s = MapsParser.parse("Head toward Domlur - Old Airport Rd/HAL Airport Rd/Domlur - Kodihalli Rd", null, null, "")!!
        assertEquals(Dir.STRAIGHT, s.dir); assertEquals(true, s.distance.isNaN()); assertEquals("Domlur Old Airport Rd", s.primary)
        assertEquals("--" to "", distance(s.distance, false))
    }
    @Test fun chipCarriesDistance() {
        val s = MapsParser.parse("Turn right onto 27th Main Rd", null, null, "300 m")!!
        assertEquals(Dir.RIGHT, s.dir); assertEquals(300.0, s.distance, 0.1); assertEquals("27th Main Rd", s.primary)
    }
    @Test fun etaAloneIsIgnored() { assertNull(MapsParser.parse("Rerouting…", null, null, "")) }
    @Test fun roadNameOnlyWithNoBreakSpace() {
        // Emulator Maps, 1 Dec 2026: title "350 m" (no-break space), text only the next road
        val s = MapsParser.parse("350\u00A0m", "12th Main Rd", null)!!
        assertEquals(350.0, s.distance, 0.1); assertEquals("12th Main Rd", s.primary); assertEquals(Dir.STRAIGHT, s.dir)
    }
    @Test fun arrowWinsOverWords() {
        val arrow = ManeuverIcons.Read(Dir.LEFT, null, "maneuver_turn_normal_left", 0.9)
        assertEquals(Dir.LEFT, MapsParser.parse("350 m", "12th Main Rd", null, null, arrow)!!.dir)
        assertEquals(Dir.LEFT, MapsParser.parse("12th Main Rd", null, null, "", arrow)!!.dir)
    }
    @Test fun roundaboutExitFromArrow() {
        val arrow = ManeuverIcons.Read(Dir.ROUNDABOUT, 3, "maneuver_roundabout_enter_and_exit_cw_normal_right", 0.9)
        val s = MapsParser.parse("120 m", "MG Rd", null, null, arrow)!!
        assertEquals(Dir.ROUNDABOUT, s.dir); assertEquals(3, s.exit)
    }
    @Test fun everyMapsArrowHasAType() {
        // The 64 maneuver drawables in Google Maps 26.13 and 26.47 (1 Dec 2026)
        val maps = "maneuver_depart maneuver_destination maneuver_destination_left maneuver_destination_right maneuver_destination_straight maneuver_fork_left maneuver_fork_right maneuver_keep_left maneuver_keep_right maneuver_merge maneuver_merge_left maneuver_merge_right maneuver_name_change maneuver_off_ramp_keep_left maneuver_off_ramp_keep_right maneuver_off_ramp_normal_left maneuver_off_ramp_normal_right maneuver_off_ramp_sharp_left maneuver_off_ramp_sharp_right maneuver_off_ramp_slight_left maneuver_off_ramp_slight_right maneuver_off_ramp_u_turn_left maneuver_off_ramp_u_turn_right maneuver_on_ramp_keep_left maneuver_on_ramp_keep_right maneuver_on_ramp_normal_left maneuver_on_ramp_normal_right maneuver_on_ramp_sharp_left maneuver_on_ramp_sharp_right maneuver_on_ramp_slight_left maneuver_on_ramp_slight_right maneuver_on_ramp_u_turn_left maneuver_on_ramp_u_turn_right maneuver_roundabout_enter_and_exit_ccw maneuver_roundabout_enter_and_exit_ccw_normal_left maneuver_roundabout_enter_and_exit_ccw_normal_right maneuver_roundabout_enter_and_exit_ccw_sharp_left maneuver_roundabout_enter_and_exit_ccw_sharp_right maneuver_roundabout_enter_and_exit_ccw_slight_left maneuver_roundabout_enter_and_exit_ccw_slight_right maneuver_roundabout_enter_and_exit_ccw_straight maneuver_roundabout_enter_and_exit_ccw_u_turn maneuver_roundabout_enter_and_exit_cw maneuver_roundabout_enter_and_exit_cw_normal_left maneuver_roundabout_enter_and_exit_cw_normal_right maneuver_roundabout_enter_and_exit_cw_sharp_left maneuver_roundabout_enter_and_exit_cw_sharp_right maneuver_roundabout_enter_and_exit_cw_slight_left maneuver_roundabout_enter_and_exit_cw_slight_right maneuver_roundabout_enter_and_exit_cw_straight maneuver_roundabout_enter_and_exit_cw_u_turn maneuver_roundabout_enter_ccw maneuver_roundabout_enter_cw maneuver_roundabout_exit_ccw maneuver_roundabout_exit_cw maneuver_straight maneuver_turn_normal_left maneuver_turn_normal_right maneuver_turn_sharp_left maneuver_turn_sharp_right maneuver_turn_slight_left maneuver_turn_slight_right maneuver_u_turn_left maneuver_u_turn_right".split(" ").toSet()
        assertEquals(maps, ManeuverIcons.names.map { it.first }.toSet())
    }
    @Test fun masksIgnoreScaleAndPosition() {
        fun box(w: Int, x0: Int, y0: Int, s: Int) = BooleanArray(w * w) { val x = it % w; val y = it / w; x in x0 until x0 + s && y in y0 until y0 + s / 3 }
        val a = Masks.normalise(box(100, 10, 10, 60), 100, 100, 32)!!
        val b = Masks.normalise(box(50, 20, 5, 30), 50, 50, 32)!!
        assertEquals(1.0, Masks.iou(a, b), 0.08)
    }
    @Test fun reroutingKeepsTheLastStep() {
        // Emulator Maps, 1 Dec 2026: "Rerouting..." carries the previous arrow
        val arrow = ManeuverIcons.Read(Dir.LEFT, null, "maneuver_turn_normal_left", 0.91)
        assertNull(MapsParser.parse("", "Rerouting...", null, null, arrow))
        assertNull(MapsParser.parse("Starting navigation…", null, null, null, arrow))
    }
    @Test fun destinationWithoutDistance() {
        val flag = ManeuverIcons.Read(Dir.ARRIVE, null, "maneuver_destination_left", 0.93)
        val s = MapsParser.parse("", "Sowbhagya Apartments", null, null, flag)!!
        assertEquals(Dir.ARRIVE, s.dir); assertEquals("Sowbhagya Apartments", s.primary)
    }
}
