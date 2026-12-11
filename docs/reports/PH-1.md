# PH-1 report: the app (11 Dec 2026)

Nothing here has run on a phone. What the session proved: the app compiles (debug and the shrunk release
build), and 34 unit and screenshot tests pass (the 17 from Phase 0, unchanged pictures, plus TileModelTest 7,
TileProviderTest 6, PhoneTest 3, PermissionsTest 1). CI will prove the same once the repository exists, and
publish the signed release.

## What the app does

- **PH1-01** A standalone app, `io.github.wotworth.palisades`, that draws the tile picture for the launcher
  at the exact pixel size the launcher asks for, on the launcher's accent colour, with the same drawing code
  as the mockups. Only wp-launcher (signed with its release key) may read it. The launcher side is in
  [LAUNCHER-HANDOFF.md](../LAUNCHER-HANDOFF.md), for the launcher's session.
- **PH1-02** Fully offline. The day's Sun path and season are worked out once per date. While the Sun is up
  in the drawn path, the tile moves on each quarter hour of the clock, then once more just after the Sun goes
  behind the cliffs (the set marker), then nothing until 00:01. About 18 short runs a day; no alarms, no
  services. When Start opens, the launcher asks the app to catch up in case Android delayed a run.
- **ANI-01** The launcher glides the dot from its last place to the new one over 1.5 s, and the fall leaves
  drift down 3 epx, using picture layers the app provides. The 25° leaf turn from the mockup frames is
  dropped (DECISIONS).
- **PH1-03, PH1-05** No permissions of its own: no internet, location or notification permission
  (PermissionsTest). The only entries are WorkManager's own, for the scheduled updates.
- **PH1-04** Tapping the tile opens the settings page: the design (d first), solstice paths, seasonal
  touches, live updates. Every change shows at once in the preview and on Start.

## Pictures

The settings page (11 Dec 3:07 PM; preview on the default green; on Start the launcher passes the tile's colour):

![settings](PH-1/settings.png)

With design b and everything off (live updates off: no dot, drawn once a day):

![settings off](PH-1/settings-off.png)

The provider's pictures at medium, wide and large, 3 px per epx, on a red tile colour to show it follows the colour it's given (11 Dec, 3:07 PM):

![sizes](PH-1/provider-sizes.png)

The glide as the launcher will play it, 20 Oct 4:45 → 5:00 PM, frames at 0, 25, 50, 75 and 100% of the
1.5 s (ease-out, so most of the move is early):

![glide](PH-1/glide-frames.png)

## What only the phone can show

These need the launcher's side too (handoff), and a release built by CI.

1. Install the APK from the release page. Open **Palisades** from the app list: the page should match the
   settings picture above. Flip each switch and pick each design: the preview changes at once.
2. After the launcher has its side: pin the Palisades app tile from the app list. Try medium, wide and
   large. It should be green (or the tile's colour) with today's times along the bottom, and no separate label.
3. Between about noon and 4:00 PM (December), stay on Start across a quarter hour (say 2:59 to 3:01): the
   dot glides a short way along the arc and stops. Nothing moves otherwise.
4. Just after the Sun goes behind the cliffs (about 4:01 PM in mid-December): the dot is gone and a half-Sun
   marker sits on the cliff line.
5. Tap the tile: the settings page opens. Pick "Last hours", go back to Start: the tile has changed.
6. Next morning: the tile shows the new day's path and times without your opening anything.
7. A day later: Android Settings → Battery → Palisades should show about 0%.
