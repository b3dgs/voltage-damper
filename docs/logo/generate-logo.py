"""Generate the logo and the icon of the game, as SVG, from a title.

Usage: python3 -I generate-logo.py <output folder> "<Title>" [<slug>]

Everything is drawn from the numbers below: no font, no picture, no random value. The same command gives the same files.
Files: <slug>-logo.svg (icon and title, for a README), <slug>-icon.svg (1024 by 1024, for the applications),
<slug>-icon-small.svg (the icon without its fine lines, for 16 to 48 pixels).
"""
import sys
from pathlib import Path

MASK_TOP = "#11523f"
MASK_BOTTOM = "#072a21"
TRACE = "#1c6e53"
COPPER = "#ffb02e"
COPPER_LIGHT = "#ffe08a"
COPPER_DARK = "#b86a00"
HOLE = "#072a21"

# Letters as tracks of a circuit board on a grid 4 wide and 6 high, Y down: every track is a list of points.
GLYPHS = {
    "A": [[(0, 6), (0, 2), (2, 0), (4, 2), (4, 6)], [(0, 4), (4, 4)]],
    "B": [[(0, 6), (0, 0), (3, 0), (4, 1), (4, 2), (3, 3), (0, 3)], [(3, 3), (4, 4), (4, 5), (3, 6), (0, 6)]],
    "C": [[(4, 1), (3, 0), (1, 0), (0, 1), (0, 5), (1, 6), (3, 6), (4, 5)]],
    "D": [[(0, 6), (0, 0), (2, 0), (4, 2), (4, 4), (2, 6), (0, 6)]],
    "E": [[(4, 0), (0, 0), (0, 6), (4, 6)], [(0, 3), (3, 3)]],
    "G": [[(4, 1), (3, 0), (1, 0), (0, 1), (0, 5), (1, 6), (3, 6), (4, 5), (4, 3), (2, 3)]],
    "H": [[(0, 0), (0, 6)], [(0, 3), (4, 3)], [(4, 0), (4, 6)]],
    "I": [[(0, 0), (0, 6)]],
    "K": [[(0, 0), (0, 6)], [(0, 3), (1, 3), (4, 0)], [(1, 3), (4, 6)]],
    "L": [[(0, 0), (0, 6), (4, 6)]],
    "M": [[(0, 6), (0, 0), (2, 2), (4, 0), (4, 6)]],
    "N": [[(0, 6), (0, 0)], [(0, 1), (4, 5)], [(4, 6), (4, 0)]],
    "O": [[(1, 0), (3, 0), (4, 1), (4, 5), (3, 6), (1, 6), (0, 5), (0, 1), (1, 0)]],
    "P": [[(0, 6), (0, 0), (3, 0), (4, 1), (4, 2), (3, 3), (0, 3)]],
    "R": [[(0, 6), (0, 0), (3, 0), (4, 1), (4, 2), (3, 3), (0, 3)], [(2, 3), (4, 5), (4, 6)]],
    "S": [[(4, 1), (3, 0), (1, 0), (0, 1), (0, 2), (1, 3), (3, 3), (4, 4), (4, 5), (3, 6), (1, 6), (0, 5)]],
    "T": [[(0, 0), (4, 0)], [(2, 0), (2, 6)]],
    "U": [[(0, 0), (0, 5), (1, 6), (3, 6), (4, 5), (4, 0)]],
    "V": [[(0, 0), (0, 4), (2, 6), (4, 4), (4, 0)]],
    "W": [[(0, 0), (0, 6), (2, 4), (4, 6), (4, 0)]],
}
WIDTHS = {"I": 0}
# The inrush curve of the icon, on 1024 by 1024: nothing, the peak at switch-on, then the steady current.
CURVE = [(150, 700), (318, 700), (398, 196), (478, 640), (544, 388), (608, 580), (660, 476), (704, 540), (740, 520),
         (874, 520)]
# Tracks of the board behind the curve: fine lines with a via at their end.
BOARD = [
    [(0, 150), (210, 150), (290, 230), (290, 330)],
    [(0, 250), (150, 250), (200, 300)],
    [(1024, 170), (800, 170), (720, 250), (620, 250)],
    [(1024, 300), (880, 300), (830, 350)],
    [(0, 860), (260, 860), (330, 790), (470, 790)],
    [(1024, 760), (850, 760), (780, 830), (600, 830), (560, 870), (560, 1024)],
    [(430, 0), (430, 90), (500, 160)],
    [(690, 0), (690, 110)],
    [(120, 1024), (120, 940), (190, 940)],
    [(1024, 900), (900, 900), (860, 940)],
]


def points(track):
    """Return the points of a track as the value of an SVG attribute."""
    return " ".join(f"{x:g},{y:g}" for x, y in track)


def via(x, y, radius, hole):
    """Return a via: a pad of copper with its hole."""
    return (f'<circle cx="{x:g}" cy="{y:g}" r="{radius:g}" fill="{COPPER}"/>'
            f'<circle cx="{x:g}" cy="{y:g}" r="{hole:g}" fill="{HOLE}"/>')


def defs(name):
    """Return the gradients and the glow of a picture."""
    return (f'<defs><linearGradient id="{name}-mask" x1="0" y1="0" x2="0" y2="1">'
            f'<stop offset="0" stop-color="{MASK_TOP}"/><stop offset="1" stop-color="{MASK_BOTTOM}"/></linearGradient>'
            f'<filter id="{name}-glow" x="-30%" y="-30%" width="160%" height="160%">'
            f'<feGaussianBlur stdDeviation="22"/></filter>'
            f'<clipPath id="{name}-round"><rect width="1024" height="1024" rx="200"/></clipPath></defs>')


