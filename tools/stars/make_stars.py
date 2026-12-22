#!/usr/bin/env python3
"""SKY-01: makes app/src/main/assets/stars.csv from the Yale Bright Star Catalogue, 5th revised edition
(Hoffleit and Warren 1991, public domain; VizieR catalogue V/50), as VizieR's tab-separated answer:

    curl -o bsc.tsv "https://vizier.idia.ac.za/viz-bin/asu-tsv?-source=V/50/catalog&-out=HR,RAJ2000,DEJ2000,Vmag,B-V&-out.max=unlimited&Vmag=%3C5.5&-oc.form=d"
    python3 tools/stars/make_stars.py bsc.tsv > app/src/main/assets/stars.csv

(vizier.idia.ac.za is the official VizieR mirror that cdsarc.cds.unistra.fr pointed to on 22 Dec 2026.)
Keeps stars of visual magnitude MAG_MAX or brighter (the dimmest drawn is PalisadesTokens.Stars.MAG_LIMIT) and
north of declination DEC_MIN (the rest never rise at the viewpoint, 41 N). One line a star: ra,dec (degrees,
J2000),vmag,bv.
"""
import sys

MAG_MAX = 5.5
DEC_MIN = -50.0


def sexa(s, hours):
    s = s.strip()
    if not s:
        return None
    sign = -1.0 if s.startswith("-") else 1.0
    p = [float(x) for x in s.lstrip("+-").split()]
    v = p[0] + p[1] / 60.0 + p[2] / 3600.0
    return sign * v * (15.0 if hours else 1.0)


def main(path):
    out = ["# Yale Bright Star Catalogue 5th rev. ed. (VizieR V/50), public domain: ra,dec (deg J2000),vmag,bv; "
           f"V <= {MAG_MAX}, dec >= {DEC_MIN}. Made by tools/stars/make_stars.py."]
    rows = 0
    with open(path, encoding="latin-1") as f:
        for line in f:
            if line.startswith("#") or not line.strip():
                continue
            p = line.rstrip("\n").split("\t")
            if len(p) < 5 or not p[0].strip().isdigit():
                continue          # the header, the units line and the dashes
            ra, dec = sexa(p[1], True), sexa(p[2], False)
            v = float(p[3]) if p[3].strip() else None
            bv = float(p[4]) if p[4].strip() else 0.6
            if ra is None or dec is None or v is None or v > MAG_MAX or dec < DEC_MIN:
                continue          # a few entries (novae, clusters) have no place
            out.append(f"{ra:.4f},{dec:.4f},{v:.2f},{bv:.2f}")
            rows += 1
    sys.stdout.write("\n".join(out) + "\n")
    print(f"{rows} stars", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1])
