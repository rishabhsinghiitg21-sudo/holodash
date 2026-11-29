# HoloDash for Android

The Android version of HoloDash, my car heads-up display made from a phone and a sheet of acrylic. It does what the iOS app does, redesigned for night drives: vast black, white hairlines and light numbers, so it adds as little light as possible to a dark road. Directions come from Google Maps.

![The HUD at night: 30 km/h with no limit data, a right turn onto 100 Feet Rd in 260 metres, drawn as a ribbon of fine white lines over the junction's other roads](docs/images/hud-night-turn.png)

| Over the limit | A roundabout |
|---|---|
| ![The HUD at 54 km/h in a 50 zone, with a red OVER block, turning right onto MG Rd in 360 metres](docs/images/hud-night-over-limit.png) | ![The HUD at a roundabout, 2nd exit onto MG Rd in 120 metres, the route going clockwise round the left](docs/images/hud-night-roundabout.png) |

| Day look, keeping left | The setup screen |
|---|---|
| ![The day look with heavier lines: keep left onto Outer Ring Rd in 450 metres](docs/images/hud-day-keep-left.png) | ![The setup screen: destination search, a line saying directions come from Google Maps, and Start and Demo mode buttons](docs/images/setup.png) |

<sub>Emulator screenshots of the Galaxy Z Fold cover screen (751 x 475 dp), in demo mode with fake Maps notifications, not mirrored. All 13 junction types are in [docs/images/all-junctions.png](docs/images/all-junctions.png).</sub>

## How it works

The phone lies flat on the dashboard, screen up. An acrylic sheet on a 3D-printed mount stands over it at an angle. The screen reflects off the acrylic, so the image seems to float over the road. The reflection is flipped, so the app draws everything mirrored (you can switch that off).

There is a drawing of the rig in `docs/optics.html`. Download it and open it in a browser.

## What it does

- **Next turn:** your route drawn as a ribbon of fine lines over the junction's other roads, with the distance to it. 13 junction types, including roundabouts (with the right exit), forks and exits.
- **Day and night:** switches at sunset and sunrise where you are. Night is dimmed with the finest lines; day is full brightness with heavier lines. Auto, Day or Night in Settings.
- **Directions:** from Google Maps. Type a destination in HoloDash and Google Maps starts navigating, or start navigating in Maps yourself. HoloDash reads the next turn and its distance from Maps' navigation notification and draws them. Rerouting comes free, because Maps does it.
- **Speed:** live from GPS. Past the limit, with a margin you set, a red OVER block shows under it.
- **Speed limit:** from OpenStreetMap, shown after the speed ("54 / 50"). "--" and NO LIMIT where the map has no data.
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
| Look | Teal and yellow with a glow | Black, white hairlines, light numbers; day and night variants |
| Font | SF Pro Rounded, SF Mono | Archivo Expanded (OFL) |
| Speed limit | One Overpass query every 12 s | Loads all limits within 1 km, matches on the phone, falls back to mirror servers |

## Why the directions work this way

Android has no built-in turn-by-turn service like Apple's MapKit. The options were a free routing server (weaker routes in Bengaluru, no traffic), routing on the phone (big map download, much more work), or Google Maps. Google Maps gives the best routes and traffic and reroutes on its own. The cost: the turn type is read from Maps' English text (the iOS app does the same with Apple's text), and a Google update could change that text.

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

They cover reading Maps' text (distances, junction types, road names), the speed limit parser and road matching, roundabout exits, two-line labels, sunset times and distance formatting.

## What isn't done

- Turn types are read from English text, so set Google Maps to English.
- The road diagram shows the next turn only, not the one after it.

## A note on safety

Set it up before you move and don't touch it while driving. Check the laws where you drive, because rules on screens and devices in a car differ from place to place. This is a personal project, not a navigation product, and it can be wrong.

## Credits

Speed limits come from OpenStreetMap data, queried through the Overpass API. © OpenStreetMap contributors, available under the [Open Database Licence](https://www.openstreetmap.org/copyright). Directions come from Google Maps on your phone. Font: Archivo, under the SIL Open Font Licence (copies in `fonts-licences/`).
