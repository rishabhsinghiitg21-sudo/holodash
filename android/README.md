# HoloDash for Android

The Android version of HoloDash, my car heads-up display made from a phone and a sheet of acrylic. It does what the iOS app does, redesigned for night drives: vast black, white hairlines and light numbers, so it adds as little light as possible to a dark road. Directions come from Google Maps.

<img src="docs/images/hud-night-turn.png" width="352" alt="The HUD at night, portrait: a right turn onto New Thippasandra Main Rd in 60 metres, the route one white line with an arrowhead over thin lines for the junction's other roads; 28 km/h in a 40 zone with a blue WITHIN block">

It shows the next turn only. Far from it, the road ahead is one straight line with its arrowhead; within 250 metres, the junction itself: the roads that meet there as thin lines at their real angles (from OpenStreetMap), and your route as one white line with an arrowhead. The line you're on gets shorter as the turn comes closer.

| A roundabout | Over the limit | Far from the turn | By day |
|---|---|---|---|
| ![Neelakantan Circle, Bengaluru: round the ring clockwise to the 2nd exit onto Annaswamy Mudaliar Rd in 60 metres; 22 km/h in a 30 zone](docs/images/hud-night-roundabout.png) | ![A left turn onto 80 Feet Rd in 140 metres; 56 km/h in a 50 zone with a red OVER block](docs/images/hud-night-over-limit.png) | ![600 metres before a roundabout: one straight line with an arrowhead; 46 km/h and NO LIMIT where the map has no data](docs/images/hud-night-far.png) | ![The day look, heavier lines and type: keep right at a fork in 50 metres; 41 km/h in a 50 zone](docs/images/hud-day-keep-right.png) |

<sub>Emulator screenshots of the Galaxy Z Fold's inner screen held upright (704 x 932 dp), real Bengaluru streets with test turns posted the way Google Maps posts them, not mirrored. Held sideways, the drawing and the numbers sit side by side.</sub>

## How it works

The phone lies flat on the dashboard, screen up. An acrylic sheet on a 3D-printed mount stands over it at an angle. The screen reflects off the acrylic, so the image seems to float over the road. The reflection is flipped, so the app draws everything mirrored (you can switch that off).

There is a drawing of the rig in `docs/optics.html`. Download it and open it in a browser.

## What it does

- **Next turn:** far off, the road ahead as one line with its arrowhead. Within 250 metres, the junction from OpenStreetMap: the roads that meet there at their real angles, and your route as one white line with an arrowhead, getting shorter as you close in. Roundabouts are drawn as a circle with each exit where it really is, and your route goes round to the right one. Where the streets aren't loaded yet, a drawing of the turn type stands in (13 types, including forks and exits).
- **Portrait or landscape:** held upright, the drawing sits on top and the numbers below; held sideways, they sit side by side.
- **Day and night:** switches at sunset and sunrise where you are. Day has heavier lines and type. Auto, Day or Night in Settings. Full brightness is on by default (the acrylic reflects only 5 to 10% of the light).
- **Directions:** from Google Maps. Type a destination in HoloDash and Google Maps starts navigating, or start navigating in Maps yourself. HoloDash reads the next turn and its distance from Maps' navigation notification and draws them. Rerouting comes free, because Maps does it.
- **Speed:** live from GPS, right of the distance. Past the limit, with a margin you set, the large block under it turns red and says OVER.
- **Speed limit:** from OpenStreetMap, shown after the speed ("56 / 50"), with a large block you can read from across the car: blue and WITHIN, red and OVER, or an outline and NO LIMIT where the map has no data.
- **Speed-only mode:** when Maps isn't navigating, the HUD shows just speed and limit, large.
- **Mirrored image**, with a switch on the HUD and in Settings.
- **Settings:** km/h or mph (distances switch to feet and miles), over-limit margin, keep the screen awake, larger text. Reduce Motion follows Android's Remove animations setting.
- **GPS signal:** a small reading at the top right, from the real accuracy of the fix.
- **Demo mode:** cycles through every kind of turn, so you can try it off the road.

