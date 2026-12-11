# Launcher handoff: the Palisades tile

## Current state (11 Dec, launcher v0.9.193)

The launcher's session built a general path for outside-app tiles instead of the interface below, and
wrote its rules in wp-launcher `docs/external-tiles.md`. The Palisades app now follows those rules
exactly: nothing more is needed in the launcher for the tile to show.

- The provider (`io.github.wotworth.palisades.tile`) is labelled "Palisades" and carries the action
  `io.github.wotworth.wplauncher.action.TILE_PROVIDER`.
- `/info`: title "Palisades", version, updated_at, next_update_at (the next quarter hour while the dot is
  shown, then just after the Sun goes behind the cliffs, then 00:01), sizes `medium,wide,large`, label 0
  (the picture carries its own line of times, so the launcher draws no name).
- `/tile?size=&w=&h=`: the finished picture, exactly w x h, opaque, square corners, on Windows 10 green
  `#10893E` (the launcher passes no colour). A `small` request gets the medium layout.
- When the picture changes, the app draws the sizes the launcher has asked for, then bumps `version` and
  calls `notifyChange(content://io.github.wotworth.palisades.tile)`. It catches up after a reboot, a clock
  change, a time-zone change and an app update.
- Only `io.github.wotworth.wplauncher` signed with the launcher's key may read it.

**Not covered by the general path:** the Sun dot's glide (ANI-01) and the tile's own colour. The picture
simply changes at each quarter hour. If Chris wants the glide later, the interface below is still served
by the app unchanged (`/state`, `/dot`, `/picture` with layers and `accent`) and can be passed to the
launcher's session as an addition to its outside-tile path.

---

## Optional later: the glide (the original handoff)

For the wp-launcher Claude Code session. Self-contained: nothing below exists in the launcher yet.
Suggested name: **Palisades tile**. Additive only: no existing tile, setting or test changes.

## What it is

Chris's new app **Palisades** (`io.github.wotworth.palisades`, repo Wotworth/Palisades) draws today's Sun
path across the western sky as seen from the Hastings-on-Hudson waterfront, down to where the Sun goes
behind the Palisades cliffs, with a Sun dot that moves every 15 minutes and seasonal trees, snow and ice.
It's fully offline. The app draws the whole picture itself, at the exact pixel size the launcher asks
for, like the clock app's map tile (`ClockTile.kt`, `content://io.github.wotworth.clock.tile/map?w=&h=`).
The launcher only shows the picture, and (step 2) glides the Sun dot when the picture changes.

