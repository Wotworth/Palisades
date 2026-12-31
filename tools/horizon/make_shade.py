#!/usr/bin/env python3
"""
LIT-01: where the rising Sun's light falls on the Palisades, from USGS 3DEP 1/3 arc-second elevation.

In the morning the Sun rises behind the viewer, over the hills on the New York side, and lights the
cliffs from the top down: the face and the woods below it stay in the hills' shadow until the Sun has
climbed above the hills as seen from each spot (Chris's photo, 31 Dec 2026).

For every degree of the viewer's azimuth from --az-from to --az-to, this takes the point that sets the
skyline (assets/horizon.csv) and the surface the viewer sees below it (the first ground out from the
viewer that reaches each height), at fractions of its
height above the river (ROWS: 0.03, 0.1, 0.2 ... 1.0 of the way up, then the skyline plus --tree metres,
for the trees on the rim). From each, eye --eye metres above the ground, it marches toward each Sun azimuth
in SUN_AZ and keeps the largest apparent angle of the terrain, with Earth curvature and standard
terrestrial refraction (as make_horizon.py). The Sun lights that spot when its elevation is above that
angle. The first --skip metres are left out: the rock's own relief is drawn by the app. Going up, a spot
is never given a larger angle than the spot below it (see the note in the code).

Output: app/src/main/assets/shade.csv: one line per azimuth and row, the angles in hundredths of a degree
for each Sun azimuth.

Data: the "current" USGS_13 Cloud-Optimized GeoTIFFs, read in windows over HTTP (make_horizon.load_mosaic).
Needs: pip install rasterio numpy.

Run: python3 tools/horizon/make_shade.py [--cache /some/dir/shade_dem.npz]
"""
import argparse, math, os, sys
import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_horizon import R_EARTH, bilinear, destination, load_mosaic  # noqa: E402

ROWS = [0.03, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 1.0]   # then one more: the rim's trees
SUN_AZ = list(range(45, 151, 5))


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser()
    ap.add_argument("--lat", type=float, default=40.995)
    ap.add_argument("--lon", type=float, default=-73.886)
    ap.add_argument("--az-from", type=int, default=195)
    ap.add_argument("--az-to", type=int, default=319)
    ap.add_argument("--eye", type=float, default=2.0, help="metres above the ground at each spot")
    ap.add_argument("--tree", type=float, default=20.0, help="the rim's trees, metres above the skyline point")
    ap.add_argument("--skip", type=float, default=30.0, help="metres toward the Sun left out")
    ap.add_argument("--max-dist", type=float, default=25000.0)
    ap.add_argument("--step", type=float, default=10.0)
    ap.add_argument("--k", type=float, default=0.13)
    ap.add_argument("--cache", default=None)
    ap.add_argument("--horizon", default=os.path.join(here, "..", "..", "app", "src", "main", "assets", "horizon.csv"))
    ap.add_argument("--out", default=os.path.join(here, "..", "..", "app", "src", "main", "assets", "shade.csv"))
    args = ap.parse_args()

    hz = np.array([[float(x) for x in ln.split(",")] for ln in open(args.horizon) if ln[0].isdigit()])
    head = open(args.horizon).readline()
    river = float(head.split("above the river (")[1].split(" m NAVD88")[0])   # the river surface the horizon used

    south, north = args.lat - 0.25, args.lat + 0.25
    west, east = args.lon - 0.08, args.lon + args.max_dist / (111000.0 * math.cos(math.radians(args.lat))) + 0.02
    if args.cache and os.path.exists(args.cache):
        z = np.load(args.cache)
        grid, lat0, lon0, res = z["grid"], float(z["lat0"]), float(z["lon0"]), float(z["res"])
    else:
        grid, lat0, lon0, res = load_mosaic(south, north, west, east)
        if args.cache:
            np.savez(args.cache, grid=grid, lat0=lat0, lon0=lon0, res=res)

    def elev(lat, lon):
        h = bilinear(grid, lat0, lon0, res, lat, lon)
        return np.where(np.isnan(h), river, h)

    r_eff = R_EARTH / (1.0 - args.k)
    d = np.arange(args.skip, args.max_dist + args.step, args.step)
    drop = d * d / (2.0 * r_eff)
    lines = []
    for az in range(args.az_from, args.az_to + 1):
        j = int(np.argmin(np.abs(hz[:, 0] - az)))
        dist, top = hz[j, 2], hz[j, 3]
        # The ground along the viewer's line of sight, from the skyline point back toward the viewer.
        back = np.arange(dist, min(100.0, dist) - 1.0, -2.0)
        blat, blon = destination(args.lat, args.lon, float(az), back)
        bh = elev(blat, blon)
        pts = []
        for f in ROWS:
            target = river + f * (top - river)
            # The surface the viewer sees at that height: the first ground, from the viewer outward, that reaches
            # it (so not a hollow behind the rim), less one step so the spot is in front of it.
            up = bh[::-1] >= target
            k = int(np.argmax(up)) if np.any(up) else len(back) - 1
            i = min(len(back) - 1 - k + 1, len(back) - 1)
            pts.append((blat[i], blon[i], max(bh[i], target) + args.eye))
        pts.append((blat[0], blon[0], top + args.tree))
        rows = []
        for plat, plon, z in pts:
            row = []
            for sa in SUN_AZ:
                lat, lon = destination(float(plat), float(plon), float(sa), d)
                ang = np.degrees(np.arctan2(elev(lat, lon) - z - drop, d))
                row.append(int(round(float(np.max(ang)) * 100)))
            # A spot is never in deeper shade than the one below it: a notch in the face (a few metres in the
            # elevation data) would otherwise show as a dark blot; the app draws the rock's own relief.
            if rows:
                row = [min(v, b) for v, b in zip(row, rows[-1])]
            rows.append(row)
        for r, row in enumerate(rows):
            lines.append(f"{az},{r}," + ",".join(str(v) for v in row))
        print(f"az {az}: top {top:.0f} m at {dist:.0f} m; Sun az 120: " +
              " ".join(f"{int(ln.split(',')[2 + SUN_AZ.index(120)]) / 100:.2f}" for ln in lines[-len(pts):]), file=sys.stderr)

    with open(args.out, "w") as f:
        f.write(f"# LIT-01: the terrain's height toward the Sun from the Palisades, hundredths of a degree. USGS 3DEP 1/3 arc-second; "
                f"rows {ROWS} of the way from the river ({river:.2f} m NAVD88) to the skyline, then the skyline + {args.tree:g} m; "
                f"eye {args.eye:g} m; first {args.skip:g} m left out; curvature, refraction k={args.k:g}. Made by tools/horizon/make_shade.py.\n")
        f.write("# rows: " + ",".join(str(x) for x in ROWS) + f",top+{args.tree:g}m\n")
        f.write("azimuth,row," + ",".join(f"sun{a}" for a in SUN_AZ) + "\n")
        f.write("\n".join(lines) + "\n")
    print(f"wrote {len(lines)} lines to {os.path.abspath(args.out)}", file=sys.stderr)


if __name__ == "__main__":
    main()
