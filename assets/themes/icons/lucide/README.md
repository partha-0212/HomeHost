# Reserved Lucide icon sources

These SVGs were copied from `lucide-icons/lucide` at the pinned upstream commit:

`800d7ece06c5849706e449a2de95437cdc769bf8`

The full upstream ISC license is preserved in `LICENSE`. The exact source blob IDs for the staged SVGs are recorded in `../../resource-manifest.json`.

## Staged set (20)

`activity`, `bell`, `camera`, `camera-off`, `database`, `file-lock`, `folder-open`, `hard-drive`, `key-round`, `lock-keyhole`, `message-square`, `mic`, `monitor-smartphone`, `network`, `phone-call`, `server`, `shield-check`, `smartphone`, `video`, and `wifi`.

## Intended use

Use the same semantic icon geometry in both themes; recolour through theme tokens rather than maintaining two unrelated icon libraries. The visual expression can differ through the surrounding surface, stroke treatment, scale, and motion, but icon meaning and accessibility labels must remain stable.

For Android implementation, retain these original SVGs as source masters and import only selected icons as Android `VectorDrawable` XML. Do not bundle the whole icon set into the app. Keep icons around a consistent 24dp optical grid, with stroke weight and inset checked at actual phone sizes.

ISC permits use, copying, modification, and distribution, subject to retaining the copyright and permission notice. See `LICENSE`.
