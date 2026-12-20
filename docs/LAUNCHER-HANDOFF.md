# Launcher handoff: the Palisades glide

## 20 Dec 2026: update the tile only when it is seen (a request; contract version 4)

For the wp-launcher Claude Code session, from the Palisades session. Chris asked for it on 20 Dec: "I
would like to change this so that the tile only updates when I go look at it. So I always see the
animation of the sun moving and I see the transition from day time to twilight to night time. So if
I'm on the home screen but the tile isn't in view, it doesn't update and waits until it's on the
screen."

Today (contract 3) the app makes a new version every quarter hour, and the launcher glides only if the
tile shows exactly `glide_from`. After more than one quarter hour away, or with the tile scrolled off
screen, the launcher swaps without a glide, so Chris rarely sees the Sun move. What he wants: whenever
the tile comes into view, it slides from the picture he last saw to now, through sunset, dusk and night
if they came in between. The app can draw that glide, but only if it knows which version the tile shows
and when the tile is in view. Only the launcher knows both.

### What is asked of the launcher

All of this only for a tile whose `/info` has the new optional column `on_view` = 1. Other tile apps are
unchanged.

1. **Report the tile seen.** When the tile comes on screen, call the app on the launcher's background
   thread:
   `contentResolver.call(Uri.parse("content://<authority>"), "seen", null, extras)` with `extras`:
   `shown` (long, the version the tile shows now), `size` (text), `w`, `h` (int, the tile's exact
   pixels). "Comes on screen" means: Start comes to the front with the tile on screen; Start is scrolled
   or changes page so that the tile comes into view; the screen turns on with Start in front; the tile is
   pinned or resized. While the tile stays on screen, call `seen` again at each `next_update_at`.
2. **Let the call take a few seconds.** The app may draw before it answers (20 pictures, about 1 to 4 s
   on the session machine; the phone's speed isn't known yet). Wait up to 8 s, keeping the old picture,
   and don't call again for the same tile while one call is open. Start never waits. The answer is a
   `Bundle` with `version` (long): the version now ready. If it is newer than the one shown, read
   `/info` and the pictures as for a notify, then play the glide at once if the tile is still on screen.
   (Why a call and not a notify: Android can freeze an app's process seconds after it stops serving a
   request. Drawing inside the open call keeps the process running.)
3. **Never swap such a tile while it is off screen.** A new version read while the tile isn't on screen
   (from a notify, for example a settings change) is held. When the tile comes on screen: play its glide
   if `glide_from` is the version shown, or swap if it has no glide (`glide_frames` 0). If `glide_from`
   isn't the version shown, don't swap: call `seen` (rule 1) and the app draws a glide from the version
   shown.
4. **Wait instead of swapping when Start is busy.** Scrolling, edit mode or another page: hold the glide
   and play it when Start is idle with the tile on screen. Swap only when Android's animations are off,
   or a glide picture fails to read.
5. **Glide length.** The app will send `glide_ms` from 1500 up to 5000 (already allowed) and up to 30
   glide pictures (already allowed).

The rest of contract 3 stays: draw first, then raise `version`, then notify; pictures at the exact size;
`/info` on notify.

### What Palisades does (Chris chose on 20 Dec; built 20 Dec, v0.1.13, to contract 4 as in wp-launcher ba4bcc3, section 5b)

Built as below, with these details:

- Until the launcher's first `seen` call the app keeps its quarter-hour looks (an older launcher still gets
  a tile that keeps time). From the first `seen` call on, it plans no looks and draws nothing in the
  background except after a settings change.
- The app keeps its last 8 published versions, so `shown` can be any of them. A `shown` it doesn't know
  (a picture from before the update) gets the latest picture without a glide: the launcher swaps.
- Glide length: 20 pictures in 1.5 s for a quarter hour, straight up to 30 pictures in 5 s for four hours
  or more. Version 1 (the tile colour) glides its Sun dot along today's path only; a new day swaps.
