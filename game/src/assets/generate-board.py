#!/usr/bin/env python3
"""Generates the pictures of the boards of Voltage Damper and of the components soldered on them.

Usage (from the repository root, Python 3 with Pillow):
    python3 -I game/src/assets/generate-board.py                     write the game resources
    python3 -I game/src/assets/generate-board.py --check             check them: same bytes twice, pixels as committed
    python3 -I game/src/assets/generate-board.py --preview <folder>  write a review picture of each board with its parts
    python3 -I game/src/assets/generate-board.py --output <folder>   write the outputs elsewhere

Everything is drawn here from the board files and from fixed seeds: no font file, no third-party material, no
generative model, so the images share the license of the repository. A picture is drawn SUPER times larger and
reduced, which smooths its edges.

The board files, boards/<name>.json (game.board), are written by hand and read here and by the game. From each one:
    boards/<name>-<column>-<row>.png         the board seen from above, ART pixels for a cell, cut in chunks of
                                             CHUNK cells, the first row at the top
    boards/<name>-<column>-<row>-normal.png  the relief of the same chunk, as a normal map (red right, green up)
    boards/<name>-map.png                    the whole board, MAP pixels for a cell, for the map of the interface

The components and the units, the same for every board:
    parts/parts.png         the components and the units seen from above with their shadow, ART pixels for a cell
    parts/parts-normal.png  their relief
    parts/parts.json        the place of each one in the two pictures (game.parts)
    effects/glow.png        a round white glow, drawn added to the frame and tinted

A board is drawn in this order: the solder mask, the copper under it (traces and the rings of the vias), the bare
pads, the holes, the silkscreen (outline and name of each footprint).
"""
import argparse
import hashlib
import io
import json
import math
from pathlib import Path
import sys

try:
    from PIL import Image, ImageChops, ImageDraw, ImageFilter
except ImportError:
    sys.exit("generate-board: Pillow is needed (python3 -m pip install Pillow)")

ROOT = Path(__file__).resolve().parents[3]
RESOURCES = ROOT / "game/src/main/resources/com/b3dgs/voltagedamper"
ART = 64
SUPER = 2
CHUNK = 16
MAP = 4
MARGIN = 16
GLOW = 128

MASK = (13, 82, 56)
MASK_COPPER = (38, 146, 98)
TIN = (198, 203, 207)
TIN_DARK = (128, 134, 140)
HOLE = (8, 20, 15)
SILK = (228, 233, 226)
GOLD = (214, 172, 74)
# Heights, 128 being the solder mask.
LEVEL = 128
H_COPPER = 150
H_PAD = 112
H_HOLE = 30
H_SILK = 140
# The slope of one level of height between two pixels, as a share of the normal.
RELIEF = 6.0
SIZES = {"small": (2, 1), "medium": (2, 2), "large": (4, 4)}

