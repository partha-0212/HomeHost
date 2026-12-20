# Reserved theme fonts

All three font files are copied unchanged from the Google Fonts repository at the exact source commit listed in `../resource-manifest.json`. The original `OFL.txt` for each family is stored beside the font.

| Theme | Family | Intended role | Guidance |
|---|---|---|---|
| J.A.R.V.I.S. | Orbitron Variable | Short screen headings, key telemetry values, boot/ready titles | Display use only. Do not set paragraphs, long labels, or tiny text in Orbitron. The license reserves the font name "Orbitron"; keep this copy unmodified. |
| Cute Mode | Fredoka Variable | Page titles, friendly section headings, selected emphasis | Use selectively; its rounded shape should add warmth without making every label look playful. |
| Cute Mode | Nunito Variable | Body copy, supporting labels, form/help text | Primary readable text face for Cute Mode. Use weights, not artificial outlines or shadows. |

The current arcade/ordinary Settings typography remains unchanged. These files are only reserved for the later Nerds Only themes.

## Packaging notes

- The files remain here until a theme implementation explicitly adopts them.
- When adopted, copy only the chosen font files to Android's `res/font/` and keep the matching OFL notice in the app's third-party notices.
- Do not modify the font files. The Orbitron OFL includes the Reserved Font Name "Orbitron"; a modified font cannot retain that name.
- Test variable-font loading and text scaling on the app's minimum supported Android version (API 26) before approval.
- Do not sell a font file by itself. OFL permits embedding and redistribution with software when the license conditions and notices are retained.

Licenses: see each family folder's `OFL.txt`.
