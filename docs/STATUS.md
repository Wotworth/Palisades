# Status

**Phase:** PH-1, Chris's phone test under way (13 Dec: he is doing the morning "Last redraw" check,
step 8, that day). Both looks are in the app (GFX-08): version 2, natural colours, is the default and
redraws every 15 minutes from first light until dark; version 1, the tile colour, draws as released in
v0.1.6. The build under test was **v0.1.10**; v0.1.11 (pushed 13 Dec) removes the dotted line and the ticks. **20 Dec: v0.1.13** (commit 3cea8b7)
makes the tile change only when it is seen (launcher contract 4): CI run 13 passed and the release exists
(https://github.com/Wotworth/Palisades/releases/tag/v0.1.13, versionName 0.1.13, signed with the Palisades
key). It needs the launcher's contract-4 release: that is **v0.9.207** (20 Dec, run 207 passed; contract 4 from
ba4bcc3 plus test fixes; signed with the key Palisades checks). **v0.1.17** adds the 2012 rock fall to
version 2 (Chris's choice 4, 20 Dec; CI run 17 passed, release https://github.com/Wotworth/Palisades/releases/tag/v0.1.17,
versionName 0.1.17, signed with the Palisades key); install it in place of v0.1.13 (v0.1.14 to v0.1.16 were mockup commits). With launcher v0.9.197, v0.1.13 keeps
the quarter-hour looks, as before. v0.1.12 is the same tile as v0.1.11 (the
mockup commit) and needn't be installed. v0.1.10's details: (13 Dec, commit 8c8d81f,
https://github.com/Wotworth/Palisades/releases/tag/v0.1.10): CI passed (65 tests) and the release exists,
signed with the Palisades key. (v0.1.9, built by CI the same day, is the same without the one-step glide
rule.) Chris tests with Palisades' battery use set to **Unrestricted** (his choice, 13 Dec). PH-0
accepted 11 Dec (direction d, solstice paths, forest trees, 0.5° tree line, gentle animation). No result
from the phone has come back yet.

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
- 13 Dec, Chris's answers (no code change, no new build): he sets Palisades' battery use to Unrestricted
  himself, "since I want glides by default", and goes back to Optimized if step 12 shows too much drain;
  version 2's day still starts at first light; the "Last redraw" line stays for the phone test and goes
  after it. The report's phone steps now start with a battery setup (Samsung's sleeping lists), steps 6
  and 12 to 14 are rewritten for Unrestricted, and step 15 (a look after 17 days) is new.

