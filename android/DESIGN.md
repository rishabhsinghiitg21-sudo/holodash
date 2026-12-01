---
name: HoloDash
description: A phone and acrylic heads-up display, set as a Factory Records catalogue sleeve on unprinted black.
colors:
  ground: "#0A0A0A"
  ink: "#EDEDED"
  within: "#4A90A4"
  over: "#E04A2F"
  ink-label: "#929292"
  ink-limit: "#7C7C7C"
  ink-context: "#606060"
  ink-quiet: "#595959"
  ink-hairline-faint: "#2E2E2E"
  ink-selected: "#2A2A2A"
typography:
  hud-distance:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "100dp"
    fontWeight: 200
    fontVariation: "'wdth' 125"
    fontFeature: "tnum"
  hud-speed:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "50dp"
    fontWeight: 300
    fontVariation: "'wdth' 125"
    fontFeature: "tnum"
  hud-limit:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "20dp"
    fontWeight: 300
    fontVariation: "'wdth' 125"
    fontFeature: "tnum"
  hud-unit:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "16dp"
    fontWeight: 300
    fontVariation: "'wdth' 125"
  hud-label:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "11dp"
    fontWeight: 500
    letterSpacing: "3dp"
    fontVariation: "'wdth' 125"
  hud-caps-small:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "9.5dp"
    fontWeight: 500
    letterSpacing: "3dp"
    fontVariation: "'wdth' 125"
  display:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "40sp"
    fontWeight: 200
    letterSpacing: "-0.4sp"
    fontVariation: "'wdth' 125"
  title:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "22sp"
    fontWeight: 300
    fontVariation: "'wdth' 125"
  body:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "15sp"
    fontWeight: 300
    lineHeight: "22sp"
    fontVariation: "'wdth' 125"
  body-small:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "12sp"
    fontWeight: 300
    lineHeight: "18sp"
    fontVariation: "'wdth' 125"
  control:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "13sp"
    fontWeight: 400
    letterSpacing: "0.4sp"
    fontVariation: "'wdth' 125"
  label:
    fontFamily: "Archivo (wdth 125)"
    fontSize: "10.5sp"
    fontWeight: 500
    letterSpacing: "2.6sp"
    fontVariation: "'wdth' 125"
rounded:
  none: "0dp"
spacing:
  entry-gap: "8dp"
  control-gap: "12dp"
  label-gutter: "16dp"
  section-gap: "20dp"
  page-x: "40dp"
  page-y: "28dp"
  label-column: "148dp"
  touch-min: "48dp"
  row-min: "56dp"
components:
  start-button:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    typography: "{typography.control}"
    rounded: "{rounded.none}"
    padding: "0 16dp"
    height: "56dp"
  start-button-quiet:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    typography: "{typography.control}"
    rounded: "{rounded.none}"
    padding: "0 16dp"
    height: "56dp"
  segment-active:
    backgroundColor: "{colors.ink-selected}"
    textColor: "{colors.ink}"
    typography: "{typography.control}"
    rounded: "{rounded.none}"
    height: "48dp"
  segment-inactive:
    backgroundColor: "{colors.ground}"
    textColor: "{colors.ink-label}"
    typography: "{typography.control}"
    rounded: "{rounded.none}"
    height: "48dp"
  text-field:
    backgroundColor: "{colors.ground}"
    textColor: "{colors.ink}"
    typography: "{typography.body}"
    rounded: "{rounded.none}"
  state-block-within:
    backgroundColor: "{colors.within}"
    size: "24dp x 7dp"
  state-block-over:
    backgroundColor: "{colors.over}"
    size: "24dp x 7dp"
  catalog-label:
    textColor: "{colors.ink-label}"
    typography: "{typography.label}"
    width: "148dp"
---

# Design System: HoloDash

## Overview

**Creative North Star: "Factory Catalog Black"**