## Differences from the iOS app

| | iOS | Android |
|---|---|---|
| Directions | Apple Maps (MapKit), routed inside the app | Google Maps, read from its navigation notification |
| Rerouting | No | Yes (Maps does it) |
| Look | Teal and yellow with a glow | Black, one white route line over thin roads, light numbers; day and night variants |
| Junction | A drawing of the turn type | The real junction from OpenStreetMap, next turn only |
| Font | SF Pro Rounded, SF Mono | Archivo Expanded (OFL) |
| Speed limit | One Overpass query every 12 s | Loads all limits within 1 km, matches on the phone, falls back to mirror servers |

## Why the directions work this way

Android has no built-in turn-by-turn service like Apple's MapKit. The options were a free routing server (weaker routes in Bengaluru, no traffic), routing on the phone (big map download, much more work), or Google Maps. Google Maps gives the best routes and traffic and reroutes on its own. The cost: Maps' notification only names the road, so HoloDash reads the kind of turn from its arrow picture. It draws Maps' own arrows (they ship inside the Maps app on your phone) and picks the closest match; nothing of Google's is copied into HoloDash. Distances and road names come from the text. A Google update could change either.

HoloDash asks for notification access only to read that one notification. It ignores every other notification and stores nothing.

## What's in this folder

- `app/` is the Kotlin + Jetpack Compose app: HUD, road diagrams, the Maps notification reader, speed limit lookup, setup and settings. Unit tests are in `app/src/test/`.
- `DESIGN.md` is the design system: colours, type, line weights, layout and the day and night rules.
- `docs/optics.html` is the "How it works" drawing.
- `docs/images/` holds the images for this README.
- `fonts-licences/` has the licence for the Archivo font.

## Build and install

You need the Android SDK (platform 36.1, build tools 36.1.0) and JDK 17.

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then give it notification access. Android hides that setting for apps installed outside the Play Store, so either:

- run `adb shell cmd notification allow_listener com.rishabh.holodash/com.rishabh.holodash.MapsListener`, or
- on the phone: Settings, Apps, HoloDash, the ⋮ menu, Allow restricted settings, then tap ALLOW in HoloDash.

### Try it without a car

```bash
adb shell am start -n com.rishabh.holodash/.MainActivity --ez demo true --ez noMirror true
```

- `demo` starts straight into the HUD and cycles through every turn.
- `noMirror` turns mirroring off for that run only, so it reads normally on a screen.
- `live` starts speed + limit (and Maps directions) straight away.

Debug builds also accept a fake Maps notification posted from adb, for testing without Google Maps:

```bash
adb shell "cmd notification post -t '300 m' holonav 'At the roundabout, take the 2nd exit onto MG Rd'"
```

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

They cover reading Maps' text and arrows (distances, junction types, road names), the speed limit parser and road matching, finding real junctions on saved Bengaluru streets (with Maps' distance off by up to 20% and GPS a few metres to the side), forks, roundabout exits, two-line labels, sunset times and distance formatting.

## What isn't done

- Distances are read from Maps' text in metres, kilometres, feet or miles; set Google Maps to English to be safe.
- The road diagram shows the next turn only, not the one after it.

## A note on safety

Set it up before you move and don't touch it while driving. Check the laws where you drive, because rules on screens and devices in a car differ from place to place. This is a personal project, not a navigation product, and it can be wrong.

## Credits

Speed limits and the street layout at each turn come from OpenStreetMap data, queried through the Overpass API; the test data in `app/src/test/resources/` is OpenStreetMap data too. © OpenStreetMap contributors, available under the [Open Database Licence](https://www.openstreetmap.org/copyright). Directions come from Google Maps on your phone. Font: Archivo, under the SIL Open Font Licence (copies in `fonts-licences/`).
