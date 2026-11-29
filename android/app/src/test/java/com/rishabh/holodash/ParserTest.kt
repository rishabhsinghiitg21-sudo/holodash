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
}
