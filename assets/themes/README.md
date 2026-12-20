# Nerds Only theme resource reserve

This directory is a **source and design reserve** for the two future Android Nerds Only themes:

- **J.A.R.V.I.S.** — restrained high-tech control-room UI.
- **Cute Mode** — warm, soft, tactile, Mochi-adjacent UI.

Nothing in this directory is referenced by the Android Gradle source sets. It is not packaged into the APK and does not change the current arcade, ordinary Settings, web portal, or game screens.

## What's staged

- `fonts/`: three original variable font files and the original SIL Open Font License notices.
- `icons/lucide/`: twenty original Lucide SVGs and the upstream ISC license.
- `resource-manifest.json`: pinned upstream repository revisions, source paths, upstream Git blob IDs, licenses, file roles, and acquisition status.
- `audio/README.md`: individually checked CC0 candidates for possible theme UI feedback; no sound binaries are staged.
- `textures/README.md`: optional CC0 texture source; no texture binaries are staged.

## Rules

1. Treat every staged asset as **reserved, not integrated**. The later theme goals decide final use and visual fit.
2. Keep assets offline and local at runtime. Do not hotlink fonts, SVGs, sounds, or textures from CDNs.
3. Keep each asset's notice and license with it. Do not assume a whole pack has one license unless its source explicitly says so.
4. Keep a source URL, exact upstream commit/ref, upstream blob SHA, any edit record, and a SHA-256 checksum for every subsequently processed asset.
5. Do not include paid pack archives, unlicensed movie/game assets, proprietary J.A.R.V.I.S. imagery, or sounds copied from films.
6. Before copying an asset into `android/app/src/main/res/`, make sure it is actually used, optimised, tested, and still correctly licensed.

See [the implementation brief](../../docs/architecture/THEMED-UI-RESOURCE-RESERVE.md) and [the manifest](resource-manifest.json).