Reference pictures (drawn by the app's own renderer, the same code the provider uses), in
Wotworth/Palisades `docs/reports/PH-1/`: `provider-sizes.png` (medium, wide, large at 3 px per epx on a
red tile colour, to show the picture follows the colour it's given), `glide-frames.png` (the step-2 glide, five frames over 1.5 s).

## The interface (already built in the app; use exactly these names)

Authority `io.github.wotworth.palisades.tile`.

- **Support check:** `PackageManager.resolveContentProvider("io.github.wotworth.palisades.tile", 0)`, and,
  as for the clock tile, live only while that provider's package is `io.github.wotworth.palisades` **and
  is signed with the Palisades key**:
  SHA-256 `1D39D8C22780CF450D61CACCD57EBA14D8FA28B015252B6319EDEDEFDE48F64E`
  (`hasSigningCertificate(pkg, cert, CERT_INPUT_SHA256)`). Otherwise it's a plain app tile. Manifest:
  ```xml
  <queries>
      <provider android:authorities="io.github.wotworth.palisades.tile" />
      <package android:name="io.github.wotworth.palisades" />
  </queries>
  ```
- **Picture:** `content://io.github.wotworth.palisades.tile/picture?size=<medium|wide|large>&w=<px>&h=<px>&accent=<AARRGGBB hex>&layer=<full|back|front|leaves>`,
  read with `contentResolver.openInputStream` and `BitmapFactory.decodeStream`, as the clock tile does.
  - `size`: which tile layout (the drawing differs per size; medium and large are both square).
  - `w`, `h`: the tile's exact pixel size on screen (16–2048). Draw the PNG 1:1, no scaling.
  - `accent`: the colour the tile would have as a normal tile (Chris's accent or the tile's own colour),
    opaque, e.g. `FF10893E`. Without it the app uses Windows 10 green `#10893E` (Chris, 11 Dec: green
    by default, like his solid Start tiles). The picture's sky is that colour. If Start's tiles are transparent, pass the
    accent anyway: this tile is always opaque, like the weather tile.
  - `layer`: `full` (default) is the finished picture with the Sun dot. `back`, `front` and `leaves` are
    for step 2 below.
  - The picture includes its own text line ("Behind the Palisades 4:00 · Sunset 4:27") **at the label's
    place** (Regular 12 epx, x = 8, baseline 8 above the bottom). **Draw no label** on this tile.
- **State:** `content://io.github.wotworth.palisades.tile/state`, always one row:

  | Column | Type | Meaning |
  |---|---|---|
  | `version` | integer | changes whenever the picture changes; cache pictures by it |
  | `updated_at` | integer (epoch ms) | when this version started |
  | `dot_at` | integer (epoch ms), null | the time the Sun dot shows; null when there's no dot |
  | `glide_from` | integer (epoch ms), null | where the dot was before (step 2); null: no glide |
  | `behind_at`, `sunset_at` | integer (epoch ms) | today's times (for accessibility text) |
  | `time_zone` | text | `America/New_York` (the times are the viewpoint's) |
  | `dot_radius_epx`, `dot_radius_large_epx` | real | the dot's radius (medium and wide; large) |
  | `dot_color` | integer (ARGB) | the dot's colour |
  | `glide_ms` | integer | 1500 |
  | `leaf_drift_epx` | real | 3 |
  | `medium_epx`, `wide_epx`, `large_epx` | real | 114, 232, 232 (the epx widths the drawing assumes) |
  | `halo_radius` | real | the Sun's halo radius as a multiple of the dot's radius (3.2) |
  | `halo_alpha` | real | the halo's alpha at its centre (0.55) |

- **Dot track (step 2):** `content://io.github.wotworth.palisades.tile/dot?size=<medium|wide|large>`: rows
  `t` (epoch ms), `x_epx`, `y_epx`, one a minute from `glide_from` to `dot_at` (both ends included), in the
  tile's epx from its top-left corner. No rows when there's no dot. A single row when there's no glide.
- **Changes:** the app calls `notifyChange` on `content://io.github.wotworth.palisades.tile` whenever the
  picture changes: every 15 minutes while the Sun is up in the drawn path, once just after it goes behind
  the cliffs, after midnight, and when Chris changes a setting. Register a `ContentObserver` (with
  descendants) while the launcher runs; on change, re-read `/state` and, if `version` changed, the
  picture(s). Never poll.
- **Start opened:** whenever Start becomes visible, if a Palisades tile is pinned, call on a background
  thread:
  ```kotlin
  contentResolver.call(Uri.parse("content://io.github.wotworth.palisades.tile"), "refresh", null, null)
  ```
  It brings the state up to date (Android can delay the app's scheduled updates while the phone sleeps)
  and returns a Bundle with `version`. If it differs from what's shown, re-read. It's cheap: no drawing
  happens until a picture is asked for.
- **Who may read:** the app answers only `io.github.wotworth.wplauncher` and `.preview` signed with the
  launcher's release key. Catch every exception: a failed read draws the plain app tile.
- **Tap:** start the activity action `io.github.wotworth.palisades.action.SETTINGS`, package
  `io.github.wotworth.palisades`, `FLAG_ACTIVITY_NEW_TASK`, with the normal launch animation. It opens the
  tile's settings page.

## Pinning and sizes

- Like the clock and weather tiles: **the Palisades app's own app tile is the live tile** while the signed
  provider resolves. Pin it from the app list.
- Sizes: **medium, wide, large**. Default wide. Small (55 × 55) is too small for the view: draw it as a plain
  app tile (the app's icon glyph), or don't offer small for this tile, whichever fits the code.
- While the provider doesn't resolve or isn't signed with the Palisades key: a plain app tile.

## Step 1 (required): the picture

Draw `layer=full` at the tile's pixel size with the tile's colour, inside the normal tile frame (corner,
tilt, edit mode, launch animation as any app tile). Re-read on `notifyChange` and after `refresh`.
Keep the last picture while a new one loads; never show a blank tile.

## Step 2 (Chris asked for it, 11 Dec): the gentle glide

When a new `version` arrives **while the tile is on screen** (or the first time it's drawn after a change),
and `glide_from` is not null, play this once, 1.5 s (`glide_ms`), ease-out cubic
(`1 − (1 − p)³`):

1. Draw `layer=back` (sky and paths).
2. Draw the Sun dot: first its halo, a `RadialGradient` of radius `halo_radius` × r with stops
   `dot_color` at alpha `halo_alpha` (0), alpha `halo_alpha` × 0.45 (0.35), transparent (1); then a filled
   circle, `dot_color`, radius r = `dot_radius_epx` (`dot_radius_large_epx` on large) × pixels per epx
   (tile pixel width / `wide_epx` or `medium_epx` or `large_epx`). Its position:
   `t = glide_from + (dot_at − glide_from) × eased`, then linear interpolation between the two `/dot` rows
   around `t`, in epx, times pixels per epx.
3. Draw `layer=front` (cliffs, trees, river, markers and text, on a transparent sky).
4. Draw `layer=leaves` shifted up by `leaf_drift_epx × (1 − eased)` epx (they drift down into place).
   It's empty outside the fall.

At the end, show `layer=full` (the same picture). With `glide_from` null, or animations off in Android,
or the tile off screen: just show `layer=full`. Nothing moves between refreshes. Only the four PNGs and
one circle per frame; stop the animator when done.

## Privacy rules (launcher section 6)

No new permission, no network use, no location: the launcher reads pictures and one row from another
app's provider and calls one method. The launcher's CI privacy checks should stay unchanged and pass.

## Tests for the launcher's CI

- A stand-in app like `testzune/` (e.g. `testpalisades/`) signed with CI's debug key, accepted through the
  test-cert setting the clock tile uses: a provider at `io.github.wotworth.palisades.tile` serving fixed
  PNGs for each layer, a `/state` row and `/dot` rows from SharedPreferences, a receiver to change the
  version (with and without `glide_from`) and call `notifyChange`, a counter for `refresh` calls, and an
  activity for the SETTINGS action.
- Check: pin the tile at medium, wide and large; the picture fills the tile at its exact pixel size with
  no label; a change redraws without reopening Start; returning to Start calls `refresh` once; a change
  with `glide_from` plays the glide (frames at 0, 0.5 and 1.5 s); tapping opens the SETTINGS activity;
  with the app uninstalled, or signed with another key, it's a plain app tile without crashing.
- Screenshots of the three sizes and the glide frames for Chris, next to the reference pictures.