- A second `seen` that waited while the first one drew returns the first one's version.

- Set `on_view` = 1.
- On `seen`: draw a glide from the state of version `shown` to now, at the given size, raise `version`
  with `glide_from` = `shown`, and answer with the new version. If nothing has changed since `shown`,
  answer `shown` at once.
- Glide through everything in between, including sunset, dusk and night, not only while the Sun is in
  the picture. The glide lasts 1.5 s for a quarter hour and longer the longer the time away, up to
  5 s. If the version shown is from an earlier day, the glide starts from today's dark sky before
  first light.
- No drawing on a schedule in the background: the app draws only when the launcher calls `seen`.
- Notify only for a change Chris makes in the app's settings (no glide: `glide_frames` 0).
- `next_update_at`: the next quarter hour, so a tile left on screen keeps sliding every 15 minutes.

### Phone check (docs/reports/PH-1-seen.md has the steps)

Chris leaves Start on another page for an hour in the afternoon, then swipes back: the Sun should slide
from where it was an hour ago to where it is now. He does the same across sunset: the sky should pass
through dusk to night.

---

## 13 Dec 2026: version 2 (natural colours). Nothing to change in the launcher

The glide asked for below is built: launcher v0.9.197, tile contract version 3, section 5a. The rest of
this file is kept as the record of that request.

Palisades v0.1.9 added a second look, natural colours, which is its default (the build to use is v0.1.10).
It stays inside contract version 3. What the launcher will see that is new:

- **More versions a day.** A new picture every quarter hour from first light until dark, one at night and
  one after midnight: 54 a day in mid-December and 81 in late June, against 20 and 32 for the green look.
- **A glide on some of them only.** `glide_frames` is 20 while the Sun is in the picture (afternoons) and
  0 at the other changes, where the launcher swaps the picture as for any tile.
- **No glide after a missed step, in either look.** If the app's last picture is more than 22.5 minutes
  older than the new one (the phone slept, or Android held the app back), `glide_frames` is 0. Before
  v0.1.10 the app offered a glide across the whole gap.
- **Bigger glide pictures.** Each is a whole picture, as before. For the S25's wide tile they are about
  257 kB each in natural colours (5.1 MB for the 20) and about 203 kB in the green look.
- **A new version a few seconds after the quarter hour.** The app draws first and raises `version` when
  the pictures are in its cache. Until then `/info` returns the old version, also on the read the
  launcher makes when Start is shown after `next_update_at`. The notify follows when the pictures are
  ready.
- **Opaque at every size.** The green look's picture had one faintly see-through row of pixels at sizes
  that aren't a whole number of pixels to the epx (519 × 254 and 254 × 254 among them). That is fixed.

Chris's phone steps for the glide are now in docs/reports/PH-1-natural.md.

For the wp-launcher Claude Code session, from the Palisades session (12 Dec 2026). Chris asked for it:
"Let's add the glide now". Everything the app needs to do is built and tested in Wotworth/Palisades.
This file asks the launcher for one addition.

## Where things stand

The Palisades app follows the launcher's tile contract (`docs/tile-contract.md`, version 2, launcher
v0.9.195; it uses no faces and no count):
- provider `io.github.wotworth.palisades.tile`, label "Palisades", the `TILE_PROVIDER` action;
- `/info` with sizes `medium,wide,large` and `label` 0 (the picture carries its own line of times);
- `/tile` at the exact size, opaque, in Windows 10 green;
- draw first, then raise `version`, then `notifyChange`;
- catch-up after boot, clock, time-zone and app-update events.

The picture changes at each quarter hour while the Sun is up: the Sun dot moves a short way along its
arc. Today the launcher swaps the old picture for the new one, so the dot jumps. Chris picked a gentle
glide in Phase 0 (ANI-01): the dot slides to its new place in 1.5 s, fast at first and easing to a
stop. In the fall, the falling leaves drift down 3 epx at the same time.

## The idea: the app draws the glide, the launcher plays it

