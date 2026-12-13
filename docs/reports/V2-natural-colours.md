# Version 1 and version 2: tile colour or natural colours

13 December 2026. Chris asked what the tile would look like "if you used more accurate colors, like blue
for the sky and the real color of the Palisades", as mockups to compare, "not cartoon-y".

- **Version 1** is the look released in v0.1.6: the sky is the tile colour (green) and everything else is
  a shade of it. It is unchanged: none of its committed pictures changed when re-recorded.
- **Version 2** is new. When this page was written it was mockups only. **Since v0.1.9 (13 Dec) both
  versions are in the app**, chosen in the settings, version 2 the default: see
  [PH-1-natural.md](PH-1-natural.md).

All pictures are at the phone's real pixel size (Galaxy S25, 1 epx = 3 px) unless they say otherwise.

## Zoomed in (second pass, 13 December)

Chris, on the first version 2: "look good until I zoom in and then they look a little blocky and cartoon
like. Please polish it better so it looks good even when zoomed in". Version 2 is redrawn. Every picture
on this page is the new drawing; the first one is kept only in the "before" halves below.

![The same pieces before and after, enlarged four times](../../mockups/v2/v2-zoom-before-after.png)

![Six pieces of the phone-size tile enlarged four times](../../mockups/v2/v2-zoom.png)

What changed:

1. **True scale.** The first version 2 built the land from shapes sized in tile units: rock columns as
   flat bars, crowns as overlapping discs, evergreens as dots. Enlarged, you saw the shapes. Now every
   point of the land is worked out in metres on the real terrain (how far along the cliffs, how high up).
   At the nearest cliffs one phone pixel covers about 5 m by 2.5 m, and things are drawn at their real
   sizes: trees about 19 m tall, the rock's ribs 2 to 46 m apart.
2. **Nine samples a pixel.** Each pixel of land is the average of 3 x 3 points (water: 2 x 2), the way a
   camera's pixel averages what falls on it. Edges blend instead of stepping. A faint softness and a
   one-level grain finish it.
3. **Rock.** Ribs that bend, merge and stop instead of running the full height; clefts in shade;
   buttress flanks turned toward or away from the Sun; shadows when the light rakes across the face; rust
   weathering, dark seeps and pale scars; ledges at three levels carrying brush or snow; scree under the face.
4. **Trees.** About 12,900 separate trees on the wide tile, each with a trunk and a crown and its own
   height, lean and colour. Bare crowns are a haze of twigs you can see through; leafy crowns are lit as
   rounded masses, darker underneath; evergreens are tiered spires standing in groups; trees on the rim
   glow at their edges with the Sun behind them.
5. **Water.** The mirror image is read from the finished land and ruffled more toward you. The ice has a
   shelf along the far shore and softer floes.
6. **Dusk.** The land keeps a blue light for longer after sunset, so the snow still reads.
7. **Falling leaves** (fall, version 2 only) have a light and a dark side.

What a zoom can show: the phone's wide tile is 696 by 342 pixels. Enlarging shows those same pixels
bigger, so it goes soft. It should now look like an enlarged photograph and not like drawn shapes. The
same code draws more detail when it is asked for more pixels: the close-up sheet below is drawn at twice
the phone's size, not enlarged.

## Through one day (13 December)

![Version 1 and version 2 through the day](../../mockups/v2/v1-v2-today.png)

## The seasons

Top four rows: 75 minutes before the Sun goes behind the cliffs. Bottom four: the same days at 9:30 AM.

![Version 1 and version 2 through the seasons](../../mockups/v2/v1-v2-seasons.png)

## Close up, and the three tile sizes