def icon_body(name, fine):
    """Return the drawing of the icon in a square of 1024, without its svg element."""
    parts = [f'<rect width="1024" height="1024" rx="200" fill="url(#{name}-mask)"/>']
    if fine:
        parts.append(f'<g fill="none" stroke="{TRACE}" stroke-width="14" stroke-linecap="round" '
                     f'stroke-linejoin="round" clip-path="url(#{name}-round)">')
        for track in BOARD:
            parts.append(f'<polyline points="{points(track)}"/>')
        parts.append("</g>")
        for track in BOARD:
            x, y = track[-1]
            if 0 < x < 1024 and 0 < y < 1024:
                parts.append(f'<circle cx="{x}" cy="{y}" r="20" fill="{TRACE}"/>'
                             f'<circle cx="{x}" cy="{y}" r="8" fill="{MASK_BOTTOM}"/>')
    curve = points(CURVE)
    line = 'fill="none" stroke-linecap="round" stroke-linejoin="round"'
    parts.append(f'<polyline points="{curve}" {line} stroke="{COPPER}" stroke-width="86" opacity="0.55" '
                 f'filter="url(#{name}-glow)"/>')
    parts.append(f'<polyline points="{curve}" {line} stroke="{COPPER_DARK}" stroke-width="{74 if fine else 92}"/>')
    parts.append(f'<polyline points="{curve}" {line} stroke="{COPPER}" stroke-width="{56 if fine else 74}"/>')
    if fine:
        parts.append(f'<polyline points="{curve}" {line} stroke="{COPPER_LIGHT}" stroke-width="14"/>')
    for x, y in (CURVE[0], CURVE[-1]):
        parts.append(f'<circle cx="{x}" cy="{y}" r="{66 if fine else 80}" fill="{COPPER_DARK}"/>')
        parts.append(via(x, y, 56 if fine else 70, 24 if fine else 30))
    return "".join(parts)


def icon(name, fine=True):
    """Return the icon as an SVG document."""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">'
            f'{defs(name)}{icon_body(name, fine)}</svg>\n')


def word(text, unit):
    """Return the drawing of a word and its width, letters as tracks with a via at both ends of each letter."""
    parts = []
    x = 0.0
    for letter in text.upper():
        if letter == " ":
            x += 3 * unit
            continue
        tracks = GLYPHS[letter]
        width = WIDTHS.get(letter, 4)
        for track in tracks:
            moved = [(x + px * unit, py * unit) for px, py in track]
            parts.append(f'<polyline points="{points(moved)}"/>')
        ends = [tracks[0][0], tracks[-1][-1]]
        for px, py in ends:
            if tracks[0][0] == tracks[0][-1] and len(tracks) == 1:
                continue
            parts.append(f'<g stroke="none">{via(x + px * unit, py * unit, unit * 0.72, unit * 0.28)}</g>')
        x += (width + 2.1) * unit
    return "".join(parts), x - 2.1 * unit


def logo(name, title):
    """Return the logo as an SVG document: the icon, then the title, on the color of the board."""
    unit = 36
    words = title.split(" ")
    lines = [title] if len(title) <= 11 or len(words) == 1 else [words[0], " ".join(words[1:])]
    if len(lines) > 1:
        unit = 26
    drawn = [word(line, unit) for line in lines]
    text_width = max(width for _, width in drawn)
    height = 480
    icon_size = 360
    margin = 60
    left = margin + icon_size + 70
    total = left + text_width + margin + 50 + 0.21 * 6 * unit
    line_height = 6 * unit
    gap = 2.2 * unit
    block = len(lines) * line_height + (len(lines) - 1) * gap
    top = (height - block) / 2
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {total:g} {height}" width="{total:g}" '
             f'height="{height}">{defs(name)}',
             f'<rect width="{total:g}" height="{height}" rx="56" fill="url(#{name}-mask)"/>',
             f'<g transform="translate({margin},{(height - icon_size) / 2:g}) scale({icon_size / 1024:g})">'
             f'{icon_body(name, True)}</g>']
    for index, (drawing, _) in enumerate(drawn):
        y = top + index * (line_height + gap)
        skew = 0.21 * (y + line_height)
        parts.append(f'<g transform="translate({left + skew:g},{y:g}) skewX(-12)" fill="none" stroke="{COPPER}" '
                     f'stroke-width="{unit * 0.82:g}" stroke-linecap="round" stroke-linejoin="round">{drawing}</g>')
    parts.append("</svg>\n")
    return "".join(parts)


def main(argv):
    """Write the three files of a title."""
    folder = Path(argv[0])
    title = argv[1]
    slug = argv[2] if len(argv) > 2 else title.lower().replace(" ", "-")
    folder.mkdir(parents=True, exist_ok=True)
    (folder / f"{slug}-logo.svg").write_text(logo(slug, title), encoding="utf-8")
    (folder / f"{slug}-icon.svg").write_text(icon(slug), encoding="utf-8")
    (folder / f"{slug}-icon-small.svg").write_text(icon(slug, fine=False), encoding="utf-8")


if __name__ == "__main__":
    main(sys.argv[1:])
