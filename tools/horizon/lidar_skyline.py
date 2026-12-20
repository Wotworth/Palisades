import numpy as np, math, csv, sys
lat0, lon0 = 40.995, -73.886
eye = -1.36 + 2.0
R = 6371008.8 / (1 - 0.13)
hz = [r for r in csv.reader(l for l in open('app/src/main/assets/horizon.csv') if not l.startswith('#'))][1:]
AZ = np.array([float(r[0]) for r in hz]); H = np.array([float(r[1]) for r in hz])
n = len(AZ)
best = np.full(n, -99.0); bestd = np.zeros(n); bestg = np.full(n, -99.0); bestc = np.zeros(n, int)
for p in sys.argv[1:3]:
    f = np.load(p); x, y, z, c = f['x'], f['y'], f['z'].astype(np.float64), f['c']
    lon = x / 20037508.342789244 * 180; lat = np.degrees(2 * np.arctan(np.exp(y / 6378137)) - math.pi / 2)
    keep = ~np.isin(c, [7, 18, 9]) & (lon < -73.895)
    lon, lat, z, c = lon[keep], lat[keep], z[keep], c[keep]
    for k in np.unique(c): print(p, 'class', k, (c == k).sum(), 'z p50/p99', np.percentile(z[c == k], [50, 99]).round(1))
    dn = (lat - lat0) * 111132.95; de = (lon - lon0) * 111320 * math.cos(math.radians(lat0))
    d = np.hypot(dn, de); az = (np.degrees(np.arctan2(de, dn)) + 360) % 360
    ang = np.degrees(np.arctan2(z - eye - d * d / (2 * R), d))
    b = np.rint((az - AZ[0]) / 0.25).astype(int)
    m = (d > 1000) & (b >= 0) & (b < n)
    b, ang, d, c = b[m], ang[m], d[m], c[m]
    o = np.lexsort((ang, b)); last = np.r_[b[o][1:] != b[o][:-1], True]
    bi, ai, di, ci = b[o][last], ang[o][last], d[o][last], c[o][last]
    better = ai > best[bi]
    best[bi[better]] = ai[better]; bestd[bi[better]] = di[better]; bestc[bi[better]] = ci[better]
    g = c == 2
    np.maximum.at(bestg, b[g], ang[g])
top = np.maximum(best, H)
with open(sys.argv[3], 'w') as f:
    f.write('azimuth_deg,terrain_deg,lidar_ground_deg,treetop_deg,treetop_dist_m,treetop_class\n')
    for i in range(n): f.write('%.2f,%.3f,%.3f,%.3f,%.0f,%d\n' % (AZ[i], H[i], bestg[i], top[i], bestd[i], bestc[i]))
sel = (AZ >= 200) & (AZ <= 314) & (bestg > -90)
print('bins with lidar', sel.sum(), 'of', ((AZ >= 200) & (AZ <= 314)).sum())
print('lidar ground minus DEM skyline, deg: p10 %.3f median %.3f p90 %.3f' % tuple(np.percentile(bestg[sel] - H[sel], [10, 50, 90])))
t = (AZ >= 200) & (AZ <= 314)
dd = top[t] - H[t]
print('treetops above terrain skyline, deg: p10 %.3f median %.3f p90 %.3f max %.3f' % (*np.percentile(dd, [10, 50, 90]), dd.max()))