![Close up at twice the phone's size](../../mockups/v2/v1-v2-closeup.png)

![Version 2 at medium, wide and large](../../mockups/v2/v2-sizes.png)

## What version 2 does

The marks are the same as version 1 (GFX-02 to GFX-05, TXT-01): today's path, the dashed solstice paths,
the three calendar ticks, the crossing ring, the Sun, the times line. Only the picture behind them differs.

| Part | Version 2 |
|---|---|
| Sky | Blue, deeper overhead and pale at the horizon; warm toward a low Sun; orange afterglow after sunset; dusk; night with stars and a faint glow from the city down the river. It follows the Sun's height. |
| Sun | A white-hot disc inside a soft glare, yellower near the horizon. It shows through the bare winter trees as it sinks. |
| Cliffs | The Palisades' grey-brown rock, ribbed like its columns, with clefts, rust weathering, dark seeps, ledges and scree, and wooded gullies between buttresses. The heights and distances are the same terrain data as version 1 (TER-05). |
| Light | The cliffs face east. In the morning the Sun is behind you and lights them; from early afternoon they are in their own shade, with the Sun in front of you. Farther cliffs are hazier. |
| Woods | Separate trees on the slope under the rock, on the ledges and along the rim: bare with stands of evergreens in winter, pink blossom and light green in spring, green in summer, fall colours by stand and by tree (SEA-01 to SEA-03, same calendar as version 1). |
| Snow and ice | Snow on the slope, the ledges and the rim, blue in shade and white in sun; a shelf of ice along the far shore and floes in midwinter. |
| River | Mirrors the sky and the cliffs, broken by ripples. Glitter only where the Sun reaches the water: the cliffs' shadow grows across the river as the Sun drops, and the glitter is gone once the Sun is behind them. |

## What I measured

- Full test suite in the session, with pictures re-recorded: 45 tests, 0 failures, 0 errors (one run).
  `git status` showed no change to any version 1 picture. Recording version 2's sheets twice gave
  identical files. The shrunk release build also builds (unsigned in the session).
- Drawing one wide picture (696 x 342 px) on the session machine, each figure the mean of 5 draws after
  3 warm-ups: version 2 took 359, 362 and 364 ms in three runs (248 kB); version 1 took 11, 23 and 27 ms
  in the same three runs (180 kB). The first version 2 took 103 ms (one run). The phone was not measured.

## What is estimated, missing or weak

1. The colours come from what I know of the place and of how sky, diabase rock and woods look in that
   light. I did not sample a photo. You see these cliffs every day: tell me what is off.
2. The skyline and its distances are measured terrain. The rock's ribs, clefts, stains and ledges and
   the place of each tree are generated, not surveyed: they are the right kind of thing at the right
   size, not the actual ones.
3. How much of the height is bare rock and how much is wooded slope is an estimate (about half each on the
   high cliffs), as in version 1. The terrain data gives the skyline, not what grows on it.
4. Heights are drawn doubled, as in version 1 (direction d), so trees and rock ribs look taller and
   slimmer than in life. Zoomed in, the bare winter woods read as fine upright streaks for that reason.
5. Version 2 now costs about 0.36 s a picture on the session machine, about 15 to 30 times version 1.
   See the last section.
6. The sky is always clear. The app has no weather (it is offline by rule). I tried thin cloud; it looked
   artificial at this size, so I removed it.
7. The stars are a fixed scatter, not the real constellations. There is no Moon.
8. The glitter can run under the times line, as in version 1.
9. Nothing here has run on a phone.

## Version 2 in the app (built 13 Dec, v0.1.9)

Chris's decision, 13 Dec: "Do both as you recommended. Every 15 minutes for question 3". The four things
this section used to list as not built are built; the details and the phone steps are in
[PH-1-natural.md](PH-1-natural.md).

1. A choice on the settings page: Natural colours (the default) or Tile colour.
2. The glide in version 2. Its light changes as well as the Sun's place, so each glide picture is a whole
   picture for its own moment. The launcher needed no change.
3. More updates: every quarter hour from first light until dark, one picture for the night.
4. The land (the slow part) is worked out twice per glide, for its first and last moments, and blended
   for the pictures between. A wide-tile glide takes about 2.1 s on the session machine.
