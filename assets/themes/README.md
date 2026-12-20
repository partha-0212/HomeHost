# Nerds Only theme resource reserve

This directory remains the **source and licence-provenance reserve** for the two implemented Android Nerds Only themes:

- **J.A.R.V.I.S.** — restrained high-tech control-room UI.
- **Mochi Mode (Cute Mode)** — warm, soft, tactile companion UI.

The reserve itself is deliberately outside Android Gradle source sets. The exact font files are copied byte-for-byte into the theme modules and packaged from those module resources; the source masters here are not packaged. The SVG files remain offline source masters, not a bulk runtime icon bundle.

## What's staged

- `fonts/`: original Orbitron, Fredoka and Nunito variable fonts with their SIL Open Font License notices. The SHA-1 Git blobs match the copies adopted by the theme modules.
- `icons/lucide/`: twenty original Lucide SVG source masters and the upstream ISC/MIT notice.
- `resource-manifest.json`: pinned upstream repository revisions, source paths, upstream Git blob IDs, licence identifiers and adoption status.
- `audio/README.md`: individually checked CC0 alternatives for possible theme UI feedback; no sound binaries are staged.
- `textures/README.md`: optional CC0 texture source; no texture binaries are staged.

## Rules

1. Treat this folder as a **provenance reserve**, not a runtime source set. The app uses only selected fonts/icons copied or converted into the theme modules.
2. Keep assets offline and local at runtime. Do not hotlink fonts, SVGs, sounds or textures from CDNs.
3. Keep each asset's notice and licence with it. Do not assume a whole pack has one licence unless its source explicitly says so.
4. Keep a source URL, exact upstream commit/ref, upstream blob SHA, any edit record and a SHA-256 checksum for every subsequently processed asset.
5. Do not include paid pack archives, unlicensed movie/game assets, proprietary J.A.R.V.I.S. imagery or sounds copied from films.
6. Do not add a reserve asset to an APK unless it is actually used, optimised, tested and correctly licensed.

The implementation is in `workbench/nerds-only/feature`, `jarvis-theme` and `cute-theme`, integrated into the production Android application. See [the implementation brief](../../docs/architecture/THEMED-UI-RESOURCE-RESERVE.md) and [the manifest](resource-manifest.json).
