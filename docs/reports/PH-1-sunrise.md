# PH-1 report 5: the sunrise light on the cliffs (31 Dec 2026)

Chris, 31 Dec, with a photo from his window just after sunrise: "You can see they are partially illuminated by
the rising sun. But the screenshot of the tile on my phone didn't show this. Can you update the animation to
reflect the gradual illumination as the sun rises?"

**Nothing here has run on a phone.** v0.1.21: the light and the shadow; v0.1.22: the moving edge (below).

## What was wrong

In the morning the Sun rises behind the viewer, over the hills on the New York side, and shines straight onto
the Palisades' face. Up to v0.1.20, version 2 let the Sun's light on the land grow only slowly, from nothing at
sunrise to full strength once the Sun was 7° up (about 8:20 AM in late December). It had no idea of the hills'
shadow. So at 7:23 the cliffs were evenly dull, where in the photo the top is bright pink and the slope below
is still grey.

## What the app does now (LIT-01)

- **The hills' shadow, from real elevation.** A new table (assets/shade.csv, 127 KB) covers every degree along
  the skyline and twelve heights from the river's edge up the face to the rim's trees. For every Sun direction
  of the year's mornings it holds how high the Sun must be for that spot to see it past the hills behind you.
  It's worked out from the same USGS elevation data as the skyline (tools/horizon/make_shade.py).
- **The light comes down from the top.** On 31 Dec the cliff top sees the Sun when it is still 0.46° below
  your horizon, a few minutes before your sunrise. The river's edge sees it only at about 2° up (1.8° to 2.7°,
  depending on the spot). So the line
  between sun and shade slides down the face and the wooded slope over about 20 minutes, from about 7:20 to
  7:40. The edge is soft, about the Sun's own width.
- **Sunrise-coloured light.** The first light is deep pink-red, turning orange and then white as the Sun
  climbs. It's matched to the photo: there the lit rock is about 52% redder than the shaded rock, and hardly
  greener or bluer. The tile gives 56% redder, 22% greener and 10% bluer at 7:28.
- **The morning light comes on sooner.** With the shadow drawn, the morning Sun's light reaches full strength
  by 3° up, not 7°.
- **Through the year.** In June the Sun rises far to the northeast and rakes across the face. The table covers
  Sun directions from northeast to south-southeast, so the same thing happens with June's shadows.
- **The afternoon is unchanged.** Then the Sun is behind the cliffs and the face is in its own shadow, as before.
- **In the glide.** Glide pictures are spaced by how much the light changes, so a glide through sunrise spends
  several pictures on the light coming down the cliffs.

![The wide tile on 31 Dec, 7:12 to 7:45 AM: before (left) and with the hills' shadow (right)](PH-1-sunrise/morning.png)

## 31 Dec, later: a moving line, not on and off (v0.1.22)

Chris on v0.1.21: "It still either seems illuminated or not vs a drifting line."

Why: to keep a glide quick, the cliffs were drawn only at its ends (and once every two hours between) and each
glide picture faded from one to the next. From 7:15 to 7:30 that's an unlit picture fading into a lit one, so the
light came on everywhere at once. The glide also starts fast and slows down, so the fade was over in its first
few pictures. And the picture changed only each quarter hour, so a look at 7:25 could still show 7:15.

Now:

- **The edge moves down in the glide.** Where the light is coming down, each end of the glide is drawn twice,
  cliffs fully lit and fully shaded, along with where on the picture the shade ends at each Sun height. Each glide
  picture puts the edge where it is at its own moment. On 31 Dec, from 7:15 to 7:45, a spot high on the face
  lights at picture 7 and one at the foot of the slope at picture 12, of 21.
- **The glide moves evenly through it.** A glide through those minutes eases in and out instead of rushing at
  the start, and a long glide (from last night to the morning) gives those minutes more pictures than the rest of
  dawn.
- **A picture every 3 minutes while the light comes down** (about 25 minutes on a December morning), instead
  of every quarter hour.
- **Cost:** the extra cliff drawings make the wake-up glide (from the night to 9 AM) take 5.1 s on the session
  machine, up from 4.2 s. The launcher waits up to 8 s and still plays a late glide. The phone's time is unknown.

![A glide from 7:15 to 7:45 on 31 Dec, pictures 6 to 13 of 21: the edge comes down the cliffs](PH-1-sunrise/glide.png)

## Tests

- ShadeTest (new): with the Sun in the east-south-east, the top of the cliffs sees it below the horizon and
  the river's edge 1.5° to 3° up, and no spot is in deeper shade than the one below it; the table's values
  interpolate between lines and hold at its edges.
- SunriseLightMockupTest (new) draws the pictures above. Its glide check: the spot high on the face lights at
  least 4 pictures before the spot at the foot (7 and 12 of 21), and the picture changes every 3 minutes from
  the light's first minute (7:18 on 31 Dec).
- TileModelTest: 64 updates on 11 Dec (was 54) and 90 on 21 Jun (was 81), the extra ones every 3 minutes while
  the light comes down.
- Pictures that show a morning changed slightly in the other reports (PH-1-natural/day.png,
  PH-1-seen/glide-spacing.png, mockups/v2/v1-v2-today.png).

## What only the phone can show

How the light coming down looks in a glide when you wake up, and whether its pink matches what you see from
the window.
