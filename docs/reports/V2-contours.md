# Version 2: the cliffs' outline and the 2012 rock fall (mockups, 20 Dec 2026)

Chris, 20 Dec: "when I compare the contours of the Palisades and the trees with real life they aren't
entirely consistent", and "There was a rock fall on the Palisades years ago but I don't see it in these
mockups". **Mockups only: nothing here is in the app yet.** All pictures are the wide tile at the S25's
size, 20 Dec 2026, drawn in the session.

## What the outline is made of now

- **The rock's skyline** is real: USGS 3DEP elevation (about 10 m grid), seen from the viewpoint.
- **The trees on top** are made up: an even band about 19 m tall with random variation.
- **The whole scene is drawn twice as tall as it is wide** (design d's "larger cliffs", chosen 11 Dec),
  so every rise and dip looks twice as steep as from the waterfront.

## What the lidar says about the trees

USGS lidar covers the cliffs: New Jersey's 2014 survey and the 2022 survey of Rockland County. From about
43 million points along the cliffs I took the highest return in each quarter degree of view, beyond 1 km
and west of the river. Its ground agrees with the elevation data's skyline (median difference 0.03°).
Above that skyline the trees stand a median 0.50° (the drawn band's height), but from 0.21° to 0.70°
(10th to 90th percentile, 457 directions), up to 0.92°. Two single directions 7 to 9 km south that would
be 350 to 400 m tall are stray returns and were left out (capped at 40 m, then de-spiked). Scripts and
the result: tools/horizon/lidar_*.py and tools/horizon/canopy.csv.

## The three options

![The outline as now, and the three options](../../mockups/v2/contour-options.png)

1. **Real treetops.** The trees along the rim as tall as the lidar measured there. The change is local:
   lower stretches and taller ones, not a different average.
2. **True proportions.** No 2x stretch: the cliffs and the Sun's path half as tall.
3. **Both.**

## The 2012 rock fall

On 12 May 2012 a column of rock of about 10,000 tons fell from the cliff about 100 feet south of the State
Line Lookout refreshment stand, leaving a pale beige scar on the dark cliff and a fan of broken boulders
over the slope and the Shore Trail (Lamont-Doherty Earth Observatory's accounts). The 2014 lidar shows its
fan: a strip of slope two to three times barer than either side, at 245.8° to 247.6° from the viewpoint,
1.7 to 1.8 km away, from about 15 m up to the foot of the cliff. That is where it is drawn. Its colours are
from the published descriptions, not a photo.

![The rock fall, 6x closer, at 10 AM and 2:30 PM](../../mockups/v2/rock-fall.png)

In the afternoon the cliff face is in its own shadow and seen through 1.8 km of air, so the scar is faint
there; in the morning sun it shows plainly. On the tile it is about 6 pixels wide.

A rock fall in January 2026 closed the Giant Stairs section of the Shore Trail near State Line Lookout. Its
exact place isn't in what I found, and no lidar after it covers New Jersey, so it isn't drawn.

## The rock fall drawn to stand out, in each season (20 Dec)

Chris, on the first version: "I don't see a difference between rock fall and no rock fall. Do you?" It was
barely there: the fan's pale grey matched the snowy trees around it, and the scar was in shade by the
afternoon. His pick, "a mock up of 1 in each of the four seasons": the fan is now a cone of bare boulders,
narrow at the cliff's foot and spreading down the slope to about the 2014 lidar's width (1.8 degrees, about
55 m), with no trees on it and dark gaps between the boulders. The scar on the face is pale and fresh, with
ragged edges. Both stay true to the lidar's size: on the wide tile the fall is about 11 pixels across.

![The rock fall in winter, spring, summer and fall, 10 AM: without, with, and the whole tile](../../mockups/v2/rock-fall-seasons.png)

It stands out clearly against green and against fall colour. In winter, snow on the boulders makes it
close to the snowy trees again, though the gaps between the boulders keep it a little darker and blockier.
The first mockup above (rock-fall.png) is now drawn the new way too.

## The rock fall with more detail (20 Dec, later)

Chris: "It looks like a single vertical column right now and is therefore too simple." Redrawn:

- **Its true shape.** The picture stretches heights 2x, so the fall drawn at its true width looked twice as
  narrow as it is: a column. It is now drawn 2x as wide too (about 110 m at the toe), its true shape rather
  than its true width.
- **The scar** is set back into the face column by column. Each column broke at its own height, so the top
  is stepped and highest in the middle; its sides wander, and one column still stands inside. Each fresh
  column has its own pale shade (buff, grey, iron-orange) and the joints it split along; the steps between
  them catch the light or the shade.
- **The cone** starts at the scar's foot as wide as the scar and spreads down to the shore in lobes where the
  rocks ran farther. Small fragments near the cliff, big boulders at the toe; grooves where the rocks ran down;
  lit on its sunward side; an island of trees that stood; trees thinned and broken along its edges. In winter
  snow lies on the boulders with dark gaps between them. It shows in the river's reflection.

![The rock fall in the four seasons, at tile size](../../mockups/v2/rock-fall-seasons.png)

At tile size (above) it reads as a pale scar over a pale cone, about 7 pixels wide at the scar and 14 at the
toe. The detail shows when the picture is drawn bigger (below, 4x): more than the tile itself can show.

![The rock fall drawn 4x as big, summer and winter](../../mockups/v2/rock-fall-detail.png)

## Before and after the lidar treetops (20 Dec)

Chris: "Keep the rock fall like this. Can you show me before and after lidar?" Both with the rock fall. The
4x views trace both tree lines (white before, yellow after) on the after picture, found exactly by drawing
the same picture once more with a magenta sky. The blip at the Sun's ring is the ring, not the trees.

![Before and after the lidar treetops, December afternoon and July morning](../../mockups/v2/lidar-before-after.png)

The two lines are within about one tile pixel of each other almost everywhere. The lidar trees are a little
lower over the middle of the cliffs and a little higher and more uneven toward the south (left). On the tile
the change is hard to see; the outline's shape comes mostly from the ground (3DEP), which was already
measured.

## Chris's choice (20 Dec): 4

"4": no change to the outline (no lidar treetops, cliffs still drawn twice as tall), and the rock fall as
last drawn goes into the app, version 2 only: v0.1.17. Its values are in PalisadesTokens.RockFall. The
lidar tools and canopy.csv stay in tools/horizon for the record; the app doesn't use them.

## Not proven

- The colours of the scar and the fan, and whether either looks like this from Hastings.
- The New Jersey lidar is from 2014: trees have grown or fallen since.
- Whether these changes are what Chris sees as inconsistent: a photo from the waterfront would settle it.
