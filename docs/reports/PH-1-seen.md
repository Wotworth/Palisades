# PH-1 report 3: the tile changes only when it is seen (20 Dec 2026)

Chris, 20 Dec: "I would like to change this so that the tile only updates when I go look at it. So I
always see the animation of the sun moving and I see the transition from day time to twilight to night
time." His choices: 1a (draw when the tile comes into view, nothing in the background), 2a (1.5 s for a
quarter hour, longer the longer away, up to 5 s), 3a (after a day away, start from today's dark sky).

**Nothing here has run on a phone.** It needs wp-launcher with tile contract 4 (its section 5b). The
launcher's side is on its main branch (commit ba4bcc3); its release build was still running when this
was written.

## 21 Dec: the jump after hours away, fixed (v0.1.18)

Chris, 21 Dec: "I waited a few hours so I would see a long smooth animation but instead when I went to it it
just jumped to the current sun location. I'd like a smooth animation, including a smooth transition from
daylight to twilight to night time."

**Why it jumped.** Each picture has a version number, and the launcher names the one it shows when it calls.
The number was worked out partly from a value that is new each time Android starts the app (the look's
settings, through Kotlin's hashCode). While Chris was away, Android closed Palisades; when the launcher called,
the restarted app no longer recognised the picture on the tile, and its rule for a picture it doesn't recognise
is to swap with no glide. The session's Java gives the same value on every run, which is why the tests never
caught it. The version is now worked out from the settings' text, the same in every run (test
`versionIsTheSameInEveryProcess`, which pins two versions to fixed numbers).

**Smoother dusk and dawn.** The glide's 30 pictures were spread by the clock and eased, so a glide from 1 PM
into the night spent about 0.6 s on the whole sunset and the rest on unchanging night. Now they are spread by
how much the light changes: full night counts nothing, dawn and dusk (the Sun below 6 degrees) count three
times as much as the day (tokens `GLIDE_TWILIGHT_TOP_EL`, `GLIDE_TWILIGHT_WEIGHT`). The glide still eases to a
gentle stop.

![Before and now, eight of each glide's 30 pictures](PH-1-seen/glide-spacing.png)

(22 Dec, v0.1.19: full night now counts too, up to two hours' worth, because the stars turn; glides over an hour
ease in and out. The picture shows the spacing as it is now. See PH-1-stars.md.)

The first time after installing v0.1.18 the tile swaps once without a glide: the picture it shows has an
old-style number.

## What the app does now (PH1-02, ANI-01)

- `/info` says `on_view` = 1. When the tile comes on screen the launcher calls the app with the version
  it shows. If the picture due now is another, the app draws the glide from the picture shown to now at
  the tile's size, then answers; the launcher plays it. If nothing changed, it answers at once.
- The glide covers everything in between: sunset, dusk and night in version 2 (natural colours), not only
  while the Sun is in the picture. 20 pictures in 1.5 s for a quarter hour away, rising straight to 30
  pictures in 5 s for four hours or more. Two hours away: 25 pictures in 3.1 s.
- A picture from an earlier day glides from today's dark sky, a minute after midnight.
- While the tile stays on screen, the launcher calls again at the next quarter hour, so it keeps sliding.
- No drawing in the background once the launcher has called the first time: no quarter-hour looks.
  A settings change is still drawn at once and swaps in (no glide) when the tile is next on screen.
- Version 1 (the tile colour) glides its Sun dot along today's path; a new day swaps without a glide.
- The first time, the tile may swap once without a glide: the picture it shows is from before the update.

![Two glides, six of their pictures each](PH-1-seen/glides.png)

Top: seen at 3:07 PM on 11 Dec, back at 5:07 PM. Bottom: seen the day before, back at 8:30 AM. The
glide eases out (ANI-01): most of the change happens in its first part, then it settles.

## What the tests proved (session machine)

The whole suite ran once: 73 passed, and the one failure was the test listing `/info`'s columns, which
now include `on_view`; after updating it that class passed (19 of 19). New tests (TileSeenTest, 8):

- `on_view` is 1, and the next change is the next quarter hour.
- Nothing new: the same version back, no pictures drawn.
- Two hours away: a new version with `glide_from` the version shown, 25 pictures, 3133 ms, all drawn
  before the answer, the last one equal to the tile, each nearer the new picture; no notify. A second
  call for the old version returns the same new version.
- A day away: the glide starts at 12:01 AM, 30 pictures in 5 s, dark at the start, daylight at the end.
- Into the night (3:07 PM to 7:30 PM): a glide; later the same night: nothing new.
- An unknown version shown: the latest picture, no glide.
- A settings change: a new version, no glide, the launcher notified; time passing alone draws nothing.
- Version 1: the dot glides over two hours (25 pictures); the next day, no glide.

The settings-page screenshots changed only in the version label (now 0.1.13).

## What I measured (the session machine, not a phone)

The two-hour glide, 25 wide pictures at 696 x 342, answered in about 3.6 s. The launcher waits up to
8 s and still uses a later answer. The phone's time is the "Last redraw" line on the settings page.

## What is not proven

- The launcher's side: its release isn't confirmed yet, and nothing has run on the phone.
- The wait when the tile comes on screen. On the phone it may be shorter or longer than 3.6 s; a 30-picture
  morning glide draws about a fifth more.
- Whether the eased glide shows the change to dusk well enough. If it rushes, a gentler easing for long
  glides is a small change; tell me after seeing it.
- Battery: with no background drawing, Unrestricted battery use is no longer needed for the tile.

## What only the phone can show

Install the launcher release with tile contract 4 first, then Palisades v0.1.13.

1. Open Start with the Palisades tile on screen. Within a few seconds it may change once without sliding
   (its first picture from the new build). Note the time.
2. Leave Start for at least 20 minutes in daylight (open another app). Go back to Start: after a short
   wait the Sun slides from where it was to where it is now. Note roughly how long the wait was.
3. Tap the tile and read "Last redraw" at the bottom of the settings page: how many pictures and how many
   seconds. Go back.
4. In the afternoon, leave Start for an hour or two, then go back: a longer slide (about 3 s).
5. Across sunset: look at the tile before the Sun goes behind the cliffs, come back after dusk. The sky
   should pass through sunset and twilight to night as it slides.
6. Next morning, the first look: the tile slides from a dark night sky to now (5 s).
7. Leave Start open on the tile across a quarter hour (for example 2:59 to 3:01 PM, screen on): it slides
   at the quarter hour.
8. Swipe to the other Start page (or scroll the tile off screen) for 20 minutes, then back: it slides when
   it comes into view, not before.
9. Change a setting in Palisades (for example a "show" switch), then go back to Start: the tile changes
   without a slide. Put the setting back.
10. Over a normal day, check Settings → Battery for Palisades' use.

Report for each step whether it happened, the wait in step 2, and the "Last redraw" figures in step 3.
