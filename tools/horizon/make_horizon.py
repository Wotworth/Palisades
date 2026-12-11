#!/usr/bin/env python3
"""
TER-01..TER-04: the terrain horizon seen from the viewpoint, from USGS 3DEP 1/3 arc-second elevation.

For every 0.25 deg of azimuth from 170 to 320 deg it marches out along the ray (great-circle, from
MIN_DIST to MAX_DIST in STEP metres), reads the bare-earth elevation (bilinear), and keeps the largest
apparent angle above the flat (astronomical) horizon:

    angle = atan2(h - eye - d^2 / (2 R'), d),   R' = R / (1 - k)

which is Earth curvature with standard terrestrial refraction (k = 0.13). Use --k 0 for curvature only.

Output: app/src/main/assets/horizon.csv (azimuth, angle in degrees, distance to the point that sets it
in metres, that point's elevation). The app reads only the first two columns.

The viewpoint comes from the command line (the defaults are PalisadesTokens.Viewpoint's values). The
eye is --eye metres above the river surface (the hydro-flattened water level in the DEM near the
viewpoint: USGS DEMs give rivers one flat value). The default point sits on the water's edge, where the
bank is a metre or two above the flattened river, so the first --min-dist metres (the viewer's own bank
and pier) are ignored. Buildings and trees are not in the bare-earth DEM.

Data: the "current" USGS_13 Cloud-Optimized GeoTIFFs on prd-tnm.s3.amazonaws.com, read in windows over
HTTP (no full download). Needs: pip install rasterio numpy.

Run: python3 tools/horizon/make_horizon.py [--lat 40.995 --lon -73.886 --eye 2.0] [--out ...]
"""
import argparse, math, os, sys
import numpy as np

R_EARTH = 6371008.8
TILE_URL = "/vsicurl/https://prd-tnm.s3.amazonaws.com/StagedProducts/Elevation/13/TIFF/current/{t}/USGS_13_{t}.tif"


def tile_name(lat_top, lon_left):
    return f"n{lat_top:02d}w{-lon_left:03d}"


def load_mosaic(south, north, west, east):
    """Reads the bounding box from the 1x1 degree tiles into one array on the tiles' 1/3" grid."""
    import rasterio
    from rasterio.windows import from_bounds
    res = 1.0 / 10800.0
    # Grid aligned to whole arc-seconds/3 (the tiles share this grid; each has a 6-pixel overlap).
    lat0 = math.ceil(north / res) * res
    lon0 = math.floor(west / res) * res
    nrows = int(math.ceil((lat0 - south) / res)) + 1
    ncols = int(math.ceil((east - lon0) / res)) + 1
    out = np.full((nrows, ncols), np.nan, dtype=np.float32)
    for lat_top in range(int(math.floor(south)) + 1, int(math.floor(north)) + 2):
        for lon_left in range(int(math.floor(west)), int(math.floor(east)) + 1):
            s, n = max(south, lat_top - 1), min(north, lat_top)
            w, e = max(west, lon_left), min(east, lon_left + 1)
            if s >= n or w >= e:
                continue
            url = TILE_URL.format(t=tile_name(lat_top, lon_left))
            print(f"reading {url} [{s:.3f}..{n:.3f}, {w:.3f}..{e:.3f}]", file=sys.stderr)
            with rasterio.open(url) as ds:
                win = from_bounds(w, s, e, n, ds.transform).round_offsets().round_lengths()
                a = ds.read(1, window=win).astype(np.float32)
                a[a < -1000] = np.nan
                t = ds.window_transform(win)
                # Pixel centres of this window, placed into the mosaic grid.
                r0 = int(round((lat0 - (t.f + t.e * 0.5)) / res))
                c0 = int(round(((t.c + t.a * 0.5) - lon0) / res))
                rr = slice(max(r0, 0), min(r0 + a.shape[0], nrows))
                cc = slice(max(c0, 0), min(c0 + a.shape[1], ncols))
                sub = a[rr.start - r0: rr.stop - r0, cc.start - c0: cc.stop - c0]
                dst = out[rr, cc]
                np.copyto(dst, sub, where=np.isnan(dst))
    return out, lat0, lon0, res


