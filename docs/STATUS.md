# Status

**Phase:** PH-1 built in the session (11 Dec), not pushed: the Wotworth/Palisades repository doesn't exist
yet (the session can't create repositories). PH-0 accepted 11 Dec (direction d, solstice paths, forest
trees, 0.5° tree line, gentle animation).

## Done

- PH-0: terrain horizon (USGS 3DEP), Sun (NOAA, checked against astropy), four directions, mockups, report.
- PH-1: tile picture provider (layers + dot track for the glide), quarter-hour updates with WorkManager,
  settings page, own signing key (not in the repo), CI workflow, launcher handoff (docs/LAUNCHER-HANDOFF.md).
- 11 Dec: forest redrawn (snow on the trees, pink and light green spring tips, full green, fall colours;
  cliffs, river, ice and leaves less cartoonish), trees at true height (Chris's choice); then lighting and
  depth beyond flat Metro (sky glow, glowing Sun, hazy backlit cliffs, glittering water) and green by default.
- 11 Dec: follows the launcher's outside-tile rules (wp-launcher v0.9.193, docs/external-tiles.md): `/info`,
  `/tile` at the exact size, pictures drawn before each change notice, catch-up after reboot or clock and
  time-zone changes. The launcher has no glide (ANI-01) and passes no colour: the tile is green and the dot
  jumps. The glide interface stays served for later.
- 38 unit and screenshot tests pass in the session; release build (shrunk) builds. Report: docs/reports/PH-1.md.

## Next

1. Chris creates the private repo Wotworth/Palisades; push main; CI runs.
2. Chris adds the five signing secrets (README, "Signing key"); CI publishes the release.
3. Chris installs it next to launcher v0.9.193 and runs the PH-1 report's phone steps.

## Open questions

- ANI-01 glide: ask the launcher's session to add it later, or drop it (asked 11 Dec).

## Known issues

- Nothing has run on a phone.
- Android may delay a quarter-hour update while the phone sleeps; the launcher rereads when Start is shown
  after the announced next-update time.
