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

## Not proven

- The colours of the scar and the fan, and whether either looks like this from Hastings.
- The New Jersey lidar is from 2014: trees have grown or fallen since.
- Whether these changes are what Chris sees as inconsistent: a photo from the waterfront would settle it.
