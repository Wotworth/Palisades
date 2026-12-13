# PH-1 report: the app (11 Dec 2026)

**13 Dec:** the app now has two looks, and natural colours is the default. See
[PH-1-natural.md](PH-1-natural.md): its phone steps replace the ones at the end of this page, and its
settings pictures replace the two below (those show v0.1.6's page). Everything here still describes
version 1, the look you get by choosing "Tile colour".

Nothing here has run on a phone. What the session proved: the app compiles (debug and the shrunk release
build), and the unit and screenshot tests pass (see STATUS.md for the latest count). CI will prove the same once the repository exists, and
publish the signed release.

## What the app does

- **PH1-01** A standalone app, `io.github.wotworth.palisades`, that draws the tile picture for the launcher
  at the exact pixel size the launcher asks for, in Windows 10 green, with the same drawing code as the
  mockups. It follows the launcher's tile contract (wp-launcher
  `docs/tile-contract.md`, v0.9.195); see [LAUNCHER-HANDOFF.md](../LAUNCHER-HANDOFF.md). Only wp-launcher (signed
  with its release key) may read it.
- **PH1-02** Fully offline. The day's Sun path and season are worked out once per date. While the Sun is up
  in the drawn path, the tile moves on each quarter hour of the clock, then once more just after the Sun goes
  behind the cliffs (the set marker), then nothing until 00:01. About 18 short runs a day; no alarms, no
  services. The app tells the launcher when its next change is due, so Start catches up when shown even if
  Android delayed a run; it also catches up after a reboot or a clock or time-zone change.
- **ANI-01** The glide: at each quarter hour the app also draws 20 pictures of the dot easing to its new
  place (and the fall leaves drifting), and the launcher plays them over 1.5 s. The app's side is built;
  the launcher's side is requested in [LAUNCHER-HANDOFF.md](../LAUNCHER-HANDOFF.md). Until the launcher
  has it, the dot jumps.
- **PH1-03, PH1-05** No permissions of its own: no internet, location or notification permission
  (PermissionsTest). The only entries are WorkManager's own, for the scheduled updates.
- **PH1-04** Tapping the tile opens the settings page: the design (d first), solstice paths, seasonal
  touches, live updates. Every change shows at once in the preview and on Start.

## Pictures

The settings page (11 Dec 3:07 PM; preview on the default green, as on Start):

![settings](PH-1/settings.png)

With design b and everything off (live updates off: no dot, drawn once a day):

![settings off](PH-1/settings-off.png)

The provider's pictures at medium, wide and large, 3 px per epx, on a red tile colour (11 Dec, 3:07 PM). The launcher's path passes no colour, so on Start they are green:

![sizes](PH-1/provider-sizes.png)

The glide as the app draws it for the launcher, 20 Oct 4:45 → 5:00 PM, at 0, 25, 50, 75 and 100% of the
1.5 s (ease-out, so most of the move is early):

![glide](PH-1/glide-frames.png)

## What only the phone can show

These need launcher v0.9.195 or later, and a Palisades release built by CI.

1. Install the Palisades APK from its release page. Open **Palisades** from the app list: the page should
   match the settings picture above. Flip each switch and pick each design: the preview changes at once.
2. On Start, long-press an empty spot or a tile and pick **add Palisades tile** (the launcher's wording).
   It should replace the launcher's placeholder with the picture: green, today's times along the bottom,
   no separate name. Resize it to medium, wide and large; each should be sharp, with no blurring.
3. Between about noon and 4:00 PM (December), look at Start before and after a quarter hour (say 2:59 and
   3:01): the Sun dot has moved a short way along the arc. Until the launcher has its glide side, it
   jumps; afterwards, follow the glide steps at the end of LAUNCHER-HANDOFF.md.
4. Just after the Sun goes behind the cliffs (about 4:01 PM in mid-December): the dot is gone and a half-Sun
   marker sits on the cliff line.
5. Tap the tile: the Palisades page opens. Pick "Last hours", go back to Start: the tile has changed.
6. Next morning: the tile shows the new day's path and times without your opening anything.
7. Restart the phone in the afternoon: within a minute of unlocking, Start shows the current quarter hour.
8. A day later: Android Settings → Battery → Palisades should show about 0%.