def bilinear(grid, lat0, lon0, res, lat, lon):
    y = (lat0 - lat) / res
    x = (lon - lon0) / res
    x0 = np.floor(x).astype(int); y0 = np.floor(y).astype(int)
    fx = x - x0; fy = y - y0
    x0 = np.clip(x0, 0, grid.shape[1] - 2); y0 = np.clip(y0, 0, grid.shape[0] - 2)
    a = grid[y0, x0]; b = grid[y0, x0 + 1]; c = grid[y0 + 1, x0]; d = grid[y0 + 1, x0 + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def destination(lat, lon, az_deg, d):
    """Great-circle destination from (lat, lon) along azimuth az for distances d (metres)."""
    p1 = math.radians(lat); l1 = math.radians(lon); th = math.radians(az_deg)
    dr = d / R_EARTH
    p2 = np.arcsin(math.sin(p1) * np.cos(dr) + math.cos(p1) * np.sin(dr) * math.cos(th))
    l2 = l1 + np.arctan2(math.sin(th) * np.sin(dr) * math.cos(p1), np.cos(dr) - math.sin(p1) * np.sin(p2))
    return np.degrees(p2), np.degrees(l2)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lat", type=float, default=40.995)
    ap.add_argument("--lon", type=float, default=-73.886)
    ap.add_argument("--eye", type=float, default=2.0, help="eye height above the river surface, m")
    ap.add_argument("--az-from", type=float, default=170.0)
    ap.add_argument("--az-to", type=float, default=320.0)
    ap.add_argument("--az-step", type=float, default=0.25)
    ap.add_argument("--min-dist", type=float, default=100.0, help="ignore the viewer's own few metres of bank")
    ap.add_argument("--max-dist", type=float, default=40000.0)
    ap.add_argument("--step", type=float, default=5.0)
    ap.add_argument("--k", type=float, default=0.13, help="terrestrial refraction coefficient")
    ap.add_argument("--cache", default=None, help="optional .npz to keep the downloaded mosaic between runs")
    ap.add_argument("--out", default=os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "assets", "horizon.csv"))
    args = ap.parse_args()

    dlat = args.max_dist / 111000.0 + 0.01
    dlon = dlat / math.cos(math.radians(args.lat))
    if args.cache and os.path.exists(args.cache):
        z = np.load(args.cache)
        grid, lat0, lon0, res = z["grid"], float(z["lat0"]), float(z["lon0"]), float(z["res"])
    else:
        grid, lat0, lon0, res = load_mosaic(args.lat - dlat, args.lat + dlat, args.lon - dlon, args.lon + dlon)
        if args.cache:
            np.savez(args.cache, grid=grid, lat0=lat0, lon0=lon0, res=res)

    # River surface: the lowest DEM value within 150 m (rivers are hydro-flattened to one value).
    ring = np.arange(0, 151, 10.0)
    near = [bilinear(grid, lat0, lon0, res, *destination(args.lat, args.lon, a, ring)) for a in range(0, 360, 15)]
    river = float(np.nanmin(np.concatenate(near)))
    ground = float(bilinear(grid, lat0, lon0, res, np.array([args.lat]), np.array([args.lon]))[0])
    eye = river + args.eye
    print(f"river surface {river:.2f} m, ground at viewpoint {ground:.2f} m, eye {eye:.2f} m (NAVD88)", file=sys.stderr)

    r_eff = R_EARTH / (1.0 - args.k)
    d = np.arange(args.min_dist, args.max_dist + args.step, args.step)
    drop = d * d / (2.0 * r_eff)
    n = int(round((args.az_to - args.az_from) / args.az_step)) + 1
    rows = []
    for i in range(n):
        az = args.az_from + i * args.az_step
        lat, lon = destination(args.lat, args.lon, az, d)
        h = bilinear(grid, lat0, lon0, res, lat, lon)
        h = np.where(np.isnan(h), river, h)
        ang = np.degrees(np.arctan2(h - eye - drop, d))
        j = int(np.argmax(ang))
        rows.append((az, float(ang[j]), float(d[j]), float(h[j])))

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    with open(args.out, "w") as f:
        f.write(f"# Terrain horizon from USGS 3DEP 1/3 arc-second (USGS_13 current). Viewpoint {args.lat:.5f}, {args.lon:.5f}; "
                f"eye {args.eye:g} m above the river ({eye:.2f} m NAVD88); the first {args.min_dist:g} m ignored; curvature, refraction k={args.k:g}; "
                f"{args.min_dist:g}-{args.max_dist:g} m in {args.step:g} m steps. Made by tools/horizon/make_horizon.py.\n")
        f.write("azimuth_deg,horizon_deg,distance_m,elevation_m\n")
        for az, a, dd, hh in rows:
            f.write(f"{az:.2f},{a:.3f},{dd:.0f},{hh:.1f}\n")
    print(f"wrote {len(rows)} rows to {os.path.abspath(args.out)}", file=sys.stderr)


if __name__ == "__main__":
    main()
