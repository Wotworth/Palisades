# PH-0 report: mockups (11 Dec 2026)

Nothing here runs on the phone yet: PH-0 is pictures only. What the session proved: the code compiles,
15 unit and screenshot tests pass (SunSanityTest 6, SeasonsTest 4, MockupTest 5), and the tests drew
every PNG in `/mockups` with the same drawing code Phase 1 will use (Compose, rendered by Roborazzi on the
JVM at the S25's density, 1 epx = 3 px).

## The four directions

| | Direction | One line | Overview | Year strip |
|---|---|---|---|---|
| a | Full afternoon | One fixed view from due south to the northwest all year; the whole arc from solar noon down to the cliffs, so its height and length change with the season. Cliffs are a thin strip. Path continues faintly to the flat horizon. No palette shift. | [a-overview](../../mockups/a-overview.png) | [a-year](../../mockups/a-year.png) |
| b | Last hours | Zoomed on the last ~3 hours, following today's crossing point, so the cliffs and seasonal touches are large; the slope of the descent shows the season. Path stops at the cliffs. Seasonal palette shift. | [b-overview](../../mockups/b-overview.png) | [b-year](../../mockups/b-year.png) |
| c | Seasonal | a plus faint dashed June and December paths, so today's arc reads against the year's range. No palette shift. | [c-overview](../../mockups/c-overview.png) | [c-year](../../mockups/c-year.png) |
| d | Horizon calendar (my idea; Chris's pick) | One fixed view, 200–314°, of the whole stretch of cliffs where the Sun goes down through the year, with the June and December paths; the crossing point walks along the cliff line between small marks for December, the equinoxes and June, like a calendar. Heights drawn x2 (says so) so the cliffs read. Path stops at the cliffs. Seasonal palette shift. | [d-overview](../../mockups/d-overview.png) | [d-year](../../mockups/d-year.png) |

Also: [path-endings.png](../../mockups/path-endings.png) (stop at the cliffs vs continue faintly, a and b
side by side) and [horizon-profile.png](../../mockups/horizon-profile.png) (the terrain horizon itself).

![a](../../mockups/a-overview.png)
![b](../../mockups/b-overview.png)
![c](../../mockups/c-overview.png)
![d](../../mockups/d-overview.png)

Single tiles: `mockups/<a|b|c|d>/<date>-<medium|wide|large>.png`. On 11 Dec: `a-afternoon` (3:00 PM, Sun
dot on the arc), `b-before` (3 minutes before it goes behind the cliffs, half hidden), `c-after` (10
minutes after: no dot, a half-Sun set marker on the cliff line). Other dates: 1 hour before it goes behind
the cliffs.

What to look for:
- a and c: honest scale, but the cliffs are only 2–5 epx tall, so the seasonal touches are specks. The wide
  tile can't fit June's arc (72.5° at noon) and cuts it above about 54°.
- b: the cliffs and touches are large; the window moves with the season, so the seasons show in the slope
  of the descent and the scene, not in where the Sun sets.
- d: the date reads from where on the cliffs the Sun goes down; the arc is steeper than real (x2 heights).
- Medium tiles have room only for "4:02 · 4:27" (behind the Palisades · sunset).

## Sanity check (SUN-03)

Viewpoint 40.995 N, 73.886 W, eye 2 m above the river. Times Eastern.

Since Chris's answer (11 Dec), "behind the Palisades" includes a 0.5° tree line on top of the terrain
(TER-07); the previous bare-earth times were 1.7 to 3.5 minutes later.

| Date | Noon elevation | Official sunset | Sunset azimuth | Behind the Palisades (cliffs + 0.5° trees) | Azimuth there | Minutes earlier |
|---|---|---|---|---|---|---|
| 2026-12-11 | 26.00° | 4:27 PM | 239.6° | 4:00 PM | 235.2° | 26.4 |
| 2026-12-21 | 25.60° | 4:30 PM | 239.1° | 4:03 PM | 234.6° | 26.7 |
| 2027-03-20 | 48.96° | 7:07 PM | 270.8° | 6:34 PM | 265.3° | 33.5 |
| 2027-06-21 | 72.45° | 8:31 PM | 302.7° | 8:07 PM | 298.8° | 24.1 |
| 2027-09-23 | 48.84° | 6:51 PM | 270.4° | 6:18 PM | 264.9° | 33.1 |

(The tile rounds down to the minute, as clocks do: 4:02:44 shows as 4:02.) Through 2027 the gap is 22.9 to
34.5 minutes: fewest on 1 Jun, most on 26 Mar. Full table with seconds: [PH-0-numbers.md](PH-0-numbers.md).

- Expected solstice sunset azimuths ~238° and ~302°: got **239.1°** and **302.7°**. Expected noon
  elevations ~25° and ~72°: got **25.6°** and **72.45°** (90 − 41.0 ∓ 23.44 = 25.6 and 72.4).
- Independent check against astropy (tools/horizon/xcheck_sun.py): 20 instants (noon, noon + 2 h,
  behind the cliffs, sunset on each date), largest difference **0.013°** in azimuth and **0.008°** in
  elevation; the spec allows 0.1°.
- The gap is largest at the equinoxes because the Sun sets behind the highest part of the cliffs (5.4°
  above flat, opposite Hastings at 1.6 km) and smallest in summer, when it sets further north where the
  skyline is lower (3.1°) and the Sun drops more steeply. That's physically right.

Flags (nothing looks wrong, but worth knowing):
1. **Bare earth.** USGS 3DEP has no trees or buildings. Chris chose (Q1) to add a 0.5° tree line all
   year; it is in the times above and the drawn trees are that tall.
2. **The viewpoint is on the bank.** 40.995, −73.886 is on the water's edge: the ground there is 1.8 m and
   the river 1.4 m below sea level (USGS flattens rivers). I kept the eye 2 m above the river and ignored the
   first 100 m. Standing on the bank instead would lower the cliff angles by at most 0.11°.
3. **South of 210°** the skyline is the east bank and, at 195–200°, open water straight down the Hudson
   (Manhattan's buildings are not in the data). The Sun never goes down there, so it only shapes the left
   edge of directions a and c.

## Terrain horizon (TER)

`tools/horizon/make_horizon.py` reads the four USGS 1/3 arc-second tiles around Hastings in windows
(no 1.6 GB download), marches out 40 km along each azimuth from 170° to 320° every 0.25° (601 rays,
5 m steps), and keeps the highest angle with curvature and standard refraction. Result:
`app/src/main/assets/horizon.csv` (14 KB, with the distance and height of the point that sets each angle).
The cliffs opposite Hastings stand 3.1–5.6° above flat, set by the cliff top 1.6–2.9 km away at
130–160 m.

![horizon](../../mockups/horizon-profile.png)

## Seasonal touches (SEA)

Studied the Weather app (Season.kt, CardDrawable, scene_*.xml): flat vector shapes in saturated seasonal
colours, mixed by date. Its corner scenes are too big for a cliff top 2–30 epx tall, so here: small bare
grey trees (a trunk and a fan of twigs), canopy blobs that fill in pale spring green, deepen to summer
green, turn the Weather app's maple-leaf colours, then drop; a thin snow line and a few snow streaks on
ledges near the top; ice floes on the river; and in fall a few of the Weather app's maple leaves (its exact
leaf path). Every channel blends by day of year from one table (`PalisadesTokens.Stages`), never
switched on a date. No animation was made (SEA-03 allows a one-time one; Q2).

## Chris's pick (11 Dec)

Direction **d** with the June and December reference paths, the path stopping at the cliffs. d's frame
now starts at 200° instead of 226°, so December's whole afternoon fits, and today's arc starts at solar
noon like the reference paths. [d-overview](../../mockups/d-overview.png),
[d-year](../../mockups/d-year.png). See also [how-to-read.png](../../mockups/how-to-read.png).

Then (Chris, 11 Dec): trees less cartoonish, redrawn as a distant forest
([d-seasons-closeup](../../mockups/d-seasons-closeup.png)); a 0.5° tree line (Q1); and the gentle refresh
animation (Q2): the Sun glides along the arc from its last spot to the new one in 1.5 s, and in fall the
leaves drift down a little ([d-animation-frames](../../mockups/d-animation-frames.png)). Chris approved d
for Phase 1.
