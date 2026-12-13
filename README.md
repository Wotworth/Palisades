# Palisades Sunset Tile

Today's path of the Sun across the western sky from the Hastings-on-Hudson waterfront, going down behind
the real Palisades cliff line, for a tile on the Windows 10 Mobile–style launcher (Wotworth/wp-launcher).

- Spec: docs/REQUIREMENTS.md · status: docs/STATUS.md · decisions: DECISIONS.md
- PH-0 mockups: /mockups, report docs/reports/PH-0.md
- Terrain horizon: tools/horizon/make_horizon.py → app/src/main/assets/horizon.csv
- Elevation data: U.S. Geological Survey 3D Elevation Program (public domain). Font: Selawik (SIL OFL, SELAWIK-OFL.txt).
- PH-1 app: the tile's picture provider, 15-minute updates, settings page; report docs/reports/PH-1.md.
  It follows the launcher's tile contract (wp-launcher docs/tile-contract.md, version 3: launcher
  v0.9.197 or later plays the glide); see docs/LAUNCHER-HANDOFF.md.
- Two looks, chosen in the settings (GFX-08): version 2, natural colours, the default; version 1, the
  tile colour. Reports: docs/reports/V2-natural-colours.md (the look) and docs/reports/PH-1-natural.md
  (both looks in the app, with the phone steps).

## Phone settings (Samsung)

For a picture on time every quarter hour, Chris runs Palisades with its battery use set to
**Unrestricted** (Settings → Apps → Palisades → Battery) and keeps it on **Never auto sleeping apps**
(Settings → Battery → Background usage limits). Without the first, Android rations how often the app
runs, and the tile catches up when Start is shown. Not yet confirmed on the phone: see the battery setup
and steps 12 to 15 in docs/reports/PH-1-natural.md.

## Signing key (one-time, tablet browser)

Releases are signed by CI with Palisades' own key, generated on 11 Dec 2026 and given to Chris as
`palisades-signing-secrets.txt`. **It's never in this repo. If it's lost, the installed app can't be
updated.** Keep that file in Google Drive.

- Alias `palisades`, PKCS12; the keystore password is also the key password.
- SHA-256: `1D:39:D8:C2:27:80:CF:45:0D:61:CA:CC:D5:7E:BA:14:D8:FA:28:B0:15:25:2B:63:19:ED:ED:EF:DE:48:F6:4E`

1. Open `https://github.com/Wotworth/Palisades/settings/secrets/actions` signed in (turn on **Desktop
   site** if GitHub shows the mobile layout).
2. **New repository secret** for each: `KEYSTORE_BASE64`, `KEYSTORE_BASE64_2`, `KEYSTORE_BASE64_3` (the key
   text in three pieces, because a tablet paste stops at 2,000 characters), `KEYSTORE_PASSWORD`,
   `KEY_ALIAS`, each with its value from `palisades-signing-secrets.txt`.
3. **Actions → Build and release → Run workflow**. The release appears under **Releases**.