# Letters and digits of the silkscreen, as lines on a grid 4 wide and 6 high, Y down.
GLYPHS = {
    "0": [[(1, 0), (3, 0), (4, 1), (4, 5), (3, 6), (1, 6), (0, 5), (0, 1), (1, 0)]],
    "1": [[(1, 1), (2, 0), (2, 6)], [(1, 6), (3, 6)]],
    "2": [[(0, 1), (1, 0), (3, 0), (4, 1), (4, 2), (0, 6), (4, 6)]],
    "3": [[(0, 0), (4, 0), (2, 2), (3, 2), (4, 3), (4, 5), (3, 6), (1, 6), (0, 5)]],
    "4": [[(3, 6), (3, 0), (0, 4), (4, 4)]],
    "5": [[(4, 0), (0, 0), (0, 2), (3, 2), (4, 3), (4, 5), (3, 6), (0, 6)]],
    "6": [[(4, 0), (2, 0), (0, 2), (0, 5), (1, 6), (3, 6), (4, 5), (4, 4), (3, 3), (0, 3)]],
    "7": [[(0, 0), (4, 0), (1, 6)]],
    "8": [[(1, 0), (3, 0), (4, 1), (4, 2), (3, 3), (4, 4), (4, 5), (3, 6), (1, 6), (0, 5), (0, 4), (1, 3), (0, 2),
           (0, 1), (1, 0)], [(1, 3), (3, 3)]],
    "9": [[(4, 3), (1, 3), (0, 2), (0, 1), (1, 0), (3, 0), (4, 1), (4, 4), (2, 6), (0, 6)]],
    "B": [[(0, 6), (0, 0), (3, 0), (4, 1), (4, 2), (3, 3), (0, 3)], [(3, 3), (4, 4), (4, 5), (3, 6), (0, 6)]],
    "C": [[(4, 1), (3, 0), (1, 0), (0, 1), (0, 5), (1, 6), (3, 6), (4, 5)]],
    "D": [[(0, 6), (0, 0), (2, 0), (4, 2), (4, 4), (2, 6), (0, 6)]],
    "E": [[(4, 0), (0, 0), (0, 6), (4, 6)], [(0, 3), (3, 3)]],
    "F": [[(4, 0), (0, 0), (0, 6)], [(0, 3), (3, 3)]],
    "J": [[(1, 0), (4, 0)], [(3, 0), (3, 5), (2, 6), (1, 6), (0, 5)]],
    "L": [[(0, 0), (0, 6), (4, 6)]],
    "Q": [[(1, 0), (3, 0), (4, 1), (4, 5), (3, 6), (1, 6), (0, 5), (0, 1), (1, 0)], [(2, 4), (4, 6)]],
    "R": [[(0, 6), (0, 0), (3, 0), (4, 1), (4, 2), (3, 3), (0, 3)], [(2, 3), (4, 5), (4, 6)]],
    "T": [[(0, 0), (4, 0)], [(2, 0), (2, 6)]],
    "U": [[(0, 0), (0, 5), (1, 6), (3, 6), (4, 5), (4, 0)]],
    "V": [[(0, 0), (0, 4), (2, 6), (4, 4), (4, 0)]],
    "X": [[(0, 0), (4, 6)], [(4, 0), (0, 6)]],
    "Y": [[(0, 0), (2, 2), (4, 0)], [(2, 2), (2, 6)]],
    "A": [[(0, 6), (0, 2), (2, 0), (4, 2), (4, 6)], [(0, 4), (4, 4)]],
    "G": [[(4, 1), (3, 0), (1, 0), (0, 1), (0, 5), (1, 6), (3, 6), (4, 5), (4, 3), (2, 3)]],
    "H": [[(0, 0), (0, 6)], [(0, 3), (4, 3)], [(4, 0), (4, 6)]],
    "I": [[(1, 0), (3, 0)], [(2, 0), (2, 6)], [(1, 6), (3, 6)]],
    "K": [[(0, 0), (0, 6)], [(0, 3), (1, 3), (4, 0)], [(1, 3), (4, 6)]],
    "M": [[(0, 6), (0, 0), (2, 2), (4, 0), (4, 6)]],
    "N": [[(0, 6), (0, 0)], [(0, 1), (4, 5)], [(4, 6), (4, 0)]],
    "O": [[(1, 0), (3, 0), (4, 1), (4, 5), (3, 6), (1, 6), (0, 5), (0, 1), (1, 0)]],
    "P": [[(0, 6), (0, 0), (3, 0), (4, 1), (4, 2), (3, 3), (0, 3)]],
    "S": [[(4, 1), (3, 0), (1, 0), (0, 1), (0, 2), (1, 3), (3, 3), (4, 4), (4, 5), (3, 6), (1, 6), (0, 5)]],
    "W": [[(0, 0), (0, 6), (2, 4), (4, 6), (4, 0)]],
    "Z": [[(0, 0), (4, 0), (0, 6), (4, 6)]],
    " ": [],
    "-": [[(1, 3), (3, 3)]],
}


def fail(message):
    """Stop with a message."""
    sys.exit(f"generate-board: {message}")


def png(image):
    """Return the bytes of an image as a PNG file, the same for the same pixels."""
    data = io.BytesIO()
    image.save(data, "PNG", optimize=False, compress_level=9)
    return data.getvalue()


class Layer:
    """A drawing SUPER times larger than its picture: a mask of what is covered, in pixels of the picture."""

    def __init__(self, width, height):
        self.size = (width, height)
        self.image = Image.new("L", (width * SUPER, height * SUPER), 0)
        self.draw = ImageDraw.Draw(self.image)

    def line(self, points, width, value=255):
        """Draw a line with round ends and round corners."""
        scaled = [(x * SUPER, y * SUPER) for x, y in points]
        size = max(1, round(width * SUPER))
        self.draw.line(scaled, fill=value, width=size, joint="curve")
        for x, y in scaled:
            self.draw.ellipse((x - size / 2, y - size / 2, x + size / 2, y + size / 2), fill=value)

    def circle(self, x, y, radius, value=255):
        """Draw a disc."""
        self.draw.ellipse(((x - radius) * SUPER, (y - radius) * SUPER, (x + radius) * SUPER, (y + radius) * SUPER),
                          fill=value)

    def box(self, x, y, width, height, radius=0.0, value=255):
        """Draw a rectangle, its corners round or not."""
        area = (x * SUPER, y * SUPER, (x + width) * SUPER, (y + height) * SUPER)
        if radius > 0:
            self.draw.rounded_rectangle(area, radius=radius * SUPER, fill=value)
        else:
            self.draw.rectangle(area, fill=value)

    def polygon(self, points, value=255):
        """Draw a filled polygon."""
        self.draw.polygon([(x * SUPER, y * SUPER) for x, y in points], fill=value)

    def text(self, text, x, y, height, width):
        """Draw a text of the silkscreen from its top left corner, and return its width."""
        unit = height / 6.0
        left = x
        for letter in text:
            for track in GLYPHS[letter]:
                self.line([(left + px * unit, y + py * unit) for px, py in track], width)
            left += 5.6 * unit
        return left - x - 1.6 * unit

    def get(self):
        """Return the mask at the size of the picture."""
        return self.image.resize(self.size, Image.LANCZOS)


