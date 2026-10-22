#!/usr/bin/env python3
"""Generate the Webby brand assets from the approved logo artwork.

The wordmark is set in Lato Black, which matches the source wordmark's
proportions (3.52:1 width-to-height) and is converted to outlines so the SVG
does not depend on a font being installed. The mark is rebuilt from clean
geometry using the source colors and measurements.

Development dependencies: matplotlib, cairosvg.
"""

from __future__ import annotations

from pathlib import Path

import cairosvg
from matplotlib.font_manager import FontProperties
from matplotlib.textpath import TextPath

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "assets" / "brand"
ANDROID_DRAWABLE = ROOT / "examples" / "native-android" / "app" / "src" / "main" / "res" / "drawable-nodpi"
FONT = "/usr/share/fonts/truetype/lato/Lato-Black.ttf"

NAVY = "#06132F"
PAGE = "#F7F6FE"
TAG = "#6E69FC"
LINE = "#9F9CFA"
LINE_SOFT = "#C8C6FB"

WINDOW = (
    "M64 0 H298 C333.3 0 362 28.7 362 64 V282 C362 317.3 333.3 346 298 346 "
    "H74 C33.1 346 0 312.9 0 272 V64 C0 28.7 28.7 0 64 0 Z"
)
PAGE_PATH = (
    "M90 80 H265 C289 80 309 100 309 124 V161 C309 195 288 223 255 233 "
    "C230 241 211 257 201 281 C191 307 165 324 135 324 H90 C65 324 45 304 45 279 "
    "V124 C45 99 65 80 90 80 Z"
)
TAG_PATH = (
    "M284.4 156.4 H343.9 A44 44 0 0 1 387.9 200.4 V326.2 A44 44 0 0 1 343.9 370.2 "
    "H284.4 A44 44 0 0 1 240.4 326.2 V200.4 A44 44 0 0 1 284.4 156.4 Z"
)


def word_path() -> str:
    text = TextPath((0, 0), "Webby", prop=FontProperties(fname=FONT), size=100)
    bounds = text.get_extents()
    scale = 590 / bounds.width
    parts: list[str] = []
    index = 0

    def point(vertex: tuple[float, float]) -> tuple[float, float]:
        return ((vertex[0] - bounds.x0) * scale, (bounds.y1 - vertex[1]) * scale)

    while index < len(text.vertices):
        code = text.codes[index]
        if code == 1:
            x, y = point(text.vertices[index])
            parts.append(f"M{x:.2f} {y:.2f}")
            index += 1
        elif code == 2:
            x, y = point(text.vertices[index])
            parts.append(f"L{x:.2f} {y:.2f}")
            index += 1
        elif code == 3:
            x1, y1 = point(text.vertices[index])
            x2, y2 = point(text.vertices[index + 1])
            parts.append(f"Q{x1:.2f} {y1:.2f} {x2:.2f} {y2:.2f}")
            index += 2
        elif code == 4:
            x1, y1 = point(text.vertices[index])
            x2, y2 = point(text.vertices[index + 1])
            x3, y3 = point(text.vertices[index + 2])
            parts.append(
                f"C{x1:.2f} {y1:.2f} {x2:.2f} {y2:.2f} {x3:.2f} {y3:.2f}"
            )
            index += 3
        elif code == 79:
            parts.append("Z")
            index += 1
        else:
            index += 1
    return " ".join(parts)


def mark_body() -> str:
    return f'''  <defs>
    <clipPath id="windowClip"><path d="{WINDOW}"/></clipPath>
  </defs>
  <path fill="{NAVY}" d="{WINDOW}"/>
  <path fill="{PAGE}" d="{PAGE_PATH}"/>
  <g clip-path="url(#windowClip)">
    <g transform="rotate(14.62 314.1 263.3)">
      <rect x="240.4" y="156.4" width="147.5" height="213.8" rx="44"
            fill="none" stroke="{NAVY}" stroke-width="18"/>
    </g>
  </g>
  <path fill="{LINE}" d="M89 114 H219 A17 17 0 0 1 219 148 H89 A17 17 0 0 1 89 114 Z"/>
  <path fill="{LINE_SOFT}" d="M81.5 168 H188.5 A9.5 9.5 0 0 1 188.5 187 H81.5 A9.5 9.5 0 0 1 81.5 168 Z"/>
  <path fill="{LINE_SOFT}" d="M81 203 H152 A9 9 0 0 1 152 221 H81 A9 9 0 0 1 81 203 Z"/>
  <g transform="rotate(14.62 314.1 263.3)">
    <path fill="{TAG}" d="{TAG_PATH}"/>
    <circle cx="345.0688" cy="205.7188" r="15" fill="#FFFFFF"/>
  </g>
  <g fill="{TAG}">
    <circle cx="66.7" cy="47.7" r="12.8"/>
    <circle cx="106.7" cy="47.7" r="12.8"/>
    <circle cx="146.6" cy="47.7" r="12.8"/>
  </g>'''


def write_assets() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    ANDROID_DRAWABLE.mkdir(parents=True, exist_ok=True)

    mark = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" role="img" aria-labelledby="title">
  <title id="title">Webby mark</title>
  <g transform="translate(54 77.5)">
{mark_body()}
  </g>
</svg>
'''
    logo = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 654 636" role="img" aria-labelledby="title">
  <title id="title">Webby</title>
  <g transform="translate(125 32)">
{mark_body()}
  </g>
  <g transform="translate(32 436)">
    <path fill="{NAVY}" fill-rule="evenodd" d="{word_path()}"/>
  </g>
</svg>
'''
    white_mark = mark.replace(
        '<g transform="translate(54 77.5)">',
        '<rect width="512" height="512" fill="#FFFFFF"/>\n  <g transform="translate(54 77.5)">',
    )
    white_logo = logo.replace(
        '<g transform="translate(125 32)">',
        '<rect width="654" height="636" fill="#FFFFFF"/>\n  <g transform="translate(125 32)">',
    )

    for path in (OUT / "webby-mark.svg", ROOT / "logo-mark.svg"):
        path.write_text(white_mark if path == ROOT / "logo-mark.svg" else mark)
    for path in (OUT / "webby-logo.svg", ROOT / "logo.svg"):
        path.write_text(white_logo if path == ROOT / "logo.svg" else logo)

    cairosvg.svg2png(
        bytestring=mark.encode(),
        write_to=str(OUT / "webby-mark.png"),
        output_width=1024,
        output_height=1024,
    )
    cairosvg.svg2png(
        bytestring=logo.encode(),
        write_to=str(OUT / "webby-logo.png"),
        output_width=1600,
    )
    cairosvg.svg2png(
        bytestring=white_mark.encode(),
        write_to=str(ROOT / "logo-mark.png"),
        output_width=1024,
        output_height=1024,
    )
    cairosvg.svg2png(
        bytestring=white_logo.encode(),
        write_to=str(ROOT / "logo.png"),
        output_width=1600,
    )

    cairosvg.svg2png(
        bytestring=mark.encode(),
        write_to=str(ANDROID_DRAWABLE / "webby_mark.png"),
        output_width=192,
        output_height=192,
    )

    for path in (
        OUT / "webby-mark.svg",
        OUT / "webby-logo.svg",
        OUT / "webby-mark.png",
        OUT / "webby-logo.png",
        ROOT / "logo-mark.svg",
        ROOT / "logo.svg",
        ROOT / "logo-mark.png",
        ROOT / "logo.png",
        ANDROID_DRAWABLE / "webby_mark.png",
    ):
        print(f"Wrote {path.relative_to(ROOT)}")


if __name__ == "__main__":
    write_assets()
