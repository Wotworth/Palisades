# PH-1 report 2: both looks in the app (13 Dec 2026)

Chris, 13 Dec: "Yes, looks good. Do both as you recommended. Every 15 minutes for question 3". The app
now holds both looks. Version 2 (natural colours) is the default, and it gets a new picture every
15 minutes through the day.

**Nothing here has run on a phone.** What the tests proved is listed below. What only the phone can show
is in the numbered steps at the end; they replace the steps in [PH-1.md](PH-1.md).

**Updated 13 Dec, after your answers.** Palisades runs with its battery use set to Unrestricted (your
choice), version 2's day still starts at first light, and the "Last redraw" line stays for this test and
goes afterwards. The phone steps now begin with a battery setup, steps 6 and 12 to 14 are rewritten for
it, and step 15 is new. No new build: the one to test is still v0.1.10.

## What the app does now

- **GFX-08, PH1-04** The settings page has a new first section, **look**: Natural colours (version 2) and
  Tile colour (version 1). Version 2 is the default. A phone updated from v0.1.6 moves to version 2 by
  itself, because nothing was ever chosen there. The designs, the two "show" switches and live updates
  work with both looks.
- **PH1-02** Version 2 gets a new picture on every quarter hour of the clock from first light until dark,
  one more 30 seconds after the Sun goes behind the cliffs (the set marker appears), one night picture
  when dark comes, and one just after midnight for the new day. That is 54 pictures on 11 December and 81
  on 21 June. Version 1 is as before: it changes only while its Sun dot moves, 20 and 32 times.
- **ANI-01** Version 2 glides only while the Sun is in the picture: from about 12:45 PM until the Sun goes
  behind the cliffs in mid-December (wide tile), from about 6:15 PM in late June. At its other changes the
  picture is swapped in one step. Version 1 glides at every change of its dot, as before.
- **ANI-01** In both looks a glide is one quarter-hour step. If the app missed a step (the phone was
  asleep, or Android held the app back), it catches up with one picture and no glide. Before this build
  it drew a glide across the whole gap.
- **PH1-01** A new picture is now drawn in the background and handed to the launcher when it is finished.
  Until then the launcher keeps the picture before. This is the launcher's own rule (draw first, then
  announce), and version 2 needs it: its pictures take too long to draw while Start waits.
- **PH1-04** With live updates off, version 2 shows one picture a day in mid-morning light: the cliffs
  sunlit, the path, the crossing ring and the times, no Sun.
- Version 1's pictures are unchanged: none of its committed pictures changed when re-recorded (the
  mockups, the provider's three sizes, its glide frames). Its one change in behaviour is the one-step
  rule for glides.
- The launcher needs no change ([LAUNCHER-HANDOFF.md](../LAUNCHER-HANDOFF.md), first section).

Three things I decided that you may want different:

1. **First light, not sunrise.** You chose "every 15 minutes", and the option I had offered said "from
   sunrise to the end of dusk". I start at first light (the Sun 18° below the horizon, about an hour and
   a half before sunrise in December and two hours in June), because version 2's sky brightens through
   that time just as it darkens after sunset. Starting at sunrise would leave stars on the tile under a
   bright sky. It costs 7 of December's 54 pictures and 9 of June's 81.
2. **No glide while the Sun is out of the picture.** In the fall this also means the leaves drift only
   in those afternoon hours.
3. **A line I added without asking.** The settings page's Version item ends with "Last redraw:
   20 pictures in 2.1 s." It is how the phone tells you what drawing costs there, since you can't use adb.
   It isn't in the spec. Say the word and it goes.

Your answers, 13 Dec: first light stays, and the "Last redraw" line stays for this phone test and is
removed after it.

And one conflict between the spec and Android that needs your call (spec section 0.3):

