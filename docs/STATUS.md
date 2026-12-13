# Status

**Phase:** PH-1, waiting for Chris's phone test. Both looks are now in the app (GFX-08): version 2,
natural colours, is the default and redraws every 15 minutes from first light until dark; version 1, the
tile colour, draws as released in v0.1.6. The build to test is **v0.1.10** (13 Dec, commit 8c8d81f,
https://github.com/Wotworth/Palisades/releases/tag/v0.1.10): CI passed (65 tests) and the release exists,
signed with the Palisades key. (v0.1.9, built by CI the same day, is the same without the one-step glide
rule.) PH-0 accepted 11 Dec (direction d, solstice paths, forest trees, 0.5° tree line, gentle
animation). Nothing has run on a phone.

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
- 11 Dec: 39 unit and screenshot tests passed in the session then; release build (shrunk) built. Report: docs/reports/PH-1.md.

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

- 13 Dec: both looks in the app (Chris: "Do both as you recommended. Every 15 minutes for question 3").
  A "look" section on the settings page, version 2 the default (an update from v0.1.6 moves to it by
  itself). Version 2: a picture every quarter hour from first light until dark, one for the night, one
  after midnight (54 a day in mid-December, 81 in late June); it glides only while the Sun is in the
  picture. New pictures are drawn in the background and handed to the launcher when finished (its order:
  draw, raise the version, notify). The app's own quick PNG writer. Version 1's hairline of see-through
  pixels at sizes that aren't whole pixels to the epx is fixed. Report: docs/reports/PH-1-natural.md.
  The launcher needs no change (docs/LAUNCHER-HANDOFF.md, first section). CI built this as v0.1.9
  (63 tests).
- 13 Dec, v0.1.10: a glide is one quarter-hour step, in both looks. After a longer gap (the phone asleep,
  Android holding the app back) the app catches up with one picture and no glide. 65 tests pass in the
  session (one run of the whole suite after the last change); the release build builds.

## Next

1. Chris installs launcher v0.9.197 or later and Palisades v0.1.10, then runs the 14 phone steps at the
   end of docs/reports/PH-1-natural.md. They replace the steps in PH-1.md and include the glide.
2. From that test: the two "Last redraw" figures (steps 7 and 8) and the battery percentage (step 12)
   decide whether version 2's drawing must be made cheaper; steps 13 and 14 show how much Android holds
   the app back.

## Open questions

- Asked 13 Dec, a conflict with Android (spec 0.3): "every 15 minutes" (PH1-02) is Android's to grant.
  It rations background runs of an app that is seldom opened, so the quarter-hour pictures will probably
  thin out after about a day off the charger; the tile then catches up a moment after Start is shown,
  without a glide. Options: leave it so (built, recommended to start); Chris sets Palisades' battery use
  to "Unrestricted" in Android's settings; or the app uses alarm-clock timing (a new permission, more
  battery, not built). Not tested: phone steps 13 and 14.
- Asked 13 Dec: version 2 starts its day at first light (about an hour and a half to two hours before
  sunrise) so the tile shows dawn. Keep that (built, recommended), or start at sunrise (7 to 9 fewer
  pictures a day, night on the tile until the Sun is up)?
- Asked 13 Dec: the "Last redraw" line on the settings page is a diagnostic added without asking. Keep it
  for the phone test and remove it afterwards (recommended), remove it now, or keep it?
- Offered 13 Dec, unanswered: remove the three calendar ticks above the cliffs, or make them a setting.

## Known issues

- Nothing has run on a phone.
- The phone's drawing speed is unknown. On the session machine a version 2 glide for the wide tile takes
  about 2.1 s and a single picture about 0.4 s (three runs); version 1 takes 0.27 s and 0.02 s. A slower
  phone means the tile changes that much later after the quarter hour.
- Battery with version 2 is an estimate (the report, "not proven", point 3): roughly ten times version 1's
  drawing and 54 to 81 wake-ups a day instead of 20 to 32.
- Android holds back quarter-hour looks while the phone sleeps and for an app that is seldom opened, and
  Samsung may put such an app to sleep. The launcher asks again when Start is shown after the announced
  time; the app then draws one picture and tells it, so the tile should catch up a second or two after
  Start appears. How often that happens on the phone is unknown (first open question).
- The settings page's preview follows a change only once the new picture is drawn.
- In version 2 the fall leaves drift only at the changes that glide (the Sun in the picture).
