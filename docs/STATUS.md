# Status

**Phase:** PH-1 pushed to Wotworth/Palisades (11 Dec). CI builds and tests pass; no release yet, because
the signing secrets aren't set. PH-0 accepted 11 Dec (direction d, solstice paths, forest
trees, 0.5° tree line, gentle animation).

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

## Next

1. Chris adds the five signing secrets (README, "Signing key") and runs the workflow; CI publishes the release.
2. The session checks the run and the release.
3. Chris passes docs/LAUNCHER-HANDOFF.md to the launcher's session (the glide's launcher side).
4. Chris installs it next to the launcher and runs the PH-1 report's phone steps, then the handoff's glide steps.

## Open questions

- None.

## Known issues

- Nothing has run on a phone.
- Android may delay a quarter-hour update while the phone sleeps; the launcher rereads when Start is shown
  after the announced next-update time.
