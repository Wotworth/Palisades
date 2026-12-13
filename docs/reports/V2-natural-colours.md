# Version 1 and version 2: tile colour or natural colours

13 December 2026. Chris asked what the tile would look like "if you used more accurate colors, like blue
for the sky and the real color of the Palisades", as mockups to compare, "not cartoon-y".

- **Version 1** is the look released in v0.1.6: the sky is the tile colour (green) and everything else is
  a shade of it. It is unchanged: none of its committed pictures changed when re-recorded.
- **Version 2** is new and is **mockups only**. It is not in the app, and no setting reaches it yet.

All pictures are at the phone's real pixel size (Galaxy S25, 1 epx = 3 px) unless they say otherwise.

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
| Cliffs | The Palisades' grey-brown rock in columns, with rusty patches, ledges, and wooded gullies between buttresses. The heights and distances are the same terrain data as version 1 (TER-05). |
| Light | The cliffs face east. In the morning the Sun is behind you and lights them; from early afternoon they are in their own shade, with the Sun in front of you. Farther cliffs are hazier. |
| Woods | Individual tree crowns on the slope under the rock and along the ridge: bare with evergreens in winter, pink blossom and light green in spring, green in summer, each tree its own colour in fall (SEA-01 to SEA-03, same calendar as version 1). |
| Snow and ice | Snow on the slope, the ledges and the ridge, blue in shade and white in sun; ice along the far shore in midwinter. |
| River | Mirrors the sky and the cliffs, broken by ripples. Glitter only where the Sun reaches the water: the cliffs' shadow grows across the river as the Sun drops, and the glitter is gone once the Sun is behind them. |

## What I measured

- Full test suite in the session, with pictures re-recorded: 44 tests, 0 failures (one run). `git status`
  showed no change to any version 1 picture. The shrunk release build also builds.
- Drawing one wide picture (696 x 342 px) on the session machine, mean of 5: version 1 18 ms and 180 kB;
  version 2 103 ms and 244 kB. The phone was not measured.

## What is estimated, missing or weak

1. The colours come from what I know of the place and of how sky, diabase rock and woods look in that
   light. I did not sample a photo. You see these cliffs every day: tell me what is off.
2. How much of the height is bare rock and how much is wooded slope is an estimate (about half each on the
   high cliffs), as in version 1. The terrain data gives the skyline, not what grows on it.
3. The sky is always clear. The app has no weather (it is offline by rule). I tried thin cloud; it looked
   artificial at this size, so I removed it.
4. The stars are a fixed scatter, not the real constellations. There is no Moon.
5. The glitter can run under the times line, as in version 1.
6. Nothing here has run on a phone.

## If version 2 goes into the app

It needs three things that are not built:

1. A choice in the settings page (version 1, version 2).
2. The glide's Sun drawn the version 2 way (the layers are already the same, so the launcher needs no change).
3. More updates. Version 1 only changes while the Sun's dot moves, in the afternoon. Version 2's sky also
   changes in the morning, at dusk and at night, so the tile would redraw through the whole day.

## Your decision

See the chat message, or docs/STATUS.md under Open questions.