- 13 Dec, v0.1.11 (Chris, from the phone: his first picture tile on Start): the white dotted line along
  the cliff top (snow on the rock's top lip) and the three tick marks above the cliffs are removed. 65 tests
  pass in the session; only pictures changed (the ticks, and the lip in version 2).

- 20 Dec, v0.1.13: the tile changes only when it is seen (Chris's 1a, 2a, 3a; launcher contract 4,
  section 5b): `on_view` = 1, the `seen` call draws the glide from the picture shown to now (through dusk
  and night in version 2, 1.5 to 5 s, 20 to 30 pictures), a day away starts from today's dark sky, no
  background drawing after the first `seen`. Report docs/reports/PH-1-seen.md with phone steps 1 to 10.
  Session: the whole suite once (74 tests: 73 passed, the `/info` column test failed as expected and passed
  after updating, 19 of 19 in its class); 8 new tests. Two-hour glide answered in about 3.6 s here.

- 20 Dec, the outline (asked 13 Dec: contours don't match): mockups of lidar treetops, true proportions and
  both, and the 2012 rock fall, redrawn twice at Chris's word (stand out; "too simple"). Chris chose 4: the
  outline stays, the rock fall goes in as last drawn (tokens PalisadesTokens.RockFall). v0.1.17. 77 tests in
  the session: 76 passed; TileSeenTest's glide check failed on 1 pixel of 234,000 stepping back between two
  glide pictures, its tolerance set to 0.1% (DECISIONS), then that class passed 8 of 8. Screenshots changed only
  around the fall and in the version label.

## Next

0. 21 Dec: Chris saw the tile jump (no glide) after a few hours away with v0.1.17. Cause: the picture's version
   changed whenever Android restarted Palisades. **v0.1.18** fixes it and spreads long glides by the light (smooth
   dusk and dawn); report section "21 Dec" in docs/reports/PH-1-seen.md. Chris installs v0.1.18 (the first look
   swaps once), then runs that report's steps with launcher v0.9.207.
   22 Dec: v0.1.18's morning tile was right (Chris's 7:10 AM screenshot shows the dawn sky; the Sun is behind the
   viewer then). **v0.1.19** adds the real stars (SKY-01, docs/reports/PH-1-stars.md): night pictures each quarter
   hour, glides through the night turn the stars. **v0.1.20** (Chris's 2 and 3): until the Sun is in the picture
   the line starts "Sunrise 7:17" and the cliff ring is hidden. 31 Dec: Chris's photo shows the rising Sun lighting
   the cliffs from the top down; v0.1.20's tile had them evenly dull. **v0.1.21** (LIT-01, docs/reports/PH-1-sunrise.md):
   the hills' shadow from USGS elevation, the light coming down the face over about 20 minutes, pink-red sunrise
   light matched to his photo; afternoons unchanged. 89 tests pass in the session; CI run 21 passed and the release
   exists (https://github.com/Wotworth/Palisades/releases/tag/v0.1.21, versionName 0.1.21, Palisades key, shade.csv
   inside). Chris on v0.1.21: "either illuminated or not vs a drifting line". **v0.1.22**: the edge moves down the
   cliffs within a glide (lit and shaded cliffs mixed per picture), glides through it ease in and out, a picture
   every 3 minutes while the light comes down; the 9 AM wake-up glide costs 5.1 s on the session machine (was 4.2).
   90 tests pass in the session; CI run 22 passed and the release exists
   (https://github.com/Wotworth/Palisades/releases/tag/v0.1.22, versionName 0.1.22, Palisades key). Chris tests v0.1.22 next. These replace steps 6 to 8 and 13 to 15 of the older report (the quarter-hour timer
   no longer runs once the launcher calls `seen`); its other steps still apply.
1. Chris runs the phone steps at the end of docs/reports/PH-1-natural.md with launcher v0.9.197 or later
   and Palisades v0.1.10: the battery setup (5 steps), then steps 1 to 14. Step 15 comes 17 days later
   and doesn't hold up the phase.
2. From his results: the two "Last redraw" figures (steps 7 and 8) and the battery percentage (step 12)
   decide whether version 2's drawing must be made cheaper and whether Unrestricted stays; step 6 shows
   how long after the quarter hour Android runs the app's timer; steps 13 and 14 show whether the tile
   keeps time; the battery setup shows how Samsung's lists treat an Unrestricted app.
3. After the phone test: remove the "Last redraw" line (Chris, 13 Dec). A code change: a new build, and
   the version label in PhoneTest.settingsPage.
4. Only if the phone shows the tile late or stale, two things to offer Chris, each needing his yes
   (spec 0.5) and a new build:
   - a second diagnostic line (how many of the day's pictures came on time, and the longest delay);
   - exact timing while Palisades is Unrestricted. Android lets an app on the battery exemption list set
     exact timers without the "Alarms & reminders" permission (AlarmManager.canScheduleExactAlarms; from
     memory, check Android's documentation first). A timer that doesn't wake the phone would put the
     glide right on the quarter hour with the screen on, at no cost while the phone sleeps.

## Open questions

- Not confirmed, for the phone to answer: whether Samsung's Unrestricted setting alone keeps Palisades
  off its Sleeping and Deep sleeping lists (the report's battery setup, and steps 14 and 15).

- 20 Dec, only-when-seen (contract 4): built in v0.1.13 (and later builds); the launcher's side is released
  (v0.9.207, Chris confirmed its names and rules match). Waiting for the phone (docs/reports/PH-1-seen.md).
- 20 Dec, to ask Chris once v0.1.13 works: whether Palisades' battery use goes back to Optimized (no
  background drawing any more; recommended) or stays Unrestricted.

## Known issues

- No result from the phone has come back yet.
- The phone's drawing speed is unknown. On the session machine a version 2 glide for the wide tile takes
  about 2.1 s and a single picture about 0.4 s (three runs); version 1 takes 0.27 s and 0.02 s. A slower
  phone means the tile changes that much later after the quarter hour.
- Battery with version 2 is an estimate (the report, "not proven", point 3): roughly ten times version 1's
  drawing, in 54 to 81 runs a day instead of 20 to 32. Step 12 measures it with Unrestricted on.
- Unrestricted should take the app out of Android's rationing of a seldom-opened app (Android's
  documented rule, not tested). It doesn't make the app wake a sleeping phone: the timer is WorkManager's
  delayed work, which Android runs when the phone is next awake and with some slack of its own (my
  reading of Android, not tested). So a picture can still be late. The launcher asks again when Start is
  shown after the announced time; the app then draws one picture and tells it, so the tile should catch
  up a second or two after Start appears.
- Samsung can put an app that isn't opened to sleep after about 3 days (scheduled runs restricted) and
  into deep sleep after 16 (nothing runs until it is opened), with its "Never sleeping apps" list as the
  exception (Samsung's developer page, "Samsung Application Management", read on 13 Dec as search
  summaries only: the session's network doesn't reach samsung.com). Whether Unrestricted counts as an
  exception is not confirmed; owners report that an Unrestricted app isn't offered in that list's picker.
  Chris checks the lists on the phone.
- The settings page's preview follows a change only once the new picture is drawn.
- In version 2 the fall leaves drift only at the changes that glide (the Sun in the picture).