The HUD is set like a Factory Records catalogue sleeve: a vast unprinted black field, one white hairline drawing that owns it, and numbers set small, light and exact. It is seen as a 5 to 10% reflection off bare acrylic, mirrored, mostly at night, so the system adds the least light and the fewest marks that still answer where next, how far, how fast. The junction drawing is the hero; distance is the one large number; speed stays quiet until the red block appears.

Everything is line, type and one coded colour block. There is no fill except that block, no glow, no panel, no box around content, no rounded corner. Hierarchy is carried by intensity (full ink for the route and the readouts, about 40% for context, about 60% for labels) and by stroke weight (the route's centre line at double weight). The setup screen and the settings dialog are Material 3 components themed into the same sleeve: a caps label column on the left, content on the right, one hairline per entry.

The category's neon cyan glow HUD and Android Auto's filled turn banner are the confirmed rejections. The old teal and yellow HoloDash look is retired.

**Key Characteristics:**
- Near-black ground (#0A0A0A), never pure black, and a soft white ink (#EDEDED), never pure white.
- One drawing, one big number: the next turn and the distance.
- Intensity, not colour, makes hierarchy; colour appears only as the limit-state block.
- Archivo at width 125, weights 200 to 600, tabular figures, letterspaced caps for every label.
- Square corners everywhere, hairlines instead of surfaces.
- A fixed 751 × 475 artboard scaled to fit, drawn mirrored for the acrylic.

## Colors

A monochrome sleeve with exactly two coded colours, both reserved for the speed-limit state.

### Primary
- **Sleeve White** (ink): every hairline, the route line, all readouts at full intensity. Lower intensities are the same ink at reduced alpha on the HUD canvas, or flattened onto the ground (`ink(intensity)`) in Material screens so strokes stay opaque.

### Secondary
- **Steel Blue** (within): the state block when speed is within the limit; the "on" state tag in setup and settings. Material `tertiary`.
- **Signal Red** (over): the state block and the word OVER when speed passes the limit plus the margin; every "off" or failure state tag. Material `error`.

### Neutral
- **Unprinted Black** (ground): every background, HUD and Material alike. All Material surface and container roles map to it; there is no tonal layering.
- **Label Grey** (ink-label, ink at 0.6): HUD instruction and road lines, distance unit, catalogue labels, footers and notes, unselected segment text, chevrons.
- **Limit Grey** (ink-limit, ink at 0.5): the "/ limit" figure and the speed unit beside the speed.
- **Context Grey** (ink-context, ink at 0.38): the road skeleton at night, section rules, resting outlines, placeholders. Material `outline`.
- **Quiet Grey** (ink-quiet, ink at 0.35): GPS caps, disabled text.
- **Faint Rule** (ink-hairline-faint, ink at 0.16): inactive slider track, Material `outlineVariant`.
- **Selected Tint** (ink-selected, ink at 0.14): the only container tint, the active segment and Material containers.

### Named Rules
**The One Coded Block Rule.** Colour exists only as the limit-state block (steel blue within, signal red over) and as state tags in setup and settings. Never colour a route, a road, a number or a surface.

**The Word Beside the Block Rule.** Every state block is paired with its word: WITHIN in steel blue, OVER in signal red, NO LIMIT beside the empty outline when the map has no limit (and Off or Maps access off on the setup and settings screens). The limit state never rests on colour alone.

**The Intensity Ladder Rule.** Hierarchy is set by alpha steps of one ink: 1.0 route and readouts, 0.8 HUD move and road labels (raised 1 Dec 2026 so they read clearly through the acrylic), 0.6 other labels, 0.5 to 0.55 the limit and unit, 0.5 context roads at night, 0.35 quiet, 0.16 the HUD rule. Don't add a new grey; pick a step.

## Typography

**Display Font:** Archivo, variable, `wdth` 125 (Expanded), OFL, bundled in `res/font`
**Body Font:** the same Archivo Expanded
**Label/Mono Font:** none; labels are Archivo at weight 500 in letterspaced caps

**Character:** One wide grotesque at light weights. Big numbers go lighter as they grow (distance at 200), so size never turns into glare; small caps go heavier (500) and open up with tracking so they survive the reflection.

### Hierarchy
On the HUD, sizes are in artboard units (dp of the artboard, see Layout) and scale with it; every HUD figure uses tabular figures. Portrait values first, landscape in brackets.
- **Distance** (200, 150 [128]): the hero number under the symbol (portrait, x 56, baseline 820) or beside it (landscape, x 534, baseline 372). Unit right after it in small caps (500, 20 [18]), label alpha, 10 apart.
- **Move and road** (500, 17 [16], tracking 3.4 [3.2]): caps at label alpha 0.8, whole words up to 26 characters a line, the road on at most two lines, above the distance (last baseline 676 [250], lines 28 [24] apart). Far from the turn the move reads THEN RIGHT.
- **Limit column** (portrait, his ask 1 Dec 2026: to the right of the distance, colour readable from afar): right-aligned to x 640. The unit in small caps (500, 11, 0.55) at baseline 712; the speed (300, 64) with "/ limit" (300, 26, 0.55) beside it at baseline 768; the state block 132 × 20 at y 784 (steel blue within, signal red over, a 2-unit outline at 0.7 with no limit data); its word (500, 14, tracking 3.2) under it at baseline 830. No hairline, no separate speed row.
- **Speed block** (landscape and speed-only): speed (300, 40 in landscape at x 540, baseline 474; 150 in speed-only, centred as a group), limit beside it, unit and state block under it; every part scales with k = size / 50.
- **Small caps** (500, 9.5, tracking 3): GPS, 56 in from the right edge, baseline 78.
- **Larger HUD text** multiplies every HUD size by 1.18.

In Material screens sizes are fixed (system font scale is divided out):
- **Display** (200, 40, tracking -0.4): the HoloDash name on setup only.
- **Title** (300, 22): the Settings bar title. Title medium 16 / 400.
- **Body** (300, 15 / 22): row text. 14 / 20 and 12 / 18 for notes and footers in label grey.
- **Control** (400, 13, tracking 0.4): button and segment text, sentence case.
- **Label** (500, 10.5, tracking 2.6, uppercase): the catalogue label column and state-tag words. Material label 11 / 500 / 1.5 and 10 / 500 / 2.
- **Large value** (200, 28): the over-limit margin figure.

### Named Rules
**The Lighter As It Grows Rule.** The bigger the figure, the lighter the weight: the distance at 200, the speed at 300, labels at 500.

**The One Step Heavier By Day Rule.** The day variant adds 200 to every HUD weight, capped at 600 (200 becomes 400, 300 becomes 500, 500 becomes 600). Night never goes above 500.

**The Caps Are Spaced Rule.** Every caps string is tracked (3 on the HUD, 2.6 in Material labels). Caps are never set tight.

## Layout

**The HUD artboard.** Since 1 Dec 2026 (his pick, the Cluster, and his follow-up: portrait first on the Fold) the HUD has two fixed artboards in dp, picked by the screen's shape and scaled uniformly by min(width / W, height / H), centred; the display cutout is inset before scaling. Positions are absolute artboard coordinates.

- **Portrait, 704 × 932** (the inner screen held upright, his preference): the junction symbol on top (centre 352, 330, radius 250); below it the move and road at x 64, then one row: the distance on the left, the limit column right-aligned to x 640.
- **Landscape, 932 × 704** (the inner screen on its side, and the cover screen): the symbol (centre 330, 300, radius 170) and a text column at x 540 side by side at eye height: move and road, distance, hairline at y 412, speed block.
- GPS top right in both; the settings, search and mirror glyphs sit in the top corners outside the artboard and are never mirrored.
- The app allows every orientation (`fullUser`); the layout follows the screen.

**The Mirror Rule.** When mirroring is on (the default), the whole artboard layer is flipped horizontally (`scaleX = -1`), drawing and text together, so the reflection in the acrylic reads the right way round. The two corner controls sit outside that layer and are never mirrored. The switch lives in settings and on the top right glyph; a launch extra can turn it off for one run without changing the saved setting.

**Material screens.** A single column, max 820dp (setup) or 720dp (settings), centred, padded 40 × 28 (setup) or 24 (settings). Each entry is a 148dp caps label column with a 16dp gutter, content to its right, a hairline above, 8dp inside top and bottom, 20dp between settings sections. Notes that aren't in an entry start at the content column (148dp in). Rows are at least 56dp tall; every tap target is at least 48dp.

## Elevation & Depth

None. The system is flat black with no shadows, no tonal surfaces and no glow; all Material surface roles resolve to the ground. Depth on the HUD comes only from intensity (route at full, context at 38%) and stroke weight. The dialog is full screen on the same ground, separated by nothing but its content.

**The Unprinted Field Rule.** Nothing sits on a panel. If something needs separating, use a hairline or space, never a surface.

## Shapes

Square corners throughout (0dp): Material shape scale, buttons, text fields, segmented controls, the slider track's inner corners, the state block. Form is made of hairlines: 1dp rules and outlines in Material screens; artboard-unit strokes on the HUD. The slider is a hairline-weight track (4dp) with a 3 × 32dp bar thumb, not Material's thick round thumb.

### The junction drawing
The next turn only (his words, 1 Dec 2026: not a map). Drawn inside a circle that fades out from 60% of its radius, so it has no edge.

1. **Far** (over 250 m, or no distance): the road ahead as one straight heavy line with its arrowhead, nothing else.
2. **Near, real streets** (OpenStreetMap, RoadNetwork.kt): real topology and true angles, clean geometry. Every road at the junction is a thin straight stub at the angle it leaves (judged 25 m out), the two carriageways of a divided road merged into one. The route comes straight up, turns on one rounded corner and leaves along its exit's true angle.
3. **Roundabout:** a true circle (radius 0.3 of the symbol), each road off it a thin stub where it really leaves. The route comes straight up into the ring where you really join it, goes round clockwise (left-hand traffic) and leaves at your exit.
4. **Schematic fallback** (no streets loaded, or a U-turn): the 13 type drawings (RoadShapes.kt) scaled into the same circle, drawn the same way.
5. **The route** is one heavy stroke (9 by night, 11 by day; butt cap, round joins) ending in a filled arrowhead (2.8 × the stroke long, 3.7 × wide), always inside the fully bright part (62% of the radius). Every direction has its arrowhead, the far line too; arriving ends in a destination ring instead.
6. **The countdown:** the approach line runs from a quarter of the radius at the turn to nine tenths of it 250 m out, so the drawing shortens as you close in.
7. **Context roads:** thin strokes (2.6 by night at 0.5, 3.2 by day at 0.7).
8. A new turn lays the route down along its path in 400 ms, the arrowhead riding the tip (cut straight to the end under Remove animations).

The 7-line ribbon (until 1 Dec 2026) is retired: it was busy and hard to read at a glance.

| | Night | Day |
|---|---|---|
| Route stroke | 9 | 11 |
| Context stroke | 2.6 at 0.5 | 3.2 at 0.7 |
| Type weights | as set | +200, cap 600 |
| Screen brightness | full (Full brightness setting, on by default) | full |

**The Left-Hand Traffic Rule.** India drives on the left. Roundabouts run clockwise; in the schematic, from the south entry: 1st exit west, 2nd north, 3rd east, 4th all the way round. The U-turn goes up the left half (x 335) and comes back down the right half (x 395).

## Components

### HUD speed block
Speed, the limit beside it, the unit in small caps under it, then the state block 32 × k under the baseline: a filled 30 × 8 (× k) rectangle, steel blue within, signal red over with the word OVER 8 × k to its right in red small caps. With no limit data the block is a 1.1 outline in ink at 0.6 and the limit reads "--".

### HUD labels and copy
- The move and the road on two lines: the move in a word or two (LEFT, SLIGHT RIGHT, KEEP LEFT, EXIT RIGHT, MERGE, STRAIGHT ON, U-TURN, ARRIVE, ROUNDABOUT, 2ND EXIT), the road under it. With no usable road name, the move sits alone on the lower line.
- The road is dropped when Maps' text is an instruction (turn, keep, head, continue...) or only a side ("on the left").
- Road names in caps with short forms: ROAD → RD, STREET → ST, AVENUE → AVE, CROSS → CR, NATIONAL HIGHWAY → NH, HIGHWAY → HWY. Then whole words up to 30 characters; never squeezed, never an ellipsis.
- Distance: M rounded to 10 below 995 m, then KM to one decimal; FT in 10s below 100 and 50s above, MI to one decimal from 1000 ft.
- GPS: "GPS n" (bars) or "NO GPS".

### HUD controls
A settings gear and a double-headed mirror arrow, 18dp glyphs in white at 0.18 inside 48dp touch targets, no ripple, in the top corners. They are for setup only and nothing on the HUD is touched while driving.

### Buttons (setup)
- **Shape:** square (0dp), outlined only, transparent fill, at least 56dp tall.
- **Primary (strong):** 1dp ink outline, ink control text ("Start").
- **Quiet:** 1dp outline at context intensity ("Demo mode").
- **Inline action:** strong outline, 48dp tall, its word as a caps label ("ALLOW").

### Catalogue entry
The shared structure of setup and settings: a hairline at context intensity, then a row with the caps label in the 148dp column and the content beside it. Settings sections add a footer note in body small, label grey.

### State tag
A 24 × 7dp block in steel blue or signal red, 10dp, then its word as a caps label in the same colour. Always the pair, never the block alone.

### Inputs / Fields
Outlined text field, square, ground fill; outline at context intensity at rest, full ink when focused; ink cursor; placeholder at context intensity; trailing search glyph in ink.

### Toggles, segments, slider
- **Switch:** on = ink track, ground thumb; off = ground track, context outline, thumb at label grey. The whole row is the target.
- **Segmented choice:** square, 48dp; active = selected tint fill, ink outline and text; inactive = ground, context outline, label grey text.
- **Slider:** ink active track, faint inactive track, 3 × 32dp bar thumb, 5dp gap.

### Navigation (settings)
A full-screen dialog with system bars hidden, a ground top bar with a close glyph and the title at 22 / 300, ink. Rows lead to actions with a label-grey chevron. System Back closes it.

### App icon
The route ribbon over the road skeleton, a right turn: skeleton lines at 0.38, four 1.1 ribbon lines and a 2.2 centre line in ink. (Still the 29 Nov look; the HUD itself has moved on to one route line.)

## Do's and Don'ts

### Do:
- **Do** draw every new HUD element on both artboards (704 × 932 portrait, 932 × 704 landscape) in artboard units and let the scale fit it.
- **Do** keep the approach coming straight up into the junction, and build left-hand schematic variants by mirroring the right-hand one.
- **Do** draw the route as one heavy stroke with its arrowhead over thin straight stubs; never a ribbon.
- **Do** use the day table as a set.
- **Do** pair every signal red block with its word (OVER, Off).
- **Do** use the catalogue entry (148dp caps label, hairline, content) for any new setup or settings section.
- **Do** keep figures tabular and labels in tracked caps.

### Don't:
- **Don't** add glows, shadows, fills or panels; the only filled shapes are the state block, the route's arrowhead and the selected segment tint.
- **Don't** colour the route, the roads or any number; steel blue and signal red are for the limit state only. (1 Dec 2026: a red route when over the limit was mocked and he said no: the route always stays white.)
- **Don't** round corners.
- **Don't** set a large figure heavy; the distance stays at 200 by night.
- **Don't** shrink or ellipsize a road name; shorten it by the rule and drop whole words.
- **Don't** mirror the corner controls, and don't draw anything on the HUD that asks to be touched while driving.
- **Don't** use pure black or pure white; the ground is #0A0A0A and the ink #EDEDED.