This keeps the contract's rule that the app draws and the launcher only shows. The launcher computes
nothing about the Sun. The app draws the in-between pictures, and the launcher shows them in order.
Any tile app could use it; Palisades is the first.

## What the app already provides (optional `/info` columns; a "contract v3" if you like)

| Column | Type | Meaning |
|---|---|---|
| `glide_frames` | integer | How many glide pictures there are for this version (Palisades: 20). 0 or missing: no glide, just swap. |
| `glide_ms` | integer | How long the glide takes (Palisades: 1500). |
| `glide_from` | integer | The `version` the glide starts from. Play the glide only if the tile is showing exactly that version now. |

- **Pictures:** `content://<authority>/tile?size=<size>&w=<px>&h=<px>&glide=<k>`, k = 1 to
  `glide_frames`, at the same exact `w` × `h` as the tile, opaque, square corners.
- Picture k belongs at time k / `glide_frames` × `glide_ms` after the glide starts. The easing is
  already in the pictures, so space them evenly. Picture `glide_frames` is the same as the new front
  picture (`/tile` without `glide`).
- The app draws them before it notifies, for every size the launcher has asked for, so reads are fast.
  An unknown k gives `FileNotFoundException`.
- The glide's sizes: each picture for the S25's wide tile is about 170 kB (all 20: 3.3 MB).

## What the launcher should do

1. On reading `/info` with a new `version` V, `glide_frames` N > 0 and `glide_from` equal to the
   version the tile is showing: read the new front picture and pictures 1 to N for the tile's current
   size, on the background thread as now. Keep showing the old picture until all of them are in.
2. Play the glide the first time the new picture would appear on a visible, idle Start:
   - right away if Start is in front with the tile on screen;
   - otherwise the next time Start is shown with the tile on screen (Chris then sees "the Sun moved
     since I last looked").
3. Playing: start from the old picture and show picture k at k/N × `glide_ms`. Crossfade from each
   picture to the next over its interval, so the move looks smooth at 20 pictures. Then show the
   front picture and free the glide pictures.
4. Swap without a glide, as today, if any of these hold:
   - `glide_frames` is 0 or missing;
   - `glide_from` doesn't match what the tile shows (for example, the phone slept through several
     quarter hours);
   - a glide picture fails to read;
   - Android's animations are off;
   - Start is in edit mode or scrolling;
   - a newer version arrives before the glide plays.
5. A glide never overlaps a flip (tiles with `faces` > 1). If both are due, the glide goes first and
   the flip timer restarts. Palisades has one face.
6. Only the tile's current size needs glide pictures. After a resize, swap without a glide until the
   next version.

## Tests for the launcher's CI

- A fake tile provider with `glide_frames` 3:
  - the launcher reads `glide=1..3` at the tile's exact size;
  - it plays only when `glide_from` matches the shown version;
  - it swaps without a glide when it doesn't match, when a picture fails, or when animations are off.
- A version without `glide_*` columns behaves exactly as today (version-2 apps are unchanged).

## Reference pictures

Wotworth/Palisades `docs/reports/PH-1/glide-frames.png` shows the glide at 0, 25, 50, 75 and 100% of its
time (20 Oct, 4:45 → 5:00 PM, wide tile on the S25). It is drawn with the same code the app uses for
the glide pictures.

## For Chris to check on the phone (once both releases exist)

1. Between about noon and 4:00 PM (December), keep Start open across a quarter hour (say 2:59 to 3:01).
   The Sun dot slides a short way along its arc in about a second and a half, then stops. It shouldn't
   jump or flicker.
2. Leave Start for a few minutes across a quarter hour, then come back. The dot slides once as Start
   appears.
3. Turn off Android's animations (Developer options → Animator duration scale → Off). The dot jumps
   instead of sliding.
4. Leave Start for over half an hour. When you come back the dot jumps to its place, because it moved
   more than one step.

The app also still serves the older `/state`, `/dot` and `/picture?layer=` paths from its first
handoff. The launcher doesn't need them.