- **"Every 15 minutes" is Android's to grant.** PH1-02 asks for a redraw every 15 minutes at negligible
  battery. Android decides when an app that isn't in use may run in the background. I expect the
  quarter-hour pictures to come on time while the phone charges and for about a day after you last
  opened the Palisades page, and to thin out to a few a day after that. This comes from Android's
  documented rules, not from a test; Samsung adds rules of its own. When a picture is overdue, the tile
  catches up as you look: the launcher asks when Start appears, the app draws one picture, and the tile
  should change a second or two later, without a glide (step 13 times it). Your options:
  1. **Leave it so** (what the build does; my recommendation to start with). No extra battery. The tile
     is right a moment after you look, and it glides only when Android has let the app keep step.
  2. **Set Palisades to "Unrestricted"** in Android's settings (Apps → Palisades → Battery). Android then
     stops rationing it: pictures on time through the day, glides included, for more battery. Step 12
     would tell you how much.
  3. **Alarm-clock timing inside the app** (not built). The app would ask Android for its "Alarms &
     reminders" permission and wake itself on each quarter hour. On time without touching settings, but
     it is a new permission, the most battery of the three, and a rebuild. I would only build it if 1
     and 2 don't satisfy you.

**Your answer, 13 Dec: option 2.** You set Palisades to Unrestricted yourself, and go back to Optimized
(option 1) if step 12 shows too much battery drain. The app is unchanged. Option 2 above says "pictures
on time through the day". That was too simple. What the setting does and doesn't do, from Android's
documented rules and my reading of how Android is built, not from a test:

- It takes Palisades out of Android's rationing by how recently you opened it. The pictures should come
  on day 3 as they do on day 1.
- It doesn't make the app wake a sleeping phone. The app's timer runs when the phone is next awake. With
  the screen on, the picture should come shortly after the quarter hour; Android allows itself some slack
  with this kind of timer, and step 6 shows how much on your phone. With the phone asleep the picture can
  be later, and after a long time lying still it is drawn when you pick the phone up. So the catch-up of
  option 1 still happens now and then. It should be rarer.
- It adds no work of its own. The app does the same redraws; it is only allowed to do them on time.
- Samsung keeps lists of its own on top of this setting (the battery setup before the phone steps).

## Pictures

The settings page on the default look (11 Dec, 3:07 PM). The "Last redraw" figure in this picture is an
example: the session machine's, not a phone's. The version number is the build's, 0.1.10.

![The settings page, natural colours](PH-1-natural/settings.png)

Tile colour chosen (version 1), and "Last hours" with everything switched off (version 2's picture with
live updates off):

![The settings page, tile colour](PH-1-natural/settings-tile-colour.png)

![The settings page, last hours with the switches off](PH-1-natural/settings-off.png)

Version 2 through one day. Each picture is the one the app hands the launcher at that time, at the S25's
wide size (696 by 342 pixels):

![Natural colours through 11 December](PH-1-natural/day.png)

Version 2's glide as the app draws it for the launcher, 20 October 4:45 to 5:00 PM: the picture shown
before, then glide pictures 5, 10, 15 and 20 of 20. The last one is the new tile. The launcher plays them
over 1.5 seconds.

![The glide in natural colours](PH-1-natural/glide.png)

## What the tests proved

