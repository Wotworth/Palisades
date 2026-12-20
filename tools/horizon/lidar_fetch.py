"""Fetch USGS EPT lidar points inside a lon/lat box up to a depth; save X,Y (EPSG:3857), Z, class, return info as .npz."""
import json, math, sys, os, io, urllib.request, concurrent.futures as cf
import numpy as np, laspy
name, depth_max, out = sys.argv[1], int(sys.argv[2]), sys.argv[3]
S, N, W, E = 40.918, 41.016, -73.945, -73.893
base = f"https://s3-us-west-2.amazonaws.com/usgs-lidar-public/{name}/"
def get(url):
    for i in range(4):
        try:
            with urllib.request.urlopen(url, timeout=120) as r: return r.read()
        except Exception as e:
            err = e
    raise err
ept = json.loads(get(base + "ept.json"))
b = ept["bounds"]
def merc(lon, lat):
    x = lon * 20037508.342789244 / 180; y = math.log(math.tan((90 + lat) * math.pi / 360)) * 6378137
    return x, y
x0, y0 = merc(W, S); x1, y1 = merc(E, N)
def nb(d, x, y, z):
    w = (b[3] - b[0]) / 2 ** d
    return b[0] + x * w, b[1] + y * w, b[0] + (x + 1) * w, b[1] + (y + 1) * w
hier = {}
def load_h(key):
    h = json.loads(get(base + f"ept-hierarchy/{key}.json"))
    for k, v in h.items():
        if v == -1 and k != key: load_h(k)
        else: hier[k] = v
load_h("0-0-0-0")
keys = []
for k, v in hier.items():
    d, x, y, z = map(int, k.split("-"))
    if d > depth_max or v <= 0: continue
    a, bb, c, dd = nb(d, x, y, z)
    if c < x0 or a > x1 or dd < y0 or bb > y1: continue
    keys.append(k)
print(name, "nodes", len(keys), "points", sum(hier[k] for k in keys), file=sys.stderr)
def fetch(k):
    las = laspy.read(io.BytesIO(get(base + f"ept-data/{k}.laz")))
    X = np.asarray(las.x); Y = np.asarray(las.y)
    m = (X >= x0) & (X <= x1) & (Y >= y0) & (Y <= y1)
    return (X[m], Y[m], np.asarray(las.z)[m], np.asarray(las.classification)[m].astype(np.uint8))
parts = []
with cf.ThreadPoolExecutor(16) as ex:
    for i, p in enumerate(ex.map(fetch, keys)):
        parts.append(p)
X, Y, Z, C = (np.concatenate([p[i] for p in parts]) for i in range(4))
np.savez_compressed(out, x=X, y=Y, z=Z.astype(np.float32), c=C)
print(name, "kept", len(X), "classes", np.unique(C, return_counts=True), file=sys.stderr)
