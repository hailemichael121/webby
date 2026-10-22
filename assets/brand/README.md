# Webby brand assets

The app-window mark is rebuilt as clean vector geometry from the approved artwork. The wordmark is outlined from Lato Black so the SVGs render without a font dependency.

## Files

| File | Use |
|---|---|
| `webby-logo.svg` | Full horizontal lockup, scalable, transparent |
| `webby-logo.png` | Full lockup, 1600 px wide, transparent |
| `webby-mark.svg` | App-window mark only, scalable, transparent |
| `webby-mark.png` | Mark only, 1024 × 1024, transparent |

Root-level `logo.svg`, `logo.png`, `logo-mark.svg`, and `logo-mark.png` are the same artwork on a white canvas for download and presentation. The Android host app embeds a 192 px transparent copy of the mark at `examples/native-android/app/src/main/res/drawable-nodpi/webby_mark.png`.

## Palette

| Token | Value |
|---|---|
| Midnight navy | `#06132F` |
| Deep background | `#070D1F` |
| Page white | `#F7F6FE` |
| Periwinkle (mark) | `#6E69FC` |
| Accent (text-safe) | `#8B84FF` |
| Bar lavender | `#9F9CFA` |
| Bar lavender soft | `#C8C6FB` |

Use the full logo on light surfaces. On dark surfaces, place the mark on the page-white tile rather than recoloring the navy window or wordmark.

## Clear space and minimum size

Keep at least the diameter of one window dot clear on every side. Do not set the full lockup below 120 px wide or the mark below 24 px. Do not add glows, gradients, outlines, or rotation to the artwork beyond the built-in tag tilt.

## Regenerate

```bash
python3 scripts/brand/vectorize_logo.py
```

Requires Python 3, `cairosvg`, `matplotlib`, and Lato Black.
