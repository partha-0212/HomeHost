# Theme font source masters

All three font files are copied unchanged from the Google Fonts repository at the exact source commit listed in `../resource-manifest.json`. The original `OFL.txt` for each family is stored beside the source master.

| Theme | Family | Intended role | Runtime adoption |
|---|---|---|---|
| J.A.R.V.I.S. | Orbitron Variable | Short screen headings, key telemetry values and boot/ready titles | Byte-identical copy in `jarvis-theme/src/main/res/font/orbitron_variable.ttf` |
| Mochi Mode | Fredoka Variable | Page titles and selected expressive headings | Byte-identical copy in `cute-theme/src/main/res/font/fredoka_variable.ttf` |
| Mochi Mode | Nunito Variable | Body copy, supporting labels and readable text | Byte-identical copy in `cute-theme/src/main/res/font/nunito_variable.ttf` |

The three runtime font blobs were compared with these source masters and match exactly. Their corresponding OFL notices are retained in each theme module's `src/main/assets/third_party/` directory. The public arcade and ordinary Settings keep their own typography.

## Packaging and maintenance notes

- The files in this reserve remain outside Gradle source sets; they are provenance masters, not duplicate APK payload.
- Runtime copies are packaged from the corresponding theme module's `res/font/` directory.
- Do not modify the font files. The Orbitron OFL includes the Reserved Font Name "Orbitron"; a modified font cannot retain that name.
- The font modules target API 26+. Variable-font loading and text scaling still need physical-device visual review.
- Do not sell a font file by itself. OFL permits embedding and redistribution with software when the licence conditions and notices are retained.

Licences: see each family folder's `OFL.txt`.
