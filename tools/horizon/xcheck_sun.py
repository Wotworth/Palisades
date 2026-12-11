#!/usr/bin/env python3
"""SUN-04: independent check of the app's Sun positions with astropy (pip install astropy).
Run the unit tests first; they write app/build/xcheck.txt. Usage: python3 tools/horizon/xcheck_sun.py app/build/xcheck.txt"""
import warnings; warnings.filterwarnings("ignore")
from astropy.utils import iers; iers.conf.auto_download=False; iers.conf.auto_max_age=None
from astropy.time import Time
from astropy.coordinates import EarthLocation, AltAz, get_sun
import astropy.units as u
loc=EarthLocation(lat=40.995*u.deg, lon=-73.886*u.deg, height=1*u.m)
# (UTC instant, NOAA az, NOAA geometric el) from the Kotlin code, printed by a helper below
import sys
for line in open(sys.argv[1]):
    t,az,el=line.split(); 
    aa=get_sun(Time(t)).transform_to(AltAz(obstime=Time(t),location=loc))
    print(t, f"az {float(az):8.3f} vs {aa.az.deg:8.3f} (d {float(az)-aa.az.deg:+.3f})  geo el {float(el):7.3f} vs {aa.alt.deg:7.3f} (d {float(el)-aa.alt.deg:+.3f})")
