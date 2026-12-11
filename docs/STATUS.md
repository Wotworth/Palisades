# Status

**Phase:** PH-0 (mockups). Chris picked direction d with the solstice paths (11 Dec); waiting for him to approve it for PH-1. Not pushed yet: the Wotworth/Palisades repo has to be created by Chris (the session may not create repos).

## Done

- Terrain horizon from USGS 3DEP 1/3" (tools/horizon/make_horizon.py → app/src/main/assets/horizon.csv).
- Sun position (NOAA/Meeus, refraction), path, sunset and behind-the-Palisades times; checked against astropy.
- Tile drawing (Compose DrawScope) for directions a–d at medium, wide and large; 94 PNGs in /mockups.
- 15 unit and screenshot tests pass in the session. Report: docs/reports/PH-0.md.

## Next

- Chris approves d as revised (mockups/d-overview.png, d-year.png), answers Q1 and Q2, creates the repo. Then PH-1 (section 8).

## Open questions

- 11 Dec: trees redrawn as a distant forest (Chris: less cartoonish); see mockups/d-seasons-closeup.png.
- Answered 11 Dec: direction d, solstice paths on, path stops at the cliffs, summer arc runs off the top, d-sized touches. Palette shift: d has it (not asked separately).
- Q1 tree-line allowance (default no). Q2 one-time animation (default none).

## Known issues

- No CI yet (PH-1 adds the build workflow and releases).