def text_width(text, height):
    """Return the width of a text of the silkscreen."""
    return (len(text) * 5.6 - 1.6) * height / 6.0


def paint(picture, mask, color):
    """Cover a picture with a color where a mask says so."""
    picture.paste(Image.new("RGB", picture.size, color), (0, 0), mask)


def level(heights, mask, height):
    """Set a height where a mask says so."""
    heights.paste(Image.new("L", heights.size, height), (0, 0), mask)


def normal_map(heights, alpha=None):
    """Return the normal map of a picture of heights: red to the right, green up, blue toward the viewer."""
    soft = heights.filter(ImageFilter.GaussianBlur(1.2))
    left = ImageChops.offset(soft, 1, 0)
    right = ImageChops.offset(soft, -1, 0)
    up = ImageChops.offset(soft, 0, 1)
    down = ImageChops.offset(soft, 0, -1)
    red = ImageChops.subtract(left, right, scale=2.0 / RELIEF, offset=128)
    green = ImageChops.subtract(down, up, scale=2.0 / RELIEF, offset=128)
    blue = Image.new("L", heights.size, 255)
    bands = [red, green, blue]
    if alpha is not None:
        flat = Image.new("L", heights.size, 128)
        bands = [Image.composite(red, flat, alpha), Image.composite(green, flat, alpha), blue, alpha]
        return Image.merge("RGBA", bands)
    return Image.merge("RGB", bands)


def shade(picture, heights, amount):
    """Darken a picture a little where its relief turns away from the light of the top left, and return it."""
    soft = heights.filter(ImageFilter.GaussianBlur(1.0))
    lit = ImageChops.subtract(ImageChops.offset(soft, -1, -1), ImageChops.offset(soft, 1, 1), scale=1.0 / amount,
                              offset=128)
    return ImageChops.overlay(picture, Image.merge("RGB", (lit, lit, lit)))


# ---------------------------------------------------------------------------------------------------------------------
# Boards


def read_board(path):
    """Read a board file and check what the drawing needs."""
    board = json.loads(path.read_text(encoding="utf-8"))
    if board.get("format") != "game.board" or board.get("version") != 1:
        fail(f"{path}: not a game.board of version 1")
    if board["width"] % CHUNK or board["height"] % CHUNK:
        fail(f"{path}: the width and the height are multiples of {CHUNK} cells")
    for footprint in board["footprints"]:
        if footprint["size"] not in SIZES:
            fail(f"{path}: unknown size {footprint['size']}")
    return board


def footprint_cells(footprint):
    """Return the width and the height of a footprint, in cells."""
    width, height = SIZES[footprint["size"]]
    return (height, width) if footprint.get("turned") else (width, height)


def footprint_pads(footprint):
    """Return the pads of a footprint, each (x, y, width, height) in cells from the bottom left of the board."""
    x, y = footprint["x"], footprint["y"]
    width, height = footprint_cells(footprint)
    if footprint["size"] == "small":
        if footprint.get("turned"):
            return [(x + 0.2, y + 0.12, 0.6, 0.5), (x + 0.2, y + 1.38, 0.6, 0.5)]
        return [(x + 0.12, y + 0.2, 0.5, 0.6), (x + 1.38, y + 0.2, 0.5, 0.6)]
    if footprint["size"] == "medium":
        return [(x + 0.1, y + 0.55, 0.55, 0.9), (x + 1.35, y + 0.55, 0.55, 0.9)]
    pads = []
    for rank in range(6):
        along = 0.75 + rank * 0.5
        pads.append((x + along - 0.13, y + 0.05, 0.26, 0.5))
        pads.append((x + along - 0.13, y + height - 0.55, 0.26, 0.5))
        pads.append((x + 0.05, y + along - 0.13, 0.5, 0.26))
        pads.append((x + width - 0.55, y + along - 0.13, 0.5, 0.26))
    return pads


