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
- One drawing, one big number: the junction ribbon and the distance.
- Intensity, not colour, makes hierarchy; colour appears only as the limit-state block.
- Archivo at width 125, weights 200 to 600, tabular figures, letterspaced caps for every label.
- Square corners everywhere, hairlines instead of surfaces.
- A fixed 751 × 475 artboard scaled to fit, drawn mirrored for the acrylic.

## Colors

A monochrome sleeve with exactly two coded colours, both reserved for the speed-limit state.

### Primary
- **Sleeve White** (ink): every hairline, the route ribbon, all readouts at full intensity. Lower intensities are the same ink at reduced alpha on the HUD canvas, or flattened onto the ground (`ink(intensity)`) in Material screens so strokes stay opaque.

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

**The Intensity Ladder Rule.** Hierarchy is set by alpha steps of one ink: 1.0 route and readouts, 0.6 labels, 0.5 the limit, 0.38 context, 0.35 quiet, 0.18 the HUD controls. Don't add a new grey; pick a step.

## Typography

**Display Font:** Archivo, variable, `wdth` 125 (Expanded), OFL, bundled in `res/font`
**Body Font:** the same Archivo Expanded
**Label/Mono Font:** none; labels are Archivo at weight 500 in letterspaced caps

**Character:** One wide grotesque at light weights. Big numbers go lighter as they grow (distance at 200), so size never turns into glare; small caps go heavier (500) and open up with tracking so they survive the reflection.

### Hierarchy
On the HUD, sizes are in artboard units (dp of the 751 × 475 artboard) and scale with it; every HUD figure uses tabular figures.
- **Distance** (200, 100): the hero number, bottom right, right-aligned at x 709, baseline 420. Unit beside it at 16 / 300, label grey, 6 apart.
- **Speed** (300, 50): top left at x 44, baseline 96. In speed-only mode it grows to 150 at x 120, baseline 290, and every part of the speed block scales with it (k = size / 50).
- **Limit** (300, 20): "/ 80" or "/ --" beside the speed, 10 × k after it, limit grey.
- **Instruction and road** (500, 11, tracking 3): caps, label grey, right-aligned at x 709, baselines 312 and 330.
- **Small caps** (500, 9.5, tracking 3): speed unit (KM/H, 22 × k under the speed baseline), the word OVER, GPS.
- **Larger HUD text** multiplies every HUD size by 1.18.

In Material screens sizes are fixed (system font scale is divided out):
- **Display** (200, 40, tracking -0.4): the HoloDash name on setup only.
- **Title** (300, 22): the Settings bar title. Title medium 16 / 400.
- **Body** (300, 15 / 22): row text. 14 / 20 and 12 / 18 for notes and footers in label grey.
- **Control** (400, 13, tracking 0.4): button and segment text, sentence case.
- **Label** (500, 10.5, tracking 2.6, uppercase): the catalogue label column and state-tag words. Material label 11 / 500 / 1.5 and 10 / 500 / 2.
- **Large value** (200, 28): the over-limit margin figure.

### Named Rules
**The Lighter As It Grows Rule.** The bigger the figure, the lighter the weight: 100 at 200, 50 at 300, 11 and below at 500.

**The One Step Heavier By Day Rule.** The day variant adds 200 to every HUD weight, capped at 600 (200 becomes 400, 300 becomes 500, 500 becomes 600). Night never goes above 500.

**The Caps Are Spaced Rule.** Every caps string is tracked (3 on the HUD, 2.6 in Material labels). Caps are never set tight.

## Layout

**The HUD artboard.** Everything on the HUD is laid out on a fixed 751 × 475 artboard (the cover screen in landscape, in dp), scaled uniformly by min(width / 751, height / 475) and centred, so the inner screen (about 932 × 704) shows the same composition letterboxed in black. Positions are absolute artboard coordinates, not responsive rules. The display cutout is inset before scaling.

Regions on the artboard:
- Junction: centred on the approach line x 360, spanning about x 100 to 620 and y 40 to 480 (bleeding off the bottom).
- Speed block: top left, x 44.
- GPS: top right, right edge x 709, baseline 70.
- Instruction, road, distance: bottom right, right edge x 709.
- Controls: settings and mirror glyphs in the top corners, outside the artboard and never mirrored.

**The Mirror Rule.** When mirroring is on (the default), the whole artboard layer is flipped horizontally (`scaleX = -1`), drawing and text together, so the reflection in the acrylic reads the right way round. The two corner controls sit outside that layer and are never mirrored. The switch lives in settings and on the top right glyph; a launch extra can turn it off for one run without changing the saved setting.