One run of the whole suite in the session, with pictures re-recorded, after the last change:
**65 tests, 0 failures, 0 errors, 0 skipped**. The shrunk release build builds (unsigned in the session).
CI then ran the same suite, built the release and published it as
[v0.1.10](https://github.com/Wotworth/Palisades/releases/tag/v0.1.10). I downloaded that file and
checked it: version 0.1.10, signed with the Palisades key.

What those tests show, by behaviour:

1. A new install shows version 2, and a tile left by a build without the choice moves to version 2 on
   its own (`naturalIsTheDefault`, `anOlderBuildsTileMovesToTheDefault`).
2. Version 2's pictures through a day and when the next one is due, for 11 Dec 2026 and 21 Jun 2027
   (`naturalSlotsThroughTheDay`, `naturalUpdatesFromFirstLightUntilDark`, `naturalThroughTheDay`).
3. Version 2 glides only between daytime pictures and only with the Sun in the frame
   (`naturalGlidesOnlyWhileTheSunMoves`, `naturalGlideHours`). In both looks a missed quarter hour is
   caught up with one picture and no glide, and the next step glides again
   (`noGlideAfterAMissedQuarter`, `aLongGapIsCaughtUpInOnePicture`).
4. For a glide, the 20 glide pictures and the new tile are drawn before the launcher is told. Each is
   the exact size asked for and fully opaque. The last glide picture equals the new tile pixel for pixel,
   also when the launcher asks in the other order at another size (`naturalGlidePictures`).
5. While a new picture is being drawn, the launcher is still given the old version and the old picture.
   It is told once, when the new one is ready. Several quick changes are drawn once
   (`theOldPictureStaysUntilTheNewOneIsDrawn`, `quickChangesAreDrawnOnce`).
6. Both looks come out at exactly the size asked for and fully opaque at six sizes, two of them the
   launcher's 8-column sizes (`tileAtExactSize`).
7. The app's own PNG writer gives back every pixel exactly, for both looks at two tile sizes and for five
   made-up pictures with every kind of row, and leaves see-through pictures to Android (`FastPngTest`,
   3 tests).
8. Version 1's earlier tests pass unchanged with the look set to Tile colour.
9. The app still asks for no permission of its own: no internet, location or notifications
   (`PermissionsTest`).

## What I measured (the session machine, not a phone)

Drawing time for one change of the tile on 11 Dec, 3:07 to 3:22 PM. Each range is four runs of the same
test (`redrawCosts`), one glide and one single picture per size in each run. The fourth run was the
slowest in every cell; the machine is shared, so the spread is its load as much as the code.

| Tile on the S25 | Version 2: a glide (20 pictures) | Version 2: one picture | Version 1: a glide (21 pictures) | Version 1: one picture |
|---|---|---|---|---|
| medium, 342 × 342 px | 0.86 to 1.25 s | 0.13 to 0.19 s | 0.12 to 0.17 s | 0.010 to 0.015 s |
| wide, 696 × 342 px | 2.06 to 2.32 s | 0.37 to 0.60 s | 0.26 to 0.36 s | 0.019 to 0.031 s |
| large, 696 × 696 px | 3.13 to 4.40 s | 0.52 to 0.54 s | 0.44 to 0.63 s | 0.027 to 0.048 s |

How often (from the tests, one run; the counts don't vary):

| Day | Pictures a day | First light | Night picture | Glides, medium | Glides, wide | Glides, large |
|---|---|---|---|---|---|---|
| 11 Dec 2026 | 54 | 5:32 AM | 6:15 PM | 15 (12:30 to 4:00 PM) | 14 (12:45 to 4:00 PM) | 14 (12:45 to 4:00 PM) |
| 21 Jun 2027 | 81 | 3:16 AM | 10:45 PM | 18 (3:45 to 8:00 PM) | 8 (6:15 to 8:00 PM) | 18 (3:45 to 8:00 PM) |

Other figures:

- The 20 glide pictures for the wide tile take 5,137 kB in the cache in version 2 (about 257 kB each) and
  4,050 kB in version 1 (the same in two runs). They are deleted at the next change.
- Writing a picture to its file: Android's PNG writer took 72 to 214 ms a picture; the app's own takes
  11 to 22 ms (means of 5, an earlier run in this session). That is why the app has its own.
- My arithmetic from the tables, wide tile, taking 2.1 s a glide and 0.39 s a picture: a whole day of
  version 2, with every picture on time, is about 45 seconds of drawing on one processor core of the
  session machine (14 glides and 40 single pictures in December; 8 and 73 in June). Version 1's day is
  about 4 seconds. So version 2 does roughly ten times the drawing.

## What is not proven, estimated or weak

1. Nothing has run on a phone.
2. **The phone's drawing speed is unknown.** A phone doing background work is probably slower than the
   session machine. It decides how long after the quarter hour the tile changes: with a glide, the
   2 seconds above could be several on the phone. Steps 7 and 8 measure it.
3. **Battery (PH1-02 says negligible) is an estimate.** If the phone were three times slower than the
   session machine, a day would be a bit over two minutes of one core. At a guessed 1 to 4 W for that
   core, that is roughly 0.2 to 1% of the S25's battery (about 15 Wh), plus the cost of starting the app
   54 to 81 times a day (it doesn't wake the phone for a picture: its timer waits until the phone is
   awake). Each number in that sentence is a guess. Step 12 measures it, with Unrestricted on.
4. **How often Android lets the app run is not tested** (the conflict described near the top). While
   the phone sleeps, and for an app you seldom open, Android holds scheduled runs back. Unrestricted
   should end the second of those, not the first. When a picture is late the tile is stale until you
   look: the launcher asks again when Start appears, the app draws one picture, and the tile should
   catch up a second or two later. That catching up is tested in the session; how often it will be
   needed on your phone is not. Samsung can also put apps you never open to sleep, and I can't confirm
   that Unrestricted prevents it (the battery setup below). Steps 13 to 15 show what really happens.
5. The launcher's glide was built and tested with version 1's pictures. Version 2's are about a quarter
   bigger. I expect no difference, but only the phone shows it.
6. The settings page's preview changes only when the new picture is drawn, a moment after the tap. The
   chosen look and the switches change at once.
7. Everything listed as weak in [V2-natural-colours.md](V2-natural-colours.md) still holds for version
   2's picture: colours from knowledge and not from a photo, generated rock and trees, a sky that is
   always clear, no Moon.

## What only the phone can show

You need launcher v0.9.197 or later (it plays the glide) and Palisades v0.1.10.

### Battery setup (once)

You chose to run Palisades as Unrestricted. Samsung keeps lists of its own on top of that setting, and I
can't confirm that Unrestricted keeps an app off them. Samsung's developer page says an app that hasn't
been used for about 3 days can be put to sleep (its scheduled runs restricted) and after 16 days into deep
sleep (it does nothing until you open it), and it names only its "Never sleeping apps" list as the
exception. It doesn't mention Unrestricted. Owners report that an app set to Unrestricted is no longer
offered when you try to add it to that list. That may mean Samsung already counts it as exempt, but
nobody from Samsung says so in what I found. I couldn't open Samsung's pages from the session, only
search summaries of them. Palisades is exactly an app you never open, so check once:

1. Settings → Apps → Palisades → Battery: **Unrestricted**.
2. Settings → Battery → Background usage limits. Open **Sleeping apps**, then **Deep sleeping apps**.
   Palisades should be in neither. If it is in one, remove it there.
3. Open **Never auto sleeping apps**. If Palisades is listed, you are done. If not, tap **+** and add it.
4. If **+** doesn't offer Palisades: set its Battery to Optimized (the screen of setup step 1), add it
   with **+**, set Battery back to Unrestricted, and look at the list again.
5. Tell me what you saw: was Palisades already on the list, did **+** offer it, and was it still listed
   after setup step 4?

The names are those of One UI 7 and 8; yours may differ a little ("Never sleeping apps"). Leave Power
saving off on the test days, or tell me when it was on: it can limit the processor's speed, which
changes the figures of steps 7, 8 and 12.

### The steps

1. Install Palisades v0.1.10 from its release page, over v0.1.6 if that is installed. Open **Palisades**
   from the app list. The page should match the first picture above: a **look** section on top with
   Natural colours in green, and the preview in natural colours for the time of day (at night, a dark
   sky with stars).
2. On Start, add the Palisades tile if it isn't there: press and hold an empty space and pick "add
   Palisades tile" (the launcher pins it at medium size). It shows the same scene as the preview, with
   today's times along the bottom and no separate name. Pinning Palisades from the app list doesn't do
   this: that gives an ordinary app tile with the Sun-arc icon and the name, which never shows the
   picture. Remove that one. If the green tile was already on Start, it
   should have turned to natural colours by itself after the update. If it hasn't within a minute, leave
   Start and come back, and tell me that was needed.
3. In edit mode, use the resize button to go through medium, wide and large. Each should be sharp and
   fill the tile. A size it hasn't shown before may take a moment.
4. Tap the tile: the Palisades page opens. Choose **Tile colour**. Its name turns green at once, the
   preview follows in a moment, and Start shows the green tile of v0.1.6. Leave the page and open it
   again: still Tile colour. Choose **Natural colours** again.
5. Pick each design and flip the two "show" switches. Each change shows in the preview and on Start. Put
   them back (Horizon calendar, both on).
6. **The glide.** Between 12:45 and 3:45 PM (from 12:30 on a medium tile), open Start a minute before a
   quarter hour and keep it open until the Sun has moved, or until five minutes after the quarter hour
   (scroll Start a little now and then so the screen stays on). Shortly after the quarter hour the Sun
   should slide a short way down its path in about a second and a half, then stop. Android allows itself
   some slack with the app's timer, so "shortly" may be seconds or a few minutes. Tell me roughly how
   long after the quarter hour it moved, and whether it slid or jumped.
7. Straight after step 6, tap the tile and read the last line of the page: "Last redraw: 20 pictures in
   … s." Tell me the number and the tile's size.
8. Do the same once in the morning, a few minutes after a quarter hour. The line should say "1 picture
   in … s." Tell me that number too. In the morning the picture changes without a glide, and two
   neighbouring quarter hours look nearly alike; compare 8 AM with 11 AM to see the light move.
9. About 4:01 PM: the Sun is gone and a half-Sun marker sits on the cliff line. Until about 6:15 PM the
   sky goes through sunset and dusk, a step every quarter hour. After that the tile shows the night
   picture, with stars.
10. Next morning, without opening anything: the tile shows daylight and the new day's times.
11. Turn **Live updates** off: the tile shows the cliffs in morning light with no Sun. Turn it on again.
12. After a full day with the tile on Start and Unrestricted on throughout: Android Settings → Battery →
    usage by app → Palisades. Tell me the percentage and anything else that screen says about Palisades.
    If Palisades isn't in the list, tell me that. This figure decides whether Unrestricted stays. If you
    switch back to Optimized later, read it again after a full day.
13. Leave the phone untouched for an hour or more in the afternoon, then open Start. The tile should be
    right at once, or become right within a second or two. Unrestricted doesn't wake a sleeping phone
    for each picture, so after an hour lying still the tile may have missed some: it then jumps to the
    right picture, or slides if it missed only one quarter hour. Tell me where the phone was (lying
    still, or carried), whether the tile was right at once, and if not how many seconds it took and
    whether it slid or jumped. If it stays old, tell me how long you waited.
14. Three or four days after you last opened the Palisades page (not sooner: Samsung's limit for an
    unused app is about three days), with the phone off its charger: repeat step 6 once. If the Sun
    slides as soon after the quarter hour as it did on day 1, nothing is holding the app back. If
    nothing has moved five minutes after the quarter hour, something is: look at Apps → Palisades →
    Battery and at the three lists of the battery setup, and tell me what they show. Tell me also what
    you saw at your ordinary looks at Start that afternoon: right at once, or a jump a moment later.
15. Later, and not needed for accepting the phase: about 17 days after you last opened the Palisades
    page, look at Start once in daylight. Samsung's deep sleep for an unused app starts at 16 days. If
    the tile is stale and stays stale, tell me.