def draw_board(board):
    """Return the picture of a board and the picture of its heights."""
    columns, rows = board["width"], board["height"]
    width, height = columns * ART, rows * ART

    def place(x, y):
        return x * ART, (rows - y) * ART

    copper = Layer(width, height)
    pads = Layer(width, height)
    holes = Layer(width, height)
    silk = Layer(width, height)
    gold = Layer(width, height)
    pad_boxes = []
    for footprint in board["footprints"]:
        cells_x, cells_y = footprint_cells(footprint)
        for x, y, pad_width, pad_height in footprint_pads(footprint):
            left, top = place(x, y + pad_height)
            pads.box(left, top, pad_width * ART, pad_height * ART, radius=0.06 * ART)
            copper.box(left - 3, top - 3, pad_width * ART + 6, pad_height * ART + 6, radius=0.08 * ART)
            pad_boxes.append((x, y, x + pad_width, y + pad_height))
        left, top = place(footprint["x"], footprint["y"] + cells_y)
        right, bottom = left + cells_x * ART, top + cells_y * ART
        edge = 0.09 * ART
        corner = 0.28 * ART
        for sx, sy, dx, dy in ((left, top, 1, 1), (right, top, -1, 1), (left, bottom, 1, -1), (right, bottom, -1, -1)):
            silk.line([(sx - dx * edge + dx * corner, sy - dy * edge), (sx - dx * edge, sy - dy * edge),
                       (sx - dx * edge, sy - dy * edge + dy * corner)], 0.045 * ART)
        name = footprint["id"]
        size = 0.34 * ART
        silk.text(name, left, top - edge - size - 0.1 * ART, size, 0.05 * ART)
    for trace in board["traces"]:
        points = [place(trace["points"][i], trace["points"][i + 1]) for i in range(0, len(trace["points"]), 2)]
        copper.line(points, trace["width"] * ART)
        for rank in (0, -1):
            x, y = trace["points"][rank * 2], trace["points"][rank * 2 + 1]
            if not any(box[0] <= x <= box[2] and box[1] <= y <= box[3] for box in pad_boxes):
                px, py = place(x, y)
                copper.circle(px, py, 0.26 * ART)
                pads.circle(px, py, 0.19 * ART)
                holes.circle(px, py, 0.085 * ART)
    for source in board["sources"]:
        px, py = place(source["x"], source["y"])
        copper.circle(px, py, 0.95 * ART)
        gold.circle(px, py, 0.8 * ART)
        holes.circle(px, py, 0.3 * ART)
        size = 0.34 * ART
        silk.text(source["id"], px - text_width(source["id"], size) / 2, py + 1.1 * ART, size, 0.05 * ART)
    for x, y in ((1.2, 1.2), (columns - 1.2, 1.2), (1.2, rows - 1.2), (columns - 1.2, rows - 1.2)):
        px, py = place(x, y)
        gold.circle(px, py, 0.7 * ART)
        holes.circle(px, py, 0.42 * ART)
    title = board["name"].upper() + "-1"
    size = 0.5 * ART
    silk.text(title, width - text_width(title, size) - 2.4 * ART, height - 1.45 * ART, size, 0.07 * ART)

    picture = Image.new("RGB", (width, height), MASK)
    heights = Image.new("L", (width, height), LEVEL)
    for layer, color, high in ((copper, MASK_COPPER, H_COPPER), (pads, TIN, H_PAD), (gold, GOLD, H_PAD),
                               (holes, HOLE, H_HOLE), (silk, SILK, H_SILK)):
        mask = layer.get()
        paint(picture, mask, color)
        level(heights, mask, high)
    return shade(picture, heights, 3.0), heights


