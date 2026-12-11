# Status

**Phase:** PH-0 (mockups) done in the session, waiting for Chris to pick a direction. No app yet.

## Done

- Terrain horizon from USGS 3DEP 1/3" (tools/horizon/make_horizon.py → app/src/main/assets/horizon.csv).
- Sun position (NOAA/Meeus, refraction), path, sunset and behind-the-Palisades times; checked against astropy.
- Tile drawing (Compose DrawScope) for directions a–d at medium, wide and large; 94 PNGs in /mockups.
- 15 unit and screenshot tests pass in the session. Report: docs/reports/PH-0.md.

## Next

- Chris picks a direction (and path ending, palette shift, Q1, Q2). Then PH-1 (section 8).

## Open questions

- Pick: direction a, b, c or d; path stops at the cliffs or continues faintly; palette shift or not.
- Q1 tree-line allowance (default no). Q2 one-time animation (default none).

## Known issues

- No CI yet (PH-1 adds the build workflow and releases).
