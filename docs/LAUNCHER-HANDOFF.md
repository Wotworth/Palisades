# Launcher handoff: the Palisades glide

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
