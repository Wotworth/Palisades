# Palisades Sunset Tile: requirements

Chris's spec of 11 Dec 2026, with IDs. MUST unless marked SHOULD or COULD.

## 0. Rules

- 0.1 MUST/SHOULD/COULD as written. Requirement IDs go in commits and reports.
- 0.2 Every tunable value lives in `PalisadesTokens.kt`. Decisions are logged in `DECISIONS.md`.
- 0.3 Stop and ask Chris when a requirement conflicts with Android, the launcher or another requirement.
- 0.4 One phase at a time (section 8). Don't start a phase until Chris accepts the previous one on his phone.
- 0.5 No features beyond this spec without asking.

## 1. What it is

- CTX-01 A standalone Android app (own repo, own app) that feeds a tile on Chris's Windows 10 Mobile–style
  launcher (Wotworth/wp-launcher), like the Commute tile (Wotworth/Traffic). Launcher changes are additive,
  go on the launcher's main and never break existing tiles; they are written for the launcher's session,
  never made from this repo.
- CTX-02 From Hastings-on-Hudson, NY, the viewer looks west across the Hudson at the Palisades cliffs (NJ).
- CTX-03 The main feature is a graphic of today's Sun path across the western sky, as the viewer sees it,
  descending toward and behind the real cliff line. The second feature is small seasonal touches on the
  cliffs and river. Times are secondary text.

## 2. Viewpoint

- VPT-01 One config constant: Hastings-on-Hudson waterfront, about 40.995 N, 73.886 W, eye about 2 m above
  the river. Nothing else may hard-code it.

## 3. Terrain horizon

- TER-01 From USGS 3DEP elevation, 1/3 arc-second (~10 m), covering everything visible between azimuth
  170° and 320°.
- TER-02 Horizon angle for every 0.25° of azimuth in that range, including Earth curvature.
- TER-03 Saved as a small data file that ships with the app; the generating script is committed.
- TER-04 The app reads that file (no network).
- TER-05 The cliff silhouette in the graphic comes from this data, not drawn by hand.
- TER-07 (Chris, 11 Dec, Q1) A 0.5° tree line on top of the terrain counts for "behind the Palisades".

## 4. Sun

- SUN-01 Sun position computed offline with standard formulas (NOAA / Meeus), with atmospheric refraction.
  Within a minute and 0.1°.
- SUN-02 For a date: the afternoon path at 1-minute steps, official sunset time and azimuth, and "behind the
  Palisades" time and azimuth (the Sun's top edge drops below the terrain horizon).
- SUN-03 Sanity check: solstice sunset azimuths (about 238° and 302°), solstice noon elevations (about 25°
  and 72°), minutes between behind-the-Palisades and official sunset on each mockup date. Flag anything
  physically off.

## 5. The graphic

- GFX-01 A view looking west: horizontal = azimuth (south left, north right), vertical = elevation, same
  angular scale on both axes unless a direction deliberately does otherwise and says so.
- GFX-02 Today's Sun path as an arc from a start point (by direction) to where it meets the cliff line.
- GFX-03 Mark the crossing point. Either continue the path faintly below the cliff line to the flat horizon,
  or stop it at the cliffs (both shown in the mockups).
- GFX-04 While the Sun is up, a dot at its current position on the arc. After it goes behind the cliffs, no
  dot (or a set marker); the arc remains.
- GFX-05 COULD: faint June and December solstice reference paths.
- GFX-06 Plain and glanceable: no axis labels or gridlines.
- GFX-07 On the launcher's accent-colour tile background, with its font conventions (Selawik, epx). Since
  13 Dec this is version 1's look (GFX-08).
- GFX-08 (Chris, 13 Dec) Two looks, chosen in the settings. **Version 2**, natural colours, is the default:
  a sky that follows the Sun from dawn to night, and the Palisades' own rock, woods and river. **Version 1**
  is the tile colour (GFX-07). The Sun path, the marks, the times line and the seasons' calendar are the same
  in both.

## 6. Seasonal touches

- SEA-01 What really changes (Chris, 11 Dec, second request): winter, bare grey trees on the cliff top with
  snow on them, snow at the cliffs' foot, ice on the river; spring, pink and light green tips on the trees,
  then pale new green; summer, full deep-green canopy; fall, orange, red and gold canopy and a few falling
  leaves. Drawn to look professional, not like a cartoon (a continuous forest edge, muted colours, no icons).
- SEA-02 Driven by date, not weather (offline). Blend gradually by day of year. Stage dates in one config
  table (lower Hudson Valley: leaf-out late April to mid May, full canopy June to September, peak colour
  around late October, bare from mid November to April). Chris tunes them later.
- SEA-03 Small and quiet: never compete with the Sun path or make the tile busy. No constant animation. A
  one-time gentle animation on refresh is allowed only if smooth and cheap (shown as static frames).
- SEA-04 Originally: match the Weather app's seasonal decorations. Superseded by Chris's 11 Dec requests for
  a less cartoonish, more professional look (DECISIONS); nothing of the Weather app's art is used now.