def board_files(path):
    """Return the files of a board by their path in the resources: the chunks, their relief and the map."""
    board = read_board(path)
    picture, heights = draw_board(board)
    normals = normal_map(heights)
    files = {}
    size = CHUNK * ART
    for row in range(board["height"] // CHUNK):
        for column in range(board["width"] // CHUNK):
            area = (column * size, row * size, (column + 1) * size, (row + 1) * size)
            files[f"boards/{board['name']}-{column}-{row}.png"] = png(picture.crop(area))
            files[f"boards/{board['name']}-{column}-{row}-normal.png"] = png(normals.crop(area))
    small = picture.resize((board["width"] * MAP, board["height"] * MAP), Image.LANCZOS)
    files[f"boards/{board['name']}-map.png"] = png(small)
    return files, picture


# ---------------------------------------------------------------------------------------------------------------------
# Components


class Part:
    """A component or a unit seen from above, on its cells, with a margin for its shadow.

    The shadow of what turns is under it, since it turns with its picture."""

    def __init__(self, cells_x, cells_y, turns=False):
        self.turns = turns
        self.cells = (cells_x, cells_y)
        self.size = (cells_x * ART + 2 * MARGIN, cells_y * ART + 2 * MARGIN)
        self.picture = Image.new("RGB", self.size, (0, 0, 0))
        self.heights = Image.new("L", self.size, 0)
        self.cover = Image.new("L", self.size, 0)

    def layer(self):
        """Return a new layer of the size of the component."""
        return Layer(*self.size)

    def add(self, layer, color, height, soft=0.0):
        """Put a layer on the component: its color and its height, the edge of the height softened or not."""
        mask = layer.get()
        if isinstance(color, Image.Image):
            self.picture.paste(color, (0, 0), mask)
        else:
            paint(self.picture, mask, color)
        if soft > 0:
            rounded = mask.filter(ImageFilter.GaussianBlur(soft))
            high = Image.eval(rounded, lambda value: value * height // 255)
            self.heights = ImageChops.lighter(self.heights, high)
        else:
            level(self.heights, mask, height)
        self.cover = ImageChops.lighter(self.cover, mask)

    def get(self):
        """Return the picture with its shadow and its relief."""
        aside, under = (0, 0) if self.turns else (5, 7)
        shadow = ImageChops.offset(self.cover, aside, under).filter(ImageFilter.GaussianBlur(5))
        shadow = Image.eval(shadow, lambda value: value * 150 // 255)
        lit = shade(self.picture, self.heights, 2.0)
        dark = Image.merge("RGBA", (*Image.new("RGB", self.size, (0, 0, 0)).split(), shadow))
        over = Image.merge("RGBA", (*lit.split(), self.cover))
        return Image.alpha_composite(dark, over), normal_map(self.heights, self.cover)


def gradient(size, top, bottom):
    """Return a picture going from a color at the top to another at the bottom."""
    ramp = Image.linear_gradient("L").resize(size)
    return Image.composite(Image.new("RGB", size, bottom), Image.new("RGB", size, top), ramp)


def two_ends(part, turned_color, body_color, body_height, mark=None):
    """Draw a small component with two ends of tin and a body between them."""
    width, height = part.size
    ends = part.layer()
    ends.box(MARGIN + 0.14 * ART, MARGIN + 0.17 * ART, 1.72 * ART, 0.66 * ART, radius=3)
    part.add(ends, gradient(part.size, turned_color, TIN_DARK), body_height - 8, soft=1.5)
    body = part.layer()
    body.box(MARGIN + 0.5 * ART, MARGIN + 0.15 * ART, 1.0 * ART, 0.7 * ART, radius=2)
    part.add(body, body_color, body_height, soft=1.5)
    if mark is not None:
        mark(part)
    return width, height


def resistor():
    """Draw a resistor: a dark body with its value, between two ends of tin."""
    part = Part(2, 1)

    def value(target):
        text = target.layer()
        size = 0.3 * ART
        text.text("472", MARGIN + ART - text_width("472", size) / 2, MARGIN + 0.35 * ART, size, 2.2)
        target.add(text, (214, 216, 212), 201)

    two_ends(part, TIN, (26, 27, 30), 200, value)
    return part


def diode():
    """Draw a diode: a dark body with the band of its cathode."""
    part = Part(2, 1)

    def band(target):
        line = target.layer()
        line.box(MARGIN + 1.22 * ART, MARGIN + 0.15 * ART, 0.14 * ART, 0.7 * ART)
        target.add(line, (190, 194, 196), 221)

    two_ends(part, TIN, (38, 30, 28), 220, band)
    return part


def led():
    """Draw a light-emitting diode: a pale body with a round lens."""
    part = Part(2, 1)

    def lens(target):
        dome = target.layer()
        dome.circle(MARGIN + ART, MARGIN + 0.5 * ART, 0.27 * ART)
        target.add(dome, (255, 250, 214), 250, soft=3.0)

    two_ends(part, TIN, (232, 222, 164), 190, lens)
    return part


def capacitor():
    """Draw an electrolytic capacitor: an aluminium can on a dark base, with the mark of its negative side."""
    part = Part(2, 2)
    center = MARGIN + ART
    base = part.layer()
    base.polygon([(MARGIN + 0.08 * ART, MARGIN + 0.08 * ART), (MARGIN + 1.62 * ART, MARGIN + 0.08 * ART),
                  (MARGIN + 1.92 * ART, MARGIN + 0.38 * ART), (MARGIN + 1.92 * ART, MARGIN + 1.62 * ART),
                  (MARGIN + 1.62 * ART, MARGIN + 1.92 * ART), (MARGIN + 0.08 * ART, MARGIN + 1.92 * ART)])
    part.add(base, (30, 31, 34), 60, soft=1.5)
    can = part.layer()
    can.circle(center, center, 0.84 * ART)
    part.add(can, gradient(part.size, (226, 230, 234), (150, 156, 164)), 245, soft=4.0)
    mark = part.layer()
    mark.draw.chord(((center - 0.84 * ART) * SUPER, (center - 0.84 * ART) * SUPER, (center + 0.84 * ART) * SUPER,
                     (center + 0.84 * ART) * SUPER), 120, 240, fill=255)
    part.add(mark, (34, 36, 42), 245, soft=4.0)
    vent = part.layer()
    vent.line([(center - 0.3 * ART, center), (center + 0.45 * ART, center)], 2.0)
    vent.line([(center + 0.1 * ART, center - 0.35 * ART), (center + 0.1 * ART, center + 0.35 * ART)], 2.0)
    part.add(vent, (120, 126, 134), 232)
    return part


def coil():
    """Draw a coil: copper wire wound on a dark ferrite drum."""
    part = Part(2, 2)
    center = MARGIN + ART
    drum = part.layer()
    drum.box(MARGIN + 0.1 * ART, MARGIN + 0.1 * ART, 1.8 * ART, 1.8 * ART, radius=0.3 * ART)
    part.add(drum, (44, 46, 50), 150, soft=2.5)
    wire = part.layer()
    wire.circle(center, center, 0.74 * ART)
    part.add(wire, (176, 104, 44), 215, soft=4.0)
    turns = part.layer()
    for rank in range(1, 5):
        radius = (0.74 - rank * 0.09) * ART
        turns.draw.ellipse(((center - radius) * SUPER, (center - radius) * SUPER, (center + radius) * SUPER,
                            (center + radius) * SUPER), outline=255, width=3)
    part.add(turns, (228, 148, 70), 222)
    core = part.layer()
    core.circle(center, center, 0.3 * ART)
    part.add(core, (36, 38, 42), 235, soft=2.0)
    return part


def legs(part, count, length):
    """Draw the legs of a large component, on its four sides."""
    tin = part.layer()
    size = 4 * ART
    for rank in range(count):
        along = MARGIN + (0.75 + rank * 0.5) * ART - 0.09 * ART
        tin.box(along, MARGIN + 0.1 * ART, 0.18 * ART, length * ART)
        tin.box(along, MARGIN + size - (0.1 + length) * ART, 0.18 * ART, length * ART)
        tin.box(MARGIN + 0.1 * ART, along, length * ART, 0.18 * ART)
        tin.box(MARGIN + size - (0.1 + length) * ART, along, length * ART, 0.18 * ART)
    part.add(tin, gradient(part.size, TIN, TIN_DARK), 70, soft=1.0)


def microprocessor():
    """Draw a microprocessor: a dark square package with legs all around, its first pin and its name."""
    part = Part(4, 4)
    legs(part, 6, 0.6)
    body = part.layer()
    body.box(MARGIN + 0.55 * ART, MARGIN + 0.55 * ART, 2.9 * ART, 2.9 * ART, radius=0.08 * ART)
    part.add(body, (32, 33, 37), 210, soft=3.0)
    top = part.layer()
    top.box(MARGIN + 0.68 * ART, MARGIN + 0.68 * ART, 2.64 * ART, 2.64 * ART, radius=0.06 * ART)
    part.add(top, (40, 41, 46), 214)
    dot = part.layer()
    dot.circle(MARGIN + 0.98 * ART, MARGIN + 0.98 * ART, 0.11 * ART)
    part.add(dot, (24, 25, 28), 200, soft=1.0)
    text = part.layer()
    size = 0.42 * ART
    text.text("VD-8086", MARGIN + 2 * ART - text_width("VD-8086", size) / 2, MARGIN + 1.55 * ART, size, 2.4)
    part.add(text, (150, 154, 160), 215)
    return part


def transformer():
    """Draw a transformer: windings under yellow tape in a dark ferrite core, on its pins."""
    part = Part(4, 4)
    legs(part, 6, 0.45)
    core = part.layer()
    core.box(MARGIN + 0.45 * ART, MARGIN + 0.5 * ART, 3.1 * ART, 3.0 * ART, radius=0.12 * ART)
    part.add(core, (52, 50, 54), 200, soft=3.0)
    tape = part.layer()
    tape.box(MARGIN + 1.0 * ART, MARGIN + 0.42 * ART, 2.0 * ART, 3.16 * ART, radius=0.3 * ART)
    part.add(tape, gradient(part.size, (244, 206, 62), (196, 150, 30)), 250, soft=6.0)
    turns = part.layer()
    for rank in range(9):
        y = MARGIN + (0.72 + rank * 0.32) * ART
        turns.line([(MARGIN + 1.08 * ART, y), (MARGIN + 2.92 * ART, y)], 1.6)
    part.add(turns, (214, 170, 40), 252)
    gap = part.layer()
    gap.line([(MARGIN + 0.5 * ART, MARGIN + 2 * ART), (MARGIN + 0.98 * ART, MARGIN + 2 * ART)], 2.0)
    gap.line([(MARGIN + 3.02 * ART, MARGIN + 2 * ART), (MARGIN + 3.5 * ART, MARGIN + 2 * ART)], 2.0)
    part.add(gap, (28, 28, 30), 190)
    return part


def solderer():
    """Draw the Solderer, a unit facing right: a dark body on four legs of tin, with a core that lights and the iron."""
    part = Part(1, 1, turns=True)
    middle = MARGIN + 0.5 * ART
    unit = 1.3 * ART
    legs_of_unit = part.layer()
    for across in (-1, 1):
        for along in (-0.2, 0.12):
            legs_of_unit.line([(middle + along * unit, middle), (middle + (along - 0.05) * unit,
                                                                middle + across * 0.36 * unit)], 0.09 * unit)
    part.add(legs_of_unit, TIN, 170, soft=1.5)
    iron = part.layer()
    iron.polygon([(middle + 0.2 * unit, middle - 0.1 * unit), (middle + 0.2 * unit, middle + 0.1 * unit),
                  (middle + 0.56 * unit, middle + 0.02 * unit), (middle + 0.56 * unit, middle - 0.02 * unit)])
    part.add(iron, (206, 122, 66), 190, soft=1.5)
    tip = part.layer()
    tip.circle(middle + 0.54 * unit, middle, 0.06 * unit)
    part.add(tip, (255, 214, 120), 200)
    body = part.layer()
    body.box(middle - 0.36 * unit, middle - 0.24 * unit, 0.6 * unit, 0.48 * unit, radius=0.1 * unit)
    part.add(body, (48, 52, 62), 225, soft=2.0)
    stripe = part.layer()
    stripe.box(middle - 0.28 * unit, middle - 0.24 * unit, 0.07 * unit, 0.48 * unit)
    part.add(stripe, GOLD, 226)
    core = part.layer()
    core.circle(middle + 0.03 * unit, middle, 0.13 * unit)
    part.add(core, (150, 236, 255), 245, soft=2.0)
    return part


PARTS = (("resistor", resistor), ("diode", diode), ("led", led), ("capacitor", capacitor), ("coil", coil),
         ("microprocessor", microprocessor), ("transformer", transformer),
         ("solderer", solderer))


def part_files():
    """Return the files of the components: their sheet, its relief and the place of each one."""
    drawn = [(name, draw()) for name, draw in PARTS]
    width = sum(part.size[0] for _, part in drawn)
    height = max(part.size[1] for _, part in drawn)
    sheet = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    relief = Image.new("RGBA", (width, height), (128, 128, 255, 0))
    places = {}
    left = 0
    for name, part in drawn:
        picture, normals = part.get()
        sheet.paste(picture, (left, 0))
        relief.paste(normals, (left, 0))
        places[name] = {"x": left, "y": 0, "width": part.size[0], "height": part.size[1], "cells": list(part.cells)}
        left += part.size[0]
    data = {"format": "game.parts", "version": 1, "art": ART, "margin": MARGIN, "parts": places}
    return {"parts/parts.png": png(sheet), "parts/parts-normal.png": png(relief),
            "parts/parts.json": (json.dumps(data, indent=2) + "\n").encode("utf-8")}, sheet


# ---------------------------------------------------------------------------------------------------------------------
# Effects


def effect_files():
    """Return the files of the effects: the glow of a pulse of current."""
    half = (GLOW - 1) / 2
    values = []
    for row in range(GLOW):
        for column in range(GLOW):
            reach = max(0.0, 1.0 - math.hypot(column - half, row - half) / half)
            values.append(round(255 * reach * reach * (3 - 2 * reach)))
    alpha = Image.frombytes("L", (GLOW, GLOW), bytes(values))
    glow = Image.merge("RGBA", (*Image.new("RGB", (GLOW, GLOW), (255, 255, 255)).split(), alpha))
    return {"effects/glow.png": png(glow)}


# ---------------------------------------------------------------------------------------------------------------------
# Files


def provenance(names, comment):
    """Return a provenance file for generated pictures."""
    entry = {"author": "Byron 3D Games Studio", "source": "generated", "license": "GPL-3.0-or-later",
             "tools": ["Claude", "Pillow"], "comment": comment}
    return (json.dumps({"format": "game.provenance", "version": 1, "files": {name: entry for name in sorted(names)}},
                       indent=2) + "\n").encode("utf-8")


def generate(resources):
    """Return every generated file by its path in the resources, and the pictures of the preview."""
    files = {}
    previews = {}
    parts, sheet = part_files()
    files.update(parts)
    files.update(effect_files())
    boards = sorted((resources / "boards").glob("*.json"))
    boards = [path for path in boards if path.name != "provenance.json"]
    if not boards:
        fail(f"no board file in {resources / 'boards'}")
    written = []
    for path in boards:
        board, picture = board_files(path)
        files.update(board)
        written += [Path(name).name for name in board]
        previews[path.stem] = (json.loads(path.read_text(encoding="utf-8")), picture, sheet, json.loads(
            parts["parts/parts.json"]))
    hand = {"author": "Byron 3D Games Studio", "source": "hand-made", "license": "GPL-3.0-or-later",
            "tools": ["Claude"], "comment": "The layout of a board, written by hand"}
    boards_provenance = json.loads(provenance(written, "Written by game/src/assets/generate-board.py"))
    for path in boards:
        boards_provenance["files"][path.name] = hand
    boards_provenance["files"] = dict(sorted(boards_provenance["files"].items()))
    files["boards/provenance.json"] = (json.dumps(boards_provenance, indent=2) + "\n").encode("utf-8")
    files["parts/provenance.json"] = provenance(["parts.png", "parts-normal.png", "parts.json"],
                                                "Written by game/src/assets/generate-board.py")
    files["effects/provenance.json"] = provenance(["glow.png"],
                                                  "Written by game/src/assets/generate-board.py")
    return files, previews


def preview(folder, previews):
    """Write a picture of each board with its components on their footprints."""
    folder.mkdir(parents=True, exist_ok=True)
    for name, (board, picture, sheet, parts) in previews.items():
        whole = picture.convert("RGBA")
        footprints = {footprint["id"]: footprint for footprint in board["footprints"]}
        for placed in board["parts"]:
            footprint = footprints[placed["footprint"]]
            place = parts["parts"][placed["part"]]
            image = sheet.crop((place["x"], place["y"], place["x"] + place["width"], place["y"] + place["height"]))
            cells_x, cells_y = footprint_cells(footprint)
            if footprint.get("turned"):
                image = image.rotate(90, expand=True)
            left = footprint["x"] * ART - MARGIN
            top = (board["height"] - footprint["y"] - cells_y) * ART - MARGIN
            whole.alpha_composite(image, (left, top))
        whole.convert("RGB").save(folder / f"{name}.png")


def main(argv):
    """Write, check or preview the files."""
    parser = argparse.ArgumentParser(description="Generate the pictures of the boards and of the components.")
    parser.add_argument("--check", action="store_true", help="check the committed files instead of writing them")
    parser.add_argument("--preview", help="folder of the review pictures")
    parser.add_argument("--output", help="folder written instead of the game resources")
    args = parser.parse_args(argv)
    files, previews = generate(RESOURCES)
    if args.preview:
        preview(Path(args.preview), previews)
        return
    if args.check:
        again, _ = generate(RESOURCES)
        problems = [name for name in files if hashlib.sha256(files[name]).digest()
                    != hashlib.sha256(again[name]).digest()]
        for name, data in files.items():
            path = RESOURCES / name
            if not path.is_file():
                problems.append(f"{name}: missing")
            elif name.endswith(".png"):
                with Image.open(path) as committed, Image.open(io.BytesIO(data)) as made:
                    if committed.size != made.size or committed.convert("RGBA").tobytes() != made.convert(
                            "RGBA").tobytes():
                        problems.append(f"{name}: not the committed pixels")
            elif path.read_bytes() != data:
                problems.append(f"{name}: not the committed content")
        if problems:
            fail("\n".join(problems))
        print(f"OK: {len(files)} file(s) as committed")
        return
    target = Path(args.output) if args.output else RESOURCES
    for name, data in files.items():
        path = target / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
    print(f"Wrote {len(files)} file(s) to {target}")


if __name__ == "__main__":
    main(sys.argv[1:])
