# Decisions

| Date | ID | Decision | Why |
|---|---|---|---|
| 2026-12-11 | TER-01 | Elevation from the USGS_13 "current" Cloud-Optimized GeoTIFFs on prd-tnm.s3.amazonaws.com (tiles n41w074, n42w074, n41w075, n42w075), read in windows over HTTP. | The National Map's API hosts are blocked in the cloud session; the S3 bucket holds the same 1/3" product. |
| 2026-12-11 | TER-01 | Rays out to 40 km. | Beyond the cliffs nothing can rise above them: at 35 km a 150 m ridge is 0.1° up after curvature, the cliffs 3–5.6°. |
| 2026-12-11 | TER-02 | Curvature with standard terrestrial refraction, k = 0.13 (script option `--k 0` for curvature only). | Matches how the Sun's elevation is treated (apparent, refracted). At 1.6–3 km the refraction term is under 0.01°. |
| 2026-12-11 | VPT-01 | Eye 2 m above the river surface as the DEM gives it (hydro-flattened at −1.36 m NAVD88); the first 100 m are ignored. | The default point is on the water's edge, where the bank (1.8 m) is above a 2 m eye over the river and would hide the view south. Standing on the bank instead (eye 2 m above the ground) changes the cliff angles by at most 0.11°. |
| 2026-12-11 | SUN-01 | NOAA solar calculator equations and NOAA refraction; Sun's semi-diameter from its distance. Behind the Palisades = top edge's apparent elevation below the terrain horizon; official sunset = top edge's apparent elevation at 0. | As specified. Checked against astropy: within 0.013° azimuth and 0.008° elevation on all 20 test instants. |
| 2026-12-11 | PH0-04 | Drawing code is a Compose `DrawScope` function, not a composable layout. | Phase 1 can draw it into a bitmap off-screen (no window) for the launcher, and the settings page can show it live. |
| 2026-12-11 | GFX-07 | Mockups use W10M cobalt #0050EF, as the Commute app's preview. | The launcher draws live tiles in Chris's accent; the colour is a token. |
| 2026-12-11 | SEA-04 | Seasonal art: flat shapes in the Weather app's colours; its maple-leaf path reused (header names the file and commit). Its corner scenes are pictures for a card corner, too big for a cliff top 2–30 epx tall, so the trees, snow and floes are new, drawn the same flat way. | Fit at tile scale. |
| 2026-12-11 | PH0-07 | "Mid-afternoon" on 11 Dec is 3:00 PM; other dates are shown 1 hour before the Sun goes behind the cliffs. | At 2:30 PM the Sun (15.5°) is above direction b's zoomed window on the medium and wide tiles. |
| 2026-12-11 | PH0-05 | Chris prefers direction d's field of view (the same frame all year), with the June and December reference paths, the path stopping at the cliffs, the summer arc running off the top, and d's larger cliffs and touches (answers to the four PH-0 questions). | Chris, 11 Dec. |
| 2026-12-11 | DIR-D | d's frame widened south from 226° to 200° (still to 314°), and today's arc drawn from solar noon like the reference paths. | At 226° December's arc was pressed against the left edge and the 3 PM Sun was outside the frame. |
