# Status

**Phase:** PH-1 released as v0.1.4 (12 Dec, https://github.com/Wotworth/Palisades/releases/tag/v0.1.4),
signed with the Palisades key (checked: SHA-256 1D:39:...:F6:4E). Waiting for Chris's phone test. PH-0
accepted 11 Dec (direction d, solstice paths, forest trees, 0.5° tree line, gentle animation).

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

## Next

1. The launcher's glide side is on wp-launcher main (tile contract 3, commit e1192a4, same column and
   picture names as the app: glide_frames 20, glide_ms 1500, glide_from, &glide=k); its release is building.
2. Chris installs Palisades v0.1.4 and the launcher's glide release, then runs the PH-1 report's phone
   steps and the handoff's glide steps.

## Open questions

- None.

## Known issues

- Nothing has run on a phone.
- Android may delay a quarter-hour update while the phone sleeps; the launcher rereads when Start is shown
  after the announced next-update time.
