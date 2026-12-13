# Status

**Phase:** PH-1 released; the build to test is v0.1.6 (13 Dec,
https://github.com/Wotworth/Palisades/releases/tag/v0.1.6), signed with the Palisades key. Waiting for
Chris's phone test. PH-0 accepted 11 Dec (direction d, solstice paths, forest trees, 0.5° tree line,
gentle animation). Later builds on main draw the same tile as v0.1.6 until Chris chooses a version;
the latest is v0.1.8 (13 Dec, commit 3292ccc, CI passed), which only adds the redrawn version 2 mockups' code.

## Done

- PH-0: terrain horizon (USGS 3DEP), Sun (NOAA, checked against astropy), four directions, mockups, report.
- PH-1: tile picture provider (layers + dot track for the glide), quarter-hour updates with WorkManager,
  settings page, own signing key (not in the repo), CI workflow, launcher handoff (docs/LAUNCHER-HANDOFF.md).
- 11 Dec: forest redrawn (snow on the trees, pink and light green spring tips, full green, fall colours;
  cliffs, river, ice and leaves less cartoonish), trees at true height (Chris's choice); then lighting and
  depth beyond flat Metro (sky glow, glowing Sun, hazy backlit cliffs, glittering water) and green by default.
- 11 Dec: follows the launcher's tile rules (wp-launcher v0.9.193, docs/external-tiles.md): `/info`,
  `/tile` at the exact size, pictures drawn before each change notice, catch-up after reboot or clock and
  time-zone changes. The launcher passes no colour: the tile is green.
- 12 Dec: the glide (ANI-01, Chris: "add the glide now"): the app draws 20 glide pictures per change;
  the launcher's side (playing them) is requested in docs/LAUNCHER-HANDOFF.md.
- 12 Dec: launcher v0.9.195 makes the tile contract general (wp-launcher docs/tile-contract.md, version 2).
  Palisades needs no change; it uses no faces (flip) and no count. The launcher has no glide yet.
- 39 unit and screenshot tests pass in the session; release build (shrunk) builds. Report: docs/reports/PH-1.md.

- 13 Dec: snow more visible (whiter, fuller, drifts on the cliff top; full from 12 Dec); the wooded slope
  along the New Jersey shore at the cliffs' foot, with the seasons.
- 13 Dec: "version 1" is the green look of v0.1.6. "Version 2" (natural colours: blue sky that follows the
  Sun, the Palisades' rock, lit woods, mirroring river) is drawn as mockups only, beside version 1:
  docs/reports/V2-natural-colours.md, pictures in mockups/v2. Not in the app. 44 tests pass in the session.
- 13 Dec: version 2 redrawn so it holds up zoomed in (Chris: "blocky and cartoon like" when zoomed in):
  the land worked out in metres at true scale, 9 samples a pixel, about 12,900 separate trees, shaded and
  weathered rock. New pictures mockups/v2/v2-zoom.png and v2-zoom-before-after.png; the report has a new
  first section. Still mockups only; version 1's pictures are unchanged. 45 tests pass in the session.
  One wide picture now takes about 0.36 s to draw on the session machine (the first version 2: 0.10 s;
  version 1: 0.01 to 0.03 s). The phone was not measured.

## Next

1. Chris installs launcher v0.9.197 (it plays the glide) and Palisades v0.1.6, then runs the PH-1
   report's phone steps and the handoff's glide steps.
2. Chris chooses between version 1 and version 2 (below). Nothing is built for version 2 in the app until then.

## Open questions

- Which look (asked 13 Dec): keep version 1; switch to version 2; or both, chosen in the app's settings
  (recommended, version 2 as the default). If version 2 goes in: redraw every 15 minutes from sunrise to
  the end of dusk and once for the night (recommended), or keep today's afternoon-only updates.
  Version 2's drawing cost means the app must draw the land once per update and reuse it for the glide's
  20 pictures (report, last section); that is part of building it.
- Asked 13 Dec with the redrawn version 2: does it now hold up zoomed in, and what still looks wrong?
- Offered 13 Dec, unanswered: remove the three calendar ticks above the cliffs, or make them a setting.

## Known issues

- Nothing has run on a phone.
- Android may delay a quarter-hour update while the phone sleeps; the launcher rereads when Start is shown
  after the announced next-update time.