**Material screens.** A single column, max 820dp (setup) or 720dp (settings), centred, padded 40 × 28 (setup) or 24 (settings). Each entry is a 148dp caps label column with a 16dp gutter, content to its right, a hairline above, 8dp inside top and bottom, 20dp between settings sections. Notes that aren't in an entry start at the content column (148dp in). Rows are at least 56dp tall; every tap target is at least 48dp.

## Elevation & Depth

None. The system is flat black with no shadows, no tonal surfaces and no glow; all Material surface roles resolve to the ground. Depth on the HUD comes only from intensity (route at full, context at 38%) and stroke weight. The dialog is full screen on the same ground, separated by nothing but its content.

**The Unprinted Field Rule.** Nothing sits on a panel. If something needs separating, use a hairline or space, never a surface.

## Shapes

Square corners throughout (0dp): Material shape scale, buttons, text fields, segmented controls, the slider track's inner corners, the state block. Form is made of hairlines: 1dp rules and outlines in Material screens; artboard-unit strokes on the HUD. The slider is a hairline-weight track (4dp) with a 3 × 32dp bar thumb, not Material's thick round thumb.

### The junction drawing
A schematic built from the turn type Google Maps reports, not the real street layout. All 13 junctions share one registration: the approach always comes up from the bottom on x 360, so a new turn reads as the shape changing.

1. **Skeleton.** Every road at the junction as a single line at hairline width, ink at 0.38 by night and 0.6 by day. Roundabouts add the ring (radius 58, centre y 215) in the same stroke.
2. **Ribbon.** The route, drawn over the skeleton as a stack of parallel hairlines: three pairs at ±1, ±2, ±3 × spacing either side of the path, made by stroking an ink band then a slightly narrower ground band for each pair (outermost first), butt caps, round joins. Then the centre line at double weight. Night: 7 lines. The route starts at y 446 and ends short of the skeleton's end (about y 74 or x 590), so the road continues past it.
3. **Destination** (arrive): a 12-radius ring in the centre-line stroke at the route's end.
4. **Left and right.** Left-hand junctions are the right-hand ones mirrored about x 360. Paths are rounded at the turn (quad and cubic curves), never sharp corners.

| | Night | Day |
|---|---|---|
| Hairline | 1.1 | 2.0 |
| Centre line | 2.4 | 4.0 |
| Ribbon spacing | 6 | 7 |
| Skeleton intensity | 0.38 | 0.6 |
| Type weights | as set | +200, cap 600 |
| Screen brightness | 0.35 | 1.0 |

**The Left-Hand Traffic Rule.** India drives on the left. Roundabouts run clockwise from the south entry: 1st exit west, 2nd north, 3rd east, 4th all the way round. The U-turn goes up the left half (x 335) and comes back down the right half (x 395).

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
The route ribbon over the road skeleton, a right turn: skeleton lines at 0.38, four 1.1 ribbon lines and a 2.2 centre line in ink.

## Do's and Don'ts

### Do:
- **Do** draw every new HUD element on the 751 × 475 artboard in artboard units and let the scale fit it.
- **Do** keep the approach on x 360 from the bottom for any new junction, and build left-hand variants by mirroring the right-hand one.
- **Do** draw the route as the ribbon (three hairline pairs plus a double-weight centre line) over a single-line skeleton.
- **Do** use the day table as a set: 2.0 / 4.0 / 7 strokes, skeleton at 0.6, weights +200 capped at 600, full brightness; night is 1.1 / 2.4 / 6, 0.38, 0.35 brightness.
- **Do** pair every signal red block with its word (OVER, Off).
- **Do** use the catalogue entry (148dp caps label, hairline, content) for any new setup or settings section.
- **Do** keep figures tabular and labels in tracked caps.

### Don't:
- **Don't** add glows, shadows, fills or panels; the only filled shapes are the state block and the selected segment tint.
- **Don't** colour the route, the roads or any number; steel blue and signal red are for the limit state only.
- **Don't** round corners.
- **Don't** set a large figure heavy; the distance stays at 200 by night.
- **Don't** shrink or ellipsize a road name; shorten it by the rule and drop whole words.
- **Don't** mirror the corner controls, and don't draw anything on the HUD that asks to be touched while driving.
- **Don't** use pure black or pure white; the ground is #0A0A0A and the ink #EDEDED.