- SEA-05 COULD: shift the tile's palette slightly by season (cooler in winter, warmer in fall). The mockups
  show at least one direction with it and one without.

## 6a. Animation

- ANI-01 (Chris, 11 Dec, Q2) On each refresh the Sun dot glides along the arc from its last position to the
  new one (1.5 s, ease-out); in fall the falling leaves drift down a little. Nothing moves between refreshes.
  Version 2 (13 Dec) refreshes through the whole day and glides only while the Sun is in the picture; at its
  other refreshes the picture changes in one step. In both versions a glide is one quarter-hour step: after
  a longer gap the picture changes in one step (DECISIONS). With wp-launcher's tile contract 4 (Chris,
  20 Dec) the tile changes only when it is seen: it glides from the picture last seen to now, through
  dusk and night in version 2, 1.5 s for a quarter hour up to 5 s for four hours or more; a picture from
  an earlier day glides from today's dark sky before first light (DECISIONS). Version 2's glide pictures are
  spread by how much the light changes, so dusk and dawn get most of them (Chris, 21 Dec); a glide over an
  hour eases in and out (22 Dec).
- SKY-01 (Chris, 22 Dec) MUST: version 2's night sky shows the real stars (Yale Bright Star Catalogue, to
  magnitude 4.5, a token) where they stand from the viewpoint at that moment, so the constellations change
  through the night and through the year. They come out one by one at dusk and fade at dawn, and set behind
  the cliffs. The night has a picture each quarter hour like the day, and a glide through the night shows the
  stars turning (each picture trails them back to the picture before). A glide from last night's sky into
  the morning turns the stars, then lightens into dawn. Built straight into the app at Chris's choice (option 2).
- LIT-01 (Chris, 31 Dec, with his photo of the cliffs lit from the top down just after sunrise) MUST: in
  version 2 the rising Sun lights the Palisades as it really does: first the rim's trees and the top of the
  cliffs, then down the face and the wooded slope to the river, as it climbs over the hills behind the viewer.
  Where each spot first sees the Sun comes from USGS 3DEP elevation (assets/shade.csv, made by
  tools/horizon/make_shade.py), for every Sun direction through the year. The low Sun's light is deep pink-red,
  turning orange then white as it climbs. A glide through the morning shows the light coming down: the edge
  between sun and shade moves down the cliffs picture by picture (Chris, 31 Dec: "either illuminated or not vs a
  drifting line"), and while the light comes down the picture changes every 3 minutes, not every quarter hour.

## 7. Tile and text

- TIL-01 Windows 10 Mobile sizes: medium 2x2 (114 epx), wide 4x2 (232 x 114), large 4x4 (232 x 232).
- TXT-01 Small secondary text: "Behind the Palisades 4:05 · Sunset 4:28".

## 8. Phases

- **PH-0 Mockups only.** PH0-01 terrain horizon (TER); PH0-02 Sun (SUN-01, SUN-02); PH0-03 sanity report
  (SUN-03); PH0-04 drawing code in the Commute app's UI framework (Jetpack Compose), rendered to PNG on the
  JVM with a screenshot library (Roborazzi); PH0-05 3–4 design directions (a full afternoon, b last hours,
  c seasonal, d own idea), each with the seasonal touches and the text; PH0-06 each at medium, wide and
  large; PH0-07 dates 2026-12-11 (mid-afternoon, just before, after), 2026-12-21, 2027-03-20, 2027-06-21,
  2027-09-23; PH0-08 a year strip per direction (wide tile on the 15th of each month); PH0-09 PNGs in
  /mockups with one overview per direction.
- **PH-1 After Chris picks a design.**
  - PH1-01 Standalone app feeding the chosen tile, following the Commute tile's pattern.
  - PH1-02 Fully offline. Compute the day's path and seasonal stage once after midnight. Redraw the Sun dot
    every 15 minutes while the Sun is up in the drawn window; stop after it goes behind the cliffs.
    Negligible battery use. Version 2 (Chris, 13 Dec: "Every 15 minutes"): a new picture every 15 minutes
    from first light until dark, and one for the night. Android decides when the app may run: on his
    phone Chris sets Palisades' battery use to Unrestricted (13 Dec), and when a picture is late the tile
    catches up as Start is shown (DECISIONS.md). With launcher contract 4 (20 Dec) no picture is drawn in
    the background: the launcher tells the app when the tile comes on screen, and it draws then.
  - PH1-03 No location permission; the viewpoint constant only.
  - PH1-04 Tapping the tile opens tile settings only: design variant, solstice reference paths on/off,
    seasonal touches on/off, live updates on/off. Since 13 Dec also the look (GFX-08).
  - PH1-05 No ads, no feeds, no notifications.

## 9. Open questions

- Q1 Answered 11 Dec: add a 0.5° tree line (TER-07).
- Q2 Answered 11 Dec: yes, a gentle animation (ANI-01).
- Q3 Answered 13 Dec: both looks in the app, version 2 the default (GFX-08); version 2 redraws every
  15 minutes (PH1-02).
