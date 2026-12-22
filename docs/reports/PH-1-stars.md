# PH-1 report 4: the real stars (22 Dec 2026)

Chris, 22 Dec: "How easy or difficult would it be to have the stars represent the true constellations from this
perspective and they are animated as they rotate in the same way the sunset is?" He chose to build it straight
into the app (option 2), and added: "When I wake up in the morning and check my phone, I'd like to see a smooth
animation of the stars rotating and then animating into the sky getting lighter for the sun rise", and "make sure
the star map is accurate to the time of year".

**Nothing here has run on a phone.** Versions 0.1.19 (the stars) and 0.1.20 (the morning line and ring).

## What the app does now (SKY-01, ANI-01)

- Version 2's night sky has the real stars, from the Yale Bright Star Catalogue, down to magnitude 4.5. From the
  Hudson shore the eye sees to about magnitude 3; 4.5 is a little richer, so the constellations' shapes read.
- Each star is where it really is from the viewpoint at that moment. The date and time alone set this, so the
  sky turns through the night and shifts through the year (each night the stars are about four minutes ahead of
  the night before). Checked against astropy, the astronomers' library, to within 0.05 degrees (a third of a pixel).
- Stars come out one by one at dusk, brightest first, fade the same way at dawn, dim near the horizon and set
  behind the Palisades. The old random star speckle is gone.
- The night now has a picture every quarter hour, like the day, so while the tile is on screen it moves on each
  quarter hour.
- In a glide each picture draws the stars trailing back to where they were in the picture before, as a long
  exposure does, so 30 pictures in 5 seconds read as the sky turning rather than stars jumping.
- On waking: the glide starts from last night's sky (the picture you saw last) and turns the stars, then the sky
  lightens into dawn. Glides over an hour now ease in and out, so the start among the stars is gentle too.

![The wide tile through a December night and a June night](PH-1-stars/night.png)

The names are added for this report only; the tile has none. December evening: Fomalhaut and Altair low in the
southwest and west. Before dawn: Orion's Betelgeuse setting in the west. June: Regulus at dusk, Antares at 2 AM.

![Looked last at 11 PM, back at 7:01 AM](PH-1-stars/glide.png)

12 of the 30 pictures, with the moment each shows and when it plays. The trails are longest in the middle of the
night, where the glide moves fastest.

## The morning line and ring (v0.1.20)

Chris's 7:10 AM screenshot showed the right picture (dawn; the Sun is behind the viewer, in the southeast), but
the ring on the cliffs and "Behind the Palisades 4:04" read as the Sun being behind the Palisades. His choice (2
and 3): until the Sun comes into the picture (on the wide tile in late December, about 1:30 PM), the line reads
"Sunrise 7:17 · Behind the Palisades 4:04" and there is no ring. From then on, as before.

## Tests in the session

- Whole suite once: 85 tests, 3 failed. All three checked the old one-picture night; after updating them their
  classes passed, 32 of 32. New: StarsTest (positions against astropy), the night and dawn glide spacing in
  TileModelTest, StarsMockupTest (the two pictures above).
- v0.1.20: whole suite once, 86 tests, 0 failed (new: sunrise time, when the Sun enters the wide tile).
- Drawing time on the session machine (not the phone): night to 9 AM, 4.3 s; a night glide, 2.8 s. The launcher
  waits up to 8 s and uses a later answer too.

## What only the phone can show

See the chat message for the steps: the stars at night, a quarter hour on screen at night, and the morning glide.
