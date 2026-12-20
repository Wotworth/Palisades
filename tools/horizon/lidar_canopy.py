"""
Mockups (20 Dec 2026): the trees and buildings above the terrain skyline, from USGS lidar.

1. python3 tools/horizon/lidar_fetch.py USGS_Lidar_Point_Cloud_NJ_SdL5_2014_LAS_2015 8 nj.npz
   python3 tools/horizon/lidar_fetch.py NY_SE4County_1_A22 9 ny.npz
   (Entwine point tiles on s3-us-west-2.amazonaws.com/usgs-lidar-public, the box 40.918..41.016 N,
   73.945..73.893 W, down to about 2.4 and 2.7 m point spacing. Needs: pip install "laspy[lazrs]" numpy.)
2. python3 tools/horizon/lidar_skyline.py nj.npz ny.npz skyline.csv  (run from the repository root)
   The highest return per 0.25 deg of azimuth beyond 1 km and west of the river (noise and water left out),
   as an angle with the same curvature, refraction and eye as make_horizon.py.
3. python3 tools/horizon/lidar_canopy.py skyline.csv tools/horizon/canopy.csv
   Minus the 3DEP skyline, capped at 40 m tall, spikes over 0.25 deg above their neighbours replaced by
   their median.
"""
import csv, math, statistics as st, sys
r = list(csv.DictReader(open(sys.argv[1])))
az = [float(x['azimuth_deg']) for x in r]; ter = [float(x['terrain_deg']) for x in r]
top = [float(x['treetop_deg']) for x in r]; d = [float(x['treetop_dist_m']) or 2000 for x in r]
ex = [max(0.0, min(top[i] - ter[i], math.degrees(40 / d[i]))) for i in range(len(r))]
cl = list(ex)
for i in range(len(ex)):
    nb = [ex[j] for j in range(max(0, i - 2), min(len(ex), i + 3)) if j != i]
    m = st.median(nb)
    if ex[i] - m > 0.25: cl[i] = m
with open(sys.argv[2], 'w') as f:
    f.write('# Trees and buildings above the terrain skyline seen from the viewpoint, degrees, from USGS lidar (NJ SdL5 2014, NY SE4County 2022): highest return per 0.25 deg of azimuth beyond 1 km, minus the 3DEP skyline; capped at 40 m tall, spikes over 0.25 deg above their neighbours replaced by the neighbours median.\nazimuth_deg,canopy_deg\n')
    for i in range(len(az)): f.write('%.2f,%.3f\n' % (az[i], cl[i]))
