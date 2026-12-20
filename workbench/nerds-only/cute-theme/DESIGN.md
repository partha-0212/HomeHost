# Mochi Mode — visual direction

## The one idea

A cosy, well-organised little home for the devices and things that belong to the user. The visual world is built around two original companions only:

- **Mochi** — a soft cream mochi character, the primary mascot.
- **Pip** — a small cocoa bear, Mochi's quieter companion.

They appear in the welcome moment and selected empty states. They do not sit on every button, row, setting, or status indicator. The interface should still feel calm and grown-up enough to use every day.

## Palette

| Role | Value | Use |
|---|---|---|
| Warm canvas | #FFF9F3 | Main app background |
| Surface | #FFFFFF | Cards and sheets |
| Oat | #FFF0E5 | Warm secondary panels |
| Blush | #FFEAF0 | Selected / friendly surfaces |
| Soft lilac | #F1EDFF | Devices and secondary grouping |
| Soft mint | #EDF6EC | Files and calm success states |
| Cocoa ink | #493733 | Main text |
| Warm muted | #806F69 | Supporting text |
| Rose | #E78FA8 | Primary theme accent |
| Rose deep | #B96883 | Primary action and selected state |
| Bear cocoa | #B57C65 | Mascot only |

Avoid using pastel text on pastel backgrounds. Text remains cocoa-dark; the pastels belong to surfaces and small accents.

## Typography

- Fredoka Variable for page titles and short expressive headings.
- Nunito Variable for all body copy, labels, fields, helper text and statuses.
- Keep long copy in Nunito. Do not set the whole interface in the display font.
- The font files are included unchanged under the module res/font directory. Their upstream OFL notices are preserved in src/main/assets/third_party.

## Shape and layout language

- Large cards: 22–28dp corners.
- Small control surfaces: 14–18dp corners.
- Pills only for short context/status labels; not for every bit of copy.
- 16–20dp outer page margins, consistent card gaps and generous line spacing.
- Thin warm outlines; very low elevation; no glassmorphism, thick shadows or decorative borders.
- Shared icon family uses rounded semantic strokes. Do not replace system actions with emoji.

## Character usage

Mochi and Pip are drawn as original Android Canvas vector artwork in code, not downloaded stickers. Use one illustration per hero or empty-state surface at most. Do not repeat characters in every card. One small sparkle is permitted around a character; no confetti fields, floating hearts, random stars, or wallpaper patterns.

## Example surfaces in this first pass

- Home: welcome hero + two clear destinations (Devices and Shared shelf).
- Devices: calm empty state with a pair-of-phones illustration and one sample primary action.
- Shared shelf: folder cards, a recent transfer with progress, and tidy file rows.
- Connect: privacy-first Home Watch and a restrained Messages & calls card.

The sample bottom navigation is the only working interaction in the preview: it changes between static design samples. Transfer progress, folder contents and feature cards are sample presentation data. Buttons are visual examples only. No device pairing, file listing, transfer, camera, or messaging function is executed by this theme module.

## Functional contract

This skin is presentation-only. Future screens should pass real data and operations into the components. Theme code must not decide connection state, permission state, file protocol, transfer lifecycle, authentication, or feature availability. Those remain in the existing feature/service layer. A device or camera must never look connected or enabled based on decorative artwork.
