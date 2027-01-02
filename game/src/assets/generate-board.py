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

The source of a board, game/src/assets/boards/<name>.json, is written by hand: its size, its footprints, its power
sources, its traces and the components in place, as the game reads them, and four members for this script only:
    nets   pairs of points joined here by a trace, routed around what is already there
    turned true to add each of these traces a second time after half a turn of the board, so that both players have the
           same ones
    decor  what is soldered or printed on the board and never played: pin headers, test points, labels
    fill   the seed and the density of the small decor scattered over the free places
From each one, with every theme of themes/themes.json (game.themes, written by hand, read here and by the game):
    boards/<name>.json                       the board the game reads (game.board): the source with the routed nets
    boards/<name>-<theme>-<column>-<row>.png the board seen from above, ART pixels for a cell, cut in chunks of
                                             CHUNK cells, the first row at the top, in the colors of the theme
    boards/<name>-<column>-<row>-normal.png  the relief of the same chunk, as a normal map (red right, green up)
    boards/<name>-<theme>-map.png            the whole board, MAP pixels for a cell, for the map of the interface

The components and the units, the same for every board:
    parts/parts.png         the components and the units seen from above, ART pixels for a cell, dark where they touch
                            the board: the game draws the shadows the lamp throws
    parts/parts-normal.png  their relief
    parts/parts-shadow.png  their shadow on the board, soft, at the same places
    parts/parts.json        the place of each one in the three pictures (game.parts)
    effects/glow.png        a round white glow, drawn added to the frame and tinted
    effects/noise.png       a gray noise that repeats, where the solder melts first
    fonts/silk.json         the letters of the silkscreen as lines (game.font), which the interface draws its texts with

A board is drawn in this order: the solder mask, the copper under it (traces, wires and the rings of the vias), the
bare pads, the gold, the holes, the small soldered decor, the silkscreen (outline and name of each footprint).
"""
import argparse
import hashlib
import heapq
import io
import json
import math
import random
from pathlib import Path
import sys
import unicodedata

try:
    from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageOps
except ImportError:
    sys.exit("generate-board: Pillow is needed (python3 -m pip install Pillow)")

ROOT = Path(__file__).resolve().parents[3]
RESOURCES = ROOT / "game/src/main/resources/com/b3dgs/voltagedamper"
SOURCES = ROOT / "game/src/assets/boards"
ART = 64
SUPER = 2
CHUNK = 16
MAP = 4
MARGIN = 16
GLOW = 128
NOISE = 64
DROPS = 128

TIN = (198, 203, 207)
TIN_DARK = (128, 134, 140)
GOLD = (214, 172, 74)
BODY_DARK = (30, 31, 35)
BODY_TAN = (190, 156, 108)
# Parts of a cell of the grid that says what is taken on a board, and steps of the router in a cell.
GRID = 4
STEPS = 2
# Width of a routed net and of a wire of the decor, in cells.
NET_WIDTH = 0.16
WIRE_WIDTH = 0.09
# Heights, 128 being the solder mask.
LEVEL = 128
H_COPPER = 150
H_PAD = 112
H_HOLE = 30
H_SILK = 140
H_BODY = 196
H_LEG = 150
# The slope of one level of height between two pixels, as a share of the normal.
RELIEF = 6.0
# The softness of the shadow under what touches the board and of the one the lamp throws, in pixels, and the opacity of
# the first, from 0 to 255.
CONTACT = 3
SOFT_SHADOW = 5
CONTACT_DARK = 130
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
    "+": [[(0, 3), (4, 3)], [(2, 1), (2, 5)]],
    "/": [[(0, 6), (4, 0)]],
    ".": [[(2, 6), (2, 6)]],
    ",": [[(2, 5), (1, 7)]],
    ":": [[(2, 2), (2, 2)], [(2, 5), (2, 5)]],
    "'": [[(2, 0), (2, 1)]],
    "!": [[(2, 0), (2, 4)], [(2, 6), (2, 6)]],
    "?": [[(0, 1), (1, 0), (3, 0), (4, 1), (4, 2), (2, 3), (2, 4)], [(2, 6), (2, 6)]],
    "(": [[(3, 0), (2, 1), (2, 5), (3, 6)]],
    ")": [[(1, 0), (2, 1), (2, 5), (1, 6)]],
    "%": [[(0, 6), (4, 0)], [(0, 1), (1, 1)], [(3, 5), (4, 5)]],
}
# The accents, over or under the letter they join, by their Unicode name.
ACCENTS = {
    "\u0300": [[(1, -2), (2, -1)]],
    "\u0301": [[(3, -2), (2, -1)]],
    "\u0302": [[(1, -1), (2, -2), (3, -1)]],
    "\u0303": [[(0, -1), (1, -2), (3, -1), (4, -2)]],
    "\u0308": [[(1, -1), (1, -1)], [(3, -1), (3, -1)]],
    "\u0327": [[(2, 6), (2, 7), (1, 8)]],
}
# The letters with an accent the texts of the game can use, its capitals only as the letters of the silkscreen.
ACCENTED = "ÀÁÂÃÄÇÈÉÊËÌÍÎÏÑÒÓÔÕÖÙÚÛÜ"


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
    """Read the source of a board and check what the drawing needs."""
    board = json.loads(path.read_text(encoding="utf-8"))
    if board.get("format") != "game.board" or board.get("version") != 1:
        fail(f"{path}: not a game.board of version 1")
    if board["width"] % CHUNK or board["height"] % CHUNK:
        fail(f"{path}: the width and the height are multiples of {CHUNK} cells")
    for footprint in board["footprints"]:
        if footprint["size"] not in SIZES:
            fail(f"{path}: unknown size {footprint['size']}")
    return board


def read_themes(resources):
    """Read the themes: the colors of a board, of its lights and of its interface."""
    path = resources / "themes/themes.json"
    themes = json.loads(path.read_text(encoding="utf-8"))
    if themes.get("format") != "game.themes" or themes.get("version") != 1 or not themes.get("themes"):
        fail(f"{path}: not a game.themes of version 1 with a theme")
    for theme in themes["themes"]:
        if theme["finish"] not in ("tin", "gold"):
            fail(f"{path}: unknown finish {theme['finish']}")
    return themes["themes"]


def rgb(color):
    """Return the red, green and blue of a color written #rrggbb."""
    return tuple(int(color[index:index + 2], 16) for index in (1, 3, 5))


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


def pairs(points):
    """Return the points of a flat list x, y, x, y."""
    return [(points[index], points[index + 1]) for index in range(0, len(points), 2)]


# ---------------------------------------------------------------------------------------------------------------------
# Dressing: the nets routed and the free places filled


class Space:
    """What is taken on a board, on a grid of GRID parts per cell."""

    def __init__(self, columns, rows):
        self.width, self.height = columns * GRID, rows * GRID
        self.taken = bytearray(self.width * self.height)

    def area(self, left, bottom, right, top):
        """Return the parts of the grid whose center is in a rectangle of cells, kept on the board."""
        first_x, last_x = max(0, math.ceil(left * GRID - 0.5)), min(self.width - 1, math.floor(right * GRID - 0.5))
        first_y, last_y = max(0, math.ceil(bottom * GRID - 0.5)), min(self.height - 1, math.floor(top * GRID - 0.5))
        return [(x, y) for y in range(first_y, last_y + 1) for x in range(first_x, last_x + 1)]

    def box(self, left, bottom, right, top):
        """Take a rectangle."""
        for x, y in self.area(left, bottom, right, top):
            self.taken[y * self.width + x] = 1

    def disc(self, x, y, radius):
        """Take a disc."""
        for grid_x, grid_y in self.area(x - radius, y - radius, x + radius, y + radius):
            if math.hypot((grid_x + 0.5) / GRID - x, (grid_y + 0.5) / GRID - y) <= radius:
                self.taken[grid_y * self.width + grid_x] = 1

    def line(self, points, radius):
        """Take a line and what is nearer than a distance from it."""
        for (x1, y1), (x2, y2) in zip(points, points[1:]):
            count = max(1, math.ceil(math.hypot(x2 - x1, y2 - y1) * GRID))
            for rank in range(count + 1):
                self.disc(x1 + (x2 - x1) * rank / count, y1 + (y2 - y1) * rank / count, radius)

    def turn(self):
        """Take also, for everything that is taken, its place after half a turn of the board."""
        self.taken = bytearray(one | other for one, other in zip(self.taken, reversed(self.taken)))

    def free(self, left, bottom, right, top):
        """Tell if a rectangle is on the board and nothing of it is taken."""
        if left < 0 or bottom < 0 or right > self.width / GRID or top > self.height / GRID:
            return False
        return not any(self.taken[y * self.width + x] for x, y in self.area(left, bottom, right, top))

    def free_at(self, x, y, radius):
        """Tell if the square around a point is free."""
        return self.free(x - radius, y - radius, x + radius, y + radius)

    def free_line(self, points, radius):
        """Tell if a line is free."""
        for (x1, y1), (x2, y2) in zip(points, points[1:]):
            count = max(1, math.ceil(math.hypot(x2 - x1, y2 - y1) * GRID))
            if not all(self.free_at(x1 + (x2 - x1) * rank / count, y1 + (y2 - y1) * rank / count, radius)
                       for rank in range(count + 1)):
                return False
        return True


def decor_points(item):
    """Return the centers of the pins of a header, from its first one."""
    step = (0.0, 1.0) if item.get("turned") else (1.0, 0.0)
    return [(item["x"] + rank * step[0], item["y"] + rank * step[1]) for rank in range(item["count"])]


def take_decor(space, item):
    """Take the place of a piece of decor."""
    kind = item["kind"]
    if kind == "header":
        points = decor_points(item)
        space.box(points[0][0] - 0.75, points[0][1] - 0.75, points[-1][0] + 0.75, points[-1][1] + 0.75)
    elif kind == "label":
        size = item.get("size", 0.34)
        half = text_width(item["text"], size) / 2
        space.box(item["x"] - half - 0.15, item["y"] - size / 2 - 0.15, item["x"] + half + 0.15,
                  item["y"] + size / 2 + 0.15)
    elif kind == "wire":
        space.line(pairs(item["points"]), 0.22)
    else:
        reach = {"chip": (0.62, 0.42), "sot": (0.62, 0.62), "crystal": (0.75, 0.45), "via": (0.36, 0.36),
                 "testpoint": (0.5, 0.5)}[kind]
        reach = reach[::-1] if item.get("turned") else reach
        space.box(item["x"] - reach[0], item["y"] - reach[1], item["x"] + reach[0], item["y"] + reach[1])
        if item.get("text"):
            space.box(item["x"] - 0.7, item["y"] + 0.4, item["x"] + 0.7, item["y"] + 1.0)


def take_board(board):
    """Return what the source of a board takes: footprints with their names, sources, traces, holes, decor, edges."""
    columns, rows = board["width"], board["height"]
    space = Space(columns, rows)
    for footprint in board["footprints"]:
        width, height = footprint_cells(footprint)
        space.box(footprint["x"] - 0.3, footprint["y"] - 0.3, footprint["x"] + width + 0.3,
                  footprint["y"] + height + 0.3)
        space.box(footprint["x"] - 0.2, footprint["y"] + height, footprint["x"] + 1.8, footprint["y"] + height + 0.75)
    for source in board["sources"]:
        space.disc(source["x"], source["y"], 1.25)
        space.box(source["x"] - 1.0, source["y"] - 1.7, source["x"] + 1.0, source["y"] - 1.0)
    for x, y in ((1.2, 1.2), (columns - 1.2, 1.2), (1.2, rows - 1.2), (columns - 1.2, rows - 1.2)):
        space.disc(x, y, 1.1)
    space.box(columns / 2 - 3.5, 0.5, columns / 2 + 3.5, 1.6)
    for trace in board["traces"]:
        space.line(pairs(trace["points"]), trace["width"] / 2 + 0.28)
    for item in board.get("decor", []):
        take_decor(space, item)
    for left, bottom, right, top in ((0, 0, columns, 0.45), (0, rows - 0.45, columns, rows), (0, 0, 0.45, rows),
                                     (columns - 0.45, 0, columns, rows)):
        space.box(left, bottom, right, top)
    return space


def route(space, start, goal, columns, rows):
    """Return the points of a trace from a point to another, around what is taken, in lines of 45 degrees."""
    directions = ((1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1))

    def node(point):
        return round(point[0] * STEPS), round(point[1] * STEPS)

    def near(place, point):
        return math.hypot(place[0] / STEPS - point[0], place[1] / STEPS - point[1]) <= 0.8

    first, last = node(start), node(goal)
    best = {(first, None): 0.0}
    came = {}
    queue = [(0.0, 0, first, None)]
    count = 0
    found = None
    while queue:
        _, _, place, heading = heapq.heappop(queue)
        if place == last:
            found = (place, heading)
            break
        cost = best[(place, heading)]
        for turn, (dx, dy) in enumerate(directions):
            bend = 0 if heading is None else min((turn - heading) % 8, (heading - turn) % 8)
            if bend > 1:
                continue
            target = (place[0] + dx, place[1] + dy)
            if not (0 < target[0] < columns * STEPS and 0 < target[1] < rows * STEPS):
                continue
            x, y = target[0] / STEPS, target[1] / STEPS
            if not (near(target, start) or near(target, goal) or space.free_at(x, y, 0.2)):
                continue
            if dx and dy and not (near(target, start) or near(target, goal)
                                  or space.free_at(x - dx / (2 * STEPS), y - dy / (2 * STEPS), 0.2)):
                continue
            step = cost + math.hypot(dx, dy) + 0.6 * bend
            if step < best.get((target, turn), math.inf):
                best[(target, turn)] = step
                came[(target, turn)] = (place, heading)
                count += 1
                ahead = math.hypot(target[0] - last[0], target[1] - last[1])
                heapq.heappush(queue, (step + ahead, count, target, turn))
    if found is None:
        return None
    path = []
    state = found
    while state is not None:
        path.append((state[0][0] / STEPS, state[0][1] / STEPS))
        state = came.get(state)
    path.reverse()
    points = [tuple(start)] + [point for point in path if point not in (tuple(start), tuple(goal))] + [tuple(goal)]
    kept = [points[0]]
    for before, point, after in zip(points, points[1:], points[2:]):
        cross = (point[0] - before[0]) * (after[1] - point[1]) - (point[1] - before[1]) * (after[0] - point[0])
        if abs(cross) > 1e-9:
            kept.append(point)
    kept.append(points[-1])
    return kept


def fill_decor(space, fill):
    """Return the small decor scattered over the free places of a board, the same for the same seed."""
    chance = random.Random(fill["seed"])
    columns, rows = space.width // GRID, space.height // GRID
    places = [(x + 0.5, y + 0.5) for y in range(rows) for x in range(columns)]
    chance.shuffle(places)
    decor = []
    points = 0
    for x, y in places:
        if chance.random() >= fill["density"]:
            continue
        kind = chance.choice(("chip", "chip", "chip", "chip", "sot", "via", "via", "testpoint", "crystal"))
        turned = chance.random() < 0.5
        item = {"kind": kind, "x": x, "y": y}
        if kind == "chip":
            item["body"] = chance.choice(("tan", "tan", "dark"))
        if kind in ("chip", "sot", "crystal") and turned:
            item["turned"] = True
        reach = {"chip": (0.72, 0.5), "sot": (0.72, 0.72), "crystal": (0.85, 0.55), "via": (0.45, 0.45),
                 "testpoint": (0.6, 0.6)}[kind]
        reach = reach[::-1] if item.get("turned") else reach
        if not space.free(x - reach[0], y - reach[1], x + reach[0], y + reach[1]):
            continue
        if kind == "testpoint":
            if not space.free(x - 0.7, y + 0.4, x + 0.7, y + 1.0):
                continue
            points += 1
            item["text"] = f"TP{points}"
        take_decor(space, item)
        decor.append(item)
        if kind in ("chip", "sot", "crystal"):
            along = (0.0, 1.0) if item.get("turned") else (1.0, 0.0)
            ends = [(-1, 0.3), (1, 0.3)] if kind != "sot" else [(1, 0.0)]
            for side, _ in ends:
                length = chance.choice((1.0, 1.5, 2.0, 2.5))
                reach_out = 0.62 if kind != "crystal" else 0.75
                begin = (x + side * along[0] * reach_out, y + side * along[1] * reach_out)
                bend = (begin[0] + side * along[0] * 0.5, begin[1] + side * along[1] * 0.5)
                slant = chance.choice((-1, 0, 1))
                end = (bend[0] + side * along[0] * length + slant * along[1] * length,
                       bend[1] + side * along[1] * length + slant * along[0] * length)
                wire = [begin, bend, end]
                if space.free_line([bend, end], 0.2) and space.free_at(end[0], end[1], 0.4):
                    start = (x + side * along[0] * 0.3, y + side * along[1] * 0.3)
                    flat = [round(value, 3) for point in [start] + wire for value in point]
                    decor.append({"kind": "wire", "points": flat})
                    decor.append({"kind": "via", "x": round(end[0], 3), "y": round(end[1], 3)})
                    space.line(wire, 0.22)
                    space.disc(end[0], end[1], 0.4)
    return decor


def dress(source):
    """Return the board the game reads and the decor drawn on it, from the source of a board."""
    space = take_board(source)
    traces = [dict(trace) for trace in source["traces"]]
    turned = source.get("turned", False)
    if turned:
        space.turn()
    for net in source.get("nets", []):
        points = route(space, net["from"], net["to"], source["width"], source["height"])
        if points is None:
            fail(f"{source['name']}: no way from {net['from']} to {net['to']}")
        ways = [points]
        if turned:
            ways.append([(source["width"] - x, source["height"] - y) for x, y in points])
        for way in ways:
            space.line(way, net.get("width", NET_WIDTH) / 2 + 0.28)
            traces.append({"width": net.get("width", NET_WIDTH),
                           "points": [round(value, 3) for point in way for value in point]})
    decor = list(source.get("decor", []))
    for unit in source.get("units", []):
        space.disc(unit["x"] + 0.5, unit["y"] + 0.5, 0.7)
    if "fill" in source:
        decor += fill_decor(space, source["fill"])
    board = {key: source[key] for key in ("format", "version", "name", "width", "height", "footprints", "sources")}
    board["traces"] = traces
    board["parts"] = source["parts"]
    for key in ("units", "humid", "lit"):
        if key in source:
            board[key] = source[key]
    return board, decor


# ---------------------------------------------------------------------------------------------------------------------
# Boards


def draw_decor(item, place, layers):
    """Draw a piece of decor on the layers of a board."""
    kind = item["kind"]
    copper, pads, gold, holes, silk, dark, tan, legs = (layers[name] for name in (
        "copper", "pads", "gold", "holes", "silk", "dark", "tan", "legs"))
    if kind == "wire":
        copper.line([place(x, y) for x, y in pairs(item["points"])], WIRE_WIDTH * ART)
        return
    if kind == "header":
        points = [place(x, y) for x, y in decor_points(item)]
        for rank, (px, py) in enumerate(points):
            copper.circle(px, py, 0.36 * ART)
            if rank == 0:
                gold.box(px - 0.27 * ART, py - 0.27 * ART, 0.54 * ART, 0.54 * ART, radius=0.05 * ART)
            else:
                gold.circle(px, py, 0.28 * ART)
            holes.circle(px, py, 0.12 * ART)
        left, right = min(px for px, _ in points) - 0.5 * ART, max(px for px, _ in points) + 0.5 * ART
        top, bottom = min(py for _, py in points) - 0.5 * ART, max(py for _, py in points) + 0.5 * ART
        silk.line([(left, top), (right, top), (right, bottom), (left, bottom), (left, top)], 0.045 * ART)
        if item.get("text"):
            size = 0.34 * ART
            silk.text(item["text"], left, top - size - 0.14 * ART, size, 0.05 * ART)
        return
    px, py = place(item["x"], item["y"])
    if kind == "label":
        size = item.get("size", 0.34) * ART
        silk.text(item["text"], px - text_width(item["text"], size) / 2, py - size / 2, size, 0.14 * size)
        return
    if kind == "via":
        copper.circle(px, py, 0.2 * ART)
        pads.circle(px, py, 0.14 * ART)
        holes.circle(px, py, 0.065 * ART)
        return
    if kind == "testpoint":
        copper.circle(px, py, 0.32 * ART)
        gold.circle(px, py, 0.24 * ART)
        if item.get("text"):
            size = 0.26 * ART
            silk.text(item["text"], px - text_width(item["text"], size) / 2, py - 0.42 * ART - size, size, 0.04 * ART)
        return

    def box(layer, along, across, length, width, radius=0.0):
        """Draw a rectangle from the center of the decor, along its length and across it."""
        if item.get("turned"):
            layer.box(px + (across - width / 2) * ART, py - (along + length / 2) * ART, width * ART, length * ART,
                      radius * ART)
        else:
            layer.box(px + (along - length / 2) * ART, py + (across - width / 2) * ART, length * ART, width * ART,
                      radius * ART)

    if kind == "chip":
        box(copper, 0.0, 0.0, 0.96, 0.5, 0.06)
        box(legs, -0.3, 0.0, 0.22, 0.4, 0.03)
        box(legs, 0.3, 0.0, 0.22, 0.4, 0.03)
        box(tan if item.get("body") == "tan" else dark, 0.0, 0.0, 0.42, 0.4, 0.02)
    elif kind == "crystal":
        box(copper, 0.0, 0.0, 1.3, 0.62, 0.3)
        box(legs, 0.0, 0.0, 1.16, 0.5, 0.25)
    else:
        for along in (-0.24, 0.24):
            box(pads, along, -0.36, 0.2, 0.3, 0.03)
            box(legs, along, -0.26, 0.16, 0.24)
        box(pads, 0.0, 0.36, 0.2, 0.3, 0.03)
        box(legs, 0.0, 0.26, 0.16, 0.24)
        box(dark, 0.0, 0.0, 0.74, 0.4, 0.03)


def draw_board(board, decor):
    """Return the masks of the layers of a board, in the order they are painted, and its heights."""
    columns, rows = board["width"], board["height"]
    width, height = columns * ART, rows * ART

    def place(x, y):
        return x * ART, (rows - y) * ART

    layers = {name: Layer(width, height) for name in ("copper", "pads", "gold", "holes", "legs", "dark", "tan",
                                                      "silk")}
    copper, pads, holes, silk, gold = (layers[name] for name in ("copper", "pads", "holes", "silk", "gold"))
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
    ends = [(x, y) for item in decor if item["kind"] == "header" for x, y in decor_points(item)]
    ends += [(item["x"], item["y"]) for item in decor if item["kind"] == "testpoint"]
    for trace in board["traces"]:
        points = [place(x, y) for x, y in pairs(trace["points"])]
        copper.line(points, trace["width"] * ART)
        for rank in (0, -1):
            x, y = trace["points"][rank * 2], trace["points"][rank * 2 + 1]
            on_pad = any(box[0] <= x <= box[2] and box[1] <= y <= box[3] for box in pad_boxes)
            if not on_pad and not any(math.hypot(x - end[0], y - end[1]) < 0.3 for end in ends):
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
    silk.text(title, (width - text_width(title, size)) / 2, height - 1.3 * ART, size, 0.07 * ART)
    for item in decor:
        draw_decor(item, place, layers)

    masks = {name: layer.get() for name, layer in layers.items()}
    heights = Image.new("L", (width, height), LEVEL)
    for name, high in (("copper", H_COPPER), ("pads", H_PAD), ("gold", H_PAD), ("holes", H_HOLE), ("legs", H_LEG),
                       ("dark", H_BODY), ("tan", H_BODY), ("silk", H_SILK)):
        level(heights, masks[name], high)
    return masks, heights


def paint_board(masks, heights, theme):
    """Return the picture of a board in the colors of a theme."""
    mask = rgb(theme["mask"])
    finish = TIN if theme["finish"] == "tin" else GOLD
    hole = tuple(value // 5 for value in mask)
    picture = Image.new("RGB", heights.size, mask)
    for name, color in (("copper", rgb(theme["copper"])), ("pads", finish), ("gold", GOLD), ("holes", hole),
                        ("silk", rgb(theme["silk"]))):
        paint(picture, masks[name], color)
    touching = ImageChops.lighter(masks["legs"], ImageChops.lighter(masks["dark"], masks["tan"]))
    touching = touching.filter(ImageFilter.GaussianBlur(CONTACT))
    paint(picture, Image.eval(touching, lambda value: value * CONTACT_DARK // 255), (0, 0, 0))
    for name, color in (("legs", TIN), ("dark", BODY_DARK), ("tan", BODY_TAN)):
        paint(picture, masks[name], color)
    return shade(picture, heights, 3.0)


def board_files(path, themes):
    """Return the files of a board by their path in the resources, its board for the game and its first picture."""
    board, decor = dress(read_board(path))
    masks, heights = draw_board(board, decor)
    normals = normal_map(heights)
    name = board["name"]
    files = {f"boards/{name}.json": (json.dumps(board, indent=1) + "\n").encode("utf-8")}
    size = CHUNK * ART
    areas = {(column, row): (column * size, row * size, (column + 1) * size, (row + 1) * size)
             for row in range(board["height"] // CHUNK) for column in range(board["width"] // CHUNK)}
    for (column, row), area in areas.items():
        files[f"boards/{name}-{column}-{row}-normal.png"] = png(normals.crop(area))
    first = None
    for theme in themes:
        picture = paint_board(masks, heights, theme)
        first = picture if first is None else first
        for (column, row), area in areas.items():
            files[f"boards/{name}-{theme['name']}-{column}-{row}.png"] = png(picture.crop(area))
        small = picture.resize((board["width"] * MAP, board["height"] * MAP), Image.LANCZOS)
        files[f"boards/{name}-{theme['name']}-map.png"] = png(small)
    return files, board, first


# ---------------------------------------------------------------------------------------------------------------------
# Components


class Part:
    """A component or a unit seen from above, on its cells, with a margin for its shadow."""

    def __init__(self, cells_x, cells_y):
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
        """Return the picture, dark where it touches the board, its relief, and the shadow the lamp throws."""
        contact = self.cover.filter(ImageFilter.GaussianBlur(CONTACT))
        contact = Image.eval(contact, lambda value: value * CONTACT_DARK // 255)
        lit = shade(self.picture, self.heights, 2.0)
        black = Image.new("RGB", self.size, (0, 0, 0)).split()
        over = Image.merge("RGBA", (*lit.split(), self.cover))
        shadow = Image.merge("RGBA", (*black, self.cover.filter(ImageFilter.GaussianBlur(SOFT_SHADOW))))
        return (Image.alpha_composite(Image.merge("RGBA", (*black, contact)), over),
                normal_map(self.heights, self.cover), shadow)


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


def fuse():
    """Draw a fuse: a pale ceramic body with its rating, between two ends of tin."""
    part = Part(2, 1)

    def rating(target):
        text = target.layer()
        size = 0.3 * ART
        text.text("2A", MARGIN + ART - text_width("2A", size) / 2, MARGIN + 0.35 * ART, size, 2.2)
        target.add(text, (60, 64, 70), 201)

    two_ends(part, TIN, (226, 224, 214), 200, rating)
    return part


def transistor():
    """Draw a power transistor: a dark package on its metal tab, with three legs."""
    part = Part(2, 2)
    tab = part.layer()
    tab.box(MARGIN + 0.2 * ART, MARGIN + 0.1 * ART, 1.6 * ART, 1.1 * ART, radius=0.06 * ART)
    part.add(tab, gradient(part.size, TIN, TIN_DARK), 110, soft=1.5)
    legs_ = part.layer()
    for rank in range(3):
        legs_.box(MARGIN + (0.42 + rank * 0.5) * ART, MARGIN + 1.3 * ART, 0.16 * ART, 0.62 * ART)
    part.add(legs_, gradient(part.size, TIN, TIN_DARK), 90, soft=1.0)
    body = part.layer()
    body.box(MARGIN + 0.3 * ART, MARGIN + 0.45 * ART, 1.4 * ART, 1.1 * ART, radius=0.06 * ART)
    part.add(body, (30, 31, 35), 215, soft=3.0)
    dot = part.layer()
    dot.circle(MARGIN + 0.55 * ART, MARGIN + 1.3 * ART, 0.08 * ART)
    part.add(dot, (22, 23, 26), 205, soft=1.0)
    text = part.layer()
    size = 0.26 * ART
    text.text("VD40", MARGIN + ART - text_width("VD40", size) / 2, MARGIN + 0.75 * ART, size, 2.0)
    part.add(text, (150, 154, 160), 216)
    return part


def solderer():
    """Draw the Solderer, a unit facing right: a dark body on four legs of tin, with a core that lights and the iron."""
    part = Part(1, 1)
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


def smelter():
    """Draw the Smelter, a unit facing right: a wide body of copper on two tracks, a hot crucible and two jaws."""
    part = Part(1, 1)
    middle = MARGIN + 0.5 * ART
    unit = 1.3 * ART
    tracks = part.layer()
    for across in (-1, 1):
        tracks.box(middle - 0.42 * unit, middle + across * 0.31 * unit - 0.09 * unit, 0.74 * unit, 0.18 * unit,
                   radius=0.07 * unit)
    part.add(tracks, (38, 40, 46), 165, soft=1.5)
    jaws = part.layer()
    for across in (-1, 1):
        jaws.polygon([(middle + 0.24 * unit, middle + across * 0.08 * unit),
                      (middle + 0.24 * unit, middle + across * 0.24 * unit),
                      (middle + 0.56 * unit, middle + across * 0.13 * unit),
                      (middle + 0.56 * unit, middle + across * 0.06 * unit)])
    part.add(jaws, TIN, 185, soft=1.5)
    body = part.layer()
    body.box(middle - 0.36 * unit, middle - 0.26 * unit, 0.64 * unit, 0.52 * unit, radius=0.12 * unit)
    part.add(body, (176, 96, 52), 225, soft=2.0)
    rim = part.layer()
    rim.circle(middle - 0.02 * unit, middle, 0.18 * unit)
    part.add(rim, (58, 44, 40), 235, soft=1.5)
    core = part.layer()
    core.circle(middle - 0.02 * unit, middle, 0.12 * unit)
    part.add(core, (255, 176, 74), 215, soft=2.0)
    return part


def static():
    """Draw the Static, a unit facing right: a dark plate with spikes of tin all around and two prongs that touch."""
    part = Part(1, 1)
    middle = MARGIN + 0.5 * ART
    unit = 1.3 * ART
    spikes = part.layer()
    for across in (-1, 1):
        for along in (-0.26, -0.04):
            spikes.polygon([(middle + (along - 0.07) * unit, middle + across * 0.2 * unit),
                            (middle + (along + 0.07) * unit, middle + across * 0.2 * unit),
                            (middle + (along - 0.06) * unit, middle + across * 0.44 * unit)])
        spikes.polygon([(middle + 0.14 * unit, middle + across * 0.24 * unit),
                        (middle + 0.18 * unit, middle + across * 0.08 * unit),
                        (middle + 0.56 * unit, middle + across * 0.15 * unit)])
    part.add(spikes, TIN, 180, soft=1.5)
    body = part.layer()
    body.polygon([(middle - 0.38 * unit, middle - 0.14 * unit), (middle - 0.24 * unit, middle - 0.28 * unit),
                  (middle + 0.16 * unit, middle - 0.24 * unit), (middle + 0.3 * unit, middle),
                  (middle + 0.16 * unit, middle + 0.24 * unit), (middle - 0.24 * unit, middle + 0.28 * unit),
                  (middle - 0.38 * unit, middle + 0.14 * unit)])
    part.add(body, (58, 54, 70), 225, soft=2.0)
    core = part.layer()
    core.polygon([(middle - 0.18 * unit, middle - 0.03 * unit), (middle + 0.02 * unit, middle - 0.15 * unit),
                  (middle - 0.02 * unit, middle - 0.02 * unit), (middle + 0.14 * unit, middle + 0.02 * unit),
                  (middle - 0.06 * unit, middle + 0.15 * unit), (middle - 0.02 * unit, middle + 0.02 * unit)])
    part.add(core, (226, 220, 255), 245, soft=1.0)
    return part


def arc_caster():
    """Draw the Arc Caster, a unit facing right: a coil of copper on two tracks, with a long rod that ends in a ball."""
    part = Part(1, 1)
    middle = MARGIN + 0.5 * ART
    unit = 1.3 * ART
    tracks = part.layer()
    for across in (-1, 1):
        tracks.box(middle - 0.46 * unit, middle + across * 0.25 * unit - 0.08 * unit, 0.66 * unit, 0.16 * unit,
                   radius=0.07 * unit)
    part.add(tracks, (38, 40, 46), 165, soft=1.5)
    rod = part.layer()
    rod.line([(middle, middle), (middle + 0.46 * unit, middle)], 0.08 * unit)
    part.add(rod, TIN, 205, soft=1.5)
    ball = part.layer()
    ball.circle(middle + 0.48 * unit, middle, 0.1 * unit)
    part.add(ball, (238, 232, 214), 235, soft=2.0)
    wire = part.layer()
    wire.circle(middle - 0.14 * unit, middle, 0.26 * unit)
    part.add(wire, (186, 110, 48), 225, soft=2.5)
    turns = part.layer()
    for rank in range(1, 3):
        radius = (0.26 - rank * 0.055) * unit
        turns.draw.ellipse(((middle - 0.14 * unit - radius) * SUPER, (middle - radius) * SUPER,
                            (middle - 0.14 * unit + radius) * SUPER, (middle + radius) * SUPER), outline=255, width=3)
    part.add(turns, (240, 164, 84), 232)
    core = part.layer()
    core.circle(middle - 0.14 * unit, middle, 0.09 * unit)
    part.add(core, (226, 220, 255), 250, soft=2.0)
    return part


def spark_gap():
    """Draw a spark gap: two balls of tin on their rods, face to face on a pale ceramic base."""
    part = Part(2, 2)
    center = MARGIN + ART
    ends = part.layer()
    for side in (0.06, 1.62):
        ends.box(MARGIN + side * ART, MARGIN + 0.5 * ART, 0.32 * ART, 1.0 * ART, radius=3)
    part.add(ends, gradient(part.size, TIN, TIN_DARK), 90, soft=1.5)
    base = part.layer()
    base.box(MARGIN + 0.2 * ART, MARGIN + 0.16 * ART, 1.6 * ART, 1.68 * ART, radius=0.2 * ART)
    part.add(base, (214, 208, 196), 150, soft=2.5)
    well = part.layer()
    well.circle(center, center, 0.6 * ART)
    part.add(well, (52, 50, 62), 160, soft=2.0)
    rods = part.layer()
    for across in (-1, 1):
        rods.line([(center + across * 0.72 * ART, center), (center + across * 0.24 * ART, center)], 0.12 * ART)
    part.add(rods, GOLD, 200, soft=1.5)
    balls = part.layer()
    for across in (-1, 1):
        balls.circle(center + across * 0.25 * ART, center, 0.17 * ART)
    part.add(balls, (236, 238, 242), 245, soft=3.0)
    return part


def thermistor():
    """Draw a thermistor: a dark bead of glass with its sign, between two ends of tin."""
    part = Part(2, 1)

    def bead(target):
        drop = target.layer()
        drop.circle(MARGIN + ART, MARGIN + 0.5 * ART, 0.3 * ART)
        target.add(drop, (150, 44, 34), 236, soft=3.0)
        sign = target.layer()
        sign.line([(MARGIN + 0.82 * ART, MARGIN + 0.66 * ART), (MARGIN + 1.18 * ART, MARGIN + 0.34 * ART)], 2.4)
        target.add(sign, (244, 214, 200), 238)

    two_ends(part, TIN, (70, 30, 28), 190, bead)
    return part


def crystal():
    """Draw a crystal: a long can of bright metal with its frequency."""
    part = Part(2, 1)
    base = part.layer()
    base.box(MARGIN + 0.1 * ART, MARGIN + 0.12 * ART, 1.8 * ART, 0.76 * ART, radius=0.3 * ART)
    part.add(base, (120, 126, 134), 120, soft=1.5)
    can = part.layer()
    can.box(MARGIN + 0.2 * ART, MARGIN + 0.2 * ART, 1.6 * ART, 0.6 * ART, radius=0.28 * ART)
    part.add(can, gradient(part.size, (236, 240, 244), (164, 170, 178)), 220, soft=3.0)
    text = part.layer()
    size = 0.26 * ART
    text.text("8.00", MARGIN + ART - text_width("8.00", size) / 2, MARGIN + 0.37 * ART, size, 2.0)
    part.add(text, (70, 76, 84), 221)
    return part


def thermopile():
    """Draw a thermopile: rows of two metals in series between two pale plates, and its two wires."""
    part = Part(2, 2)
    plate = part.layer()
    plate.box(MARGIN + 0.12 * ART, MARGIN + 0.12 * ART, 1.76 * ART, 1.76 * ART, radius=0.08 * ART)
    part.add(plate, (222, 220, 210), 110, soft=1.5)
    for tone, first in (((178, 92, 52), 0), ((92, 110, 140), 1)):
        legs_of_pile = part.layer()
        for rank in range(36):
            column, row = rank % 6, rank // 6
            if (column + row) % 2 == first:
                legs_of_pile.box(MARGIN + (0.27 + column * 0.25) * ART, MARGIN + (0.27 + row * 0.25) * ART, 0.2 * ART,
                                 0.2 * ART, radius=2)
        part.add(legs_of_pile, tone, 190, soft=1.5)
    wires = part.layer()
    wires.line([(MARGIN + 0.02 * ART, MARGIN + 0.5 * ART), (MARGIN + 0.3 * ART, MARGIN + 0.5 * ART)], 0.1 * ART)
    wires.line([(MARGIN + 1.7 * ART, MARGIN + 1.5 * ART), (MARGIN + 1.98 * ART, MARGIN + 1.5 * ART)], 0.1 * ART)
    part.add(wires, GOLD, 200, soft=1.5)
    return part


def supercapacitor():
    """Draw a supercapacitor: a wide blue cell with a band of metal and its two signs."""
    part = Part(2, 2)
    center = MARGIN + ART
    base = part.layer()
    base.box(MARGIN + 0.08 * ART, MARGIN + 0.08 * ART, 1.84 * ART, 1.84 * ART, radius=0.16 * ART)
    part.add(base, (30, 31, 34), 60, soft=1.5)
    cell = part.layer()
    cell.circle(center, center, 0.88 * ART)
    part.add(cell, gradient(part.size, (62, 108, 186), (30, 58, 122)), 240, soft=4.0)
    cap = part.layer()
    cap.circle(center, center, 0.56 * ART)
    part.add(cap, gradient(part.size, (226, 230, 234), (150, 156, 164)), 250, soft=3.0)
    signs = part.layer()
    signs.line([(center - 0.38 * ART, center), (center - 0.1 * ART, center)], 4.0)
    signs.line([(center + 0.1 * ART, center), (center + 0.38 * ART, center)], 4.0)
    signs.line([(center + 0.24 * ART, center - 0.14 * ART), (center + 0.24 * ART, center + 0.14 * ART)], 4.0)
    part.add(signs, (40, 44, 52), 251)
    return part


def chipset():
    """Draw a chipset: a green package on its legs, with a bare die of metal between small resistors, and its name."""
    part = Part(4, 4)
    legs(part, 6, 0.6)
    body = part.layer()
    body.box(MARGIN + 0.5 * ART, MARGIN + 0.5 * ART, 3.0 * ART, 3.0 * ART, radius=0.08 * ART)
    part.add(body, (26, 74, 62), 150, soft=2.5)
    small = part.layer()
    for rank in range(6):
        along = MARGIN + (0.78 + rank * 0.44) * ART
        small.box(along, MARGIN + 0.64 * ART, 0.24 * ART, 0.14 * ART)
        small.box(along, MARGIN + 3.22 * ART, 0.24 * ART, 0.14 * ART)
    part.add(small, BODY_TAN, 170, soft=1.0)
    die = part.layer()
    die.box(MARGIN + 1.1 * ART, MARGIN + 1.1 * ART, 1.8 * ART, 1.8 * ART, radius=0.05 * ART)
    part.add(die, gradient(part.size, (168, 178, 196), (104, 112, 134)), 214, soft=2.5)
    text = part.layer()
    size = 0.26 * ART
    text.text("VD-Q35", MARGIN + 2 * ART - text_width("VD-Q35", size) / 2, MARGIN + 1.87 * ART, size, 2.0)
    part.add(text, (52, 58, 72), 215)
    return part


def sign_plate(color):
    """Draw the plate of a sign of the ring of choices, which stands on no footprint."""
    part = Part(2, 2)
    plate = part.layer()
    plate.box(MARGIN + 0.1 * ART, MARGIN + 0.1 * ART, 1.8 * ART, 1.8 * ART, radius=0.3 * ART)
    part.add(plate, color, 150, soft=2.5)
    return part


def overclock():
    """Draw the sign of an overclock: two arrows forward."""
    part = sign_plate((120, 44, 24))
    arrows = part.layer()
    for left in (0.36, 0.96):
        arrows.polygon([(MARGIN + left * ART, MARGIN + 0.5 * ART), (MARGIN + (left + 0.64) * ART, MARGIN + ART),
                        (MARGIN + left * ART, MARGIN + 1.5 * ART)])
    part.add(arrows, (255, 196, 90), 220, soft=2.0)
    return part


def photocells():
    """Draw the sign of the photocells: dark blue cells between lines of silver."""
    part = sign_plate((196, 202, 210))
    cells = part.layer()
    for rank in range(9):
        cells.box(MARGIN + (0.26 + rank % 3 * 0.51) * ART, MARGIN + (0.26 + rank // 3 * 0.51) * ART, 0.46 * ART,
                  0.46 * ART, radius=3)
    part.add(cells, gradient(part.size, (48, 78, 168), (20, 32, 92)), 170, soft=1.5)
    return part


# The disc under a unit and the ring around a selected one: their radius in cells and the opacity of their middle, the
# width of their edge in pixels, and how many times larger they are drawn to be smooth.
DISCS = (("side-disc", 0.62, 96), ("ring", 0.8, 0))
DISC_EDGE = 5
DISC_SMOOTH = 4

PARTS = (("resistor", resistor), ("diode", diode), ("led", led), ("fuse", fuse), ("capacitor", capacitor),
         ("coil", coil), ("transistor", transistor), ("microprocessor", microprocessor),
         ("transformer", transformer), ("solderer", solderer), ("smelter", smelter),
         ("static", static), ("arc-caster", arc_caster), ("spark-gap", spark_gap), ("thermistor", thermistor),
         ("crystal", crystal), ("thermopile", thermopile), ("supercapacitor", supercapacitor), ("chipset", chipset),
         ("overclock", overclock), ("photocells", photocells))


def disc(radius, inside):
    """Draw a disc, white to take any color: its edge, and what the middle keeps of the opacity, from 0 to 255."""
    side = 2 * math.ceil(radius + DISC_EDGE)
    big = Image.new("L", (side * DISC_SMOOTH, side * DISC_SMOOTH), 0)
    middle = side * DISC_SMOOTH / 2
    draw = ImageDraw.Draw(big)
    for reach, alpha in ((radius + DISC_EDGE / 2, 255), (radius - DISC_EDGE / 2, inside)):
        reach *= DISC_SMOOTH
        draw.ellipse((middle - reach, middle - reach, middle + reach, middle + reach), fill=alpha)
    alpha = big.resize((side, side), Image.LANCZOS)
    return Image.merge("RGBA", (*Image.new("RGB", (side, side), (255, 255, 255)).split(), alpha))


# The pictures of the ring that stand for no object: flat, without a shadow.
SIGNS = ("overclock", "photocells")
# How high the top of each one is over the board, in pixels: how far the lamp throws its shadow, and whether it stops the
# small lights.
RISES = {"resistor": 10, "diode": 13, "led": 13, "fuse": 12, "capacitor": 46, "coil": 28, "transistor": 22,
         "microprocessor": 20, "transformer": 50, "solderer": 22, "smelter": 22,
         "static": 20, "arc-caster": 24, "spark-gap": 20, "thermistor": 14, "crystal": 16, "thermopile": 16,
         "supercapacitor": 38, "chipset": 18, "overclock": 0, "photocells": 0}
RISE = 16


def part_files():
    """Return the files of the components: their sheet, its relief and the place of each one."""
    drawn = [(name, draw()) for name, draw in PARTS]
    discs = [(name, disc(radius * ART, inside)) for name, radius, inside in DISCS]
    width = sum(part.size[0] for _, part in drawn) + sum(picture.width for _, picture in discs)
    height = max(part.size[1] for _, part in drawn)
    sheet = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    relief = Image.new("RGBA", (width, height), (128, 128, 255, 0))
    shadows = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    places = {}
    left = 0
    for name, part in drawn:
        picture, normals, shadow = part.get()
        sheet.paste(picture, (left, 0))
        relief.paste(normals, (left, 0))
        shadows.paste(shadow, (left, 0))
        places[name] = {"x": left, "y": 0, "width": part.size[0], "height": part.size[1], "cells": list(part.cells),
                        "rise": RISES.get(name, RISE)}
        left += part.size[0]
    for name, picture in discs:
        sheet.paste(picture, (left, 0))
        places[name] = {"x": left, "y": 0, "width": picture.width, "height": picture.height, "cells": [1, 1], "rise": 0}
        left += picture.width
    data = {"format": "game.parts", "version": 1, "art": ART, "margin": MARGIN, "width": width, "height": height,
            "parts": places}
    return {"parts/parts.png": png(sheet), "parts/parts-normal.png": png(relief),
            "parts/parts-shadow.png": png(shadows),
            "parts/parts.json": (json.dumps(data, indent=2) + "\n").encode("utf-8")}, sheet


# ---------------------------------------------------------------------------------------------------------------------
# Effects


def effect_files():
    """Return the files of the effects: the glow of a pulse of current, and the noise of the solder that melts."""
    half = (GLOW - 1) / 2
    values = []
    for row in range(GLOW):
        for column in range(GLOW):
            reach = max(0.0, 1.0 - math.hypot(column - half, row - half) / half)
            values.append(round(255 * reach * reach * (3 - 2 * reach)))
    alpha = Image.frombytes("L", (GLOW, GLOW), bytes(values))
    glow = Image.merge("RGBA", (*Image.new("RGB", (GLOW, GLOW), (255, 255, 255)).split(), alpha))
    grains = random.Random(NOISE)
    noise = Image.frombytes("L", (NOISE, NOISE), bytes(grains.randrange(256) for _ in range(NOISE * NOISE)))
    around = Image.new("L", (3 * NOISE, 3 * NOISE))
    for row in range(3):
        for column in range(3):
            around.paste(noise, (column * NOISE, row * NOISE))
    inside = (NOISE, NOISE, 2 * NOISE, 2 * NOISE)
    smooth = ImageOps.autocontrast(around.filter(ImageFilter.GaussianBlur(3)).crop(inside))
    water, relief = drops()
    return {"effects/glow.png": png(glow), "effects/noise.png": png(smooth), "effects/drops.png": png(water),
            "effects/drops-normal.png": png(relief)}


def drops():
    """Return the drops of water of a humid place, which repeat every two cells, and their relief."""
    places = random.Random(DROPS)
    picture = Image.new("RGBA", (DROPS, DROPS), (150, 190, 214, 0))
    heights = Image.new("L", (DROPS, DROPS), 0)
    taken = []
    for radius in (13, 11, 10, 8, 8, 7, 6, 6, 5, 5, 5, 4, 4, 4, 4, 3, 3, 3, 3, 3):
        for _ in range(60):
            x, y = places.randrange(DROPS), places.randrange(DROPS)
            near = [math.hypot((x - other_x + DROPS / 2) % DROPS - DROPS / 2,
                               (y - other_y + DROPS / 2) % DROPS - DROPS / 2) - other for other_x, other_y, other in taken]
            if min(near, default=DROPS) > radius + 3:
                taken.append((x, y, radius))
                drop(picture, heights, x, y, radius, places.uniform(0.0, 360.0))
                break
    return picture, normal_map(heights, picture.getchannel("A"))


def drop(picture, heights, x, y, radius, turn):
    """Draw a drop of water: clear, darker on the side of the light, brighter on the other one, with a glint."""
    wide = radius + 3
    for row in range(-wide, wide + 1):
        for column in range(-wide, wide + 1):
            angle = math.atan2(row, column)
            edge = radius * (1 + 0.14 * math.sin(2 * angle + turn) + 0.07 * math.sin(3 * angle + 2 * turn))
            inside = edge - math.hypot(column, row)
            if inside > 0:
                place = ((x + column) % DROPS, (y + row) % DROPS)
                side = (column + row) / (1.42 * edge)
                glint = max(0.0, 1 - math.hypot(column / edge + 0.38, row / edge + 0.42) / 0.26)
                light = max(0.0, min(1.0, 0.45 + 0.5 * side + glint))
                color = tuple(round(low + (high - low) * light) for low, high in ((40, 214), (72, 236), (92, 248)))
                alpha = min(1.0, inside / 1.5) * min(1.0, 0.3 + 0.35 * abs(side) + glint)
                picture.putpixel(place, (*color, round(255 * alpha)))
                heights.putpixel(place, round(150 * min(1.0, inside / edge * 1.6) * radius / 13))


def font_files():
    """Return the letters of the silkscreen as lines, x then y of each point, Y down, and their accents."""
    glyphs = dict(GLYPHS)
    for letter in ACCENTED:
        base, accent = unicodedata.normalize("NFD", letter)
        glyphs[letter] = GLYPHS[base] + ACCENTS[accent]
    lines = [f'    {json.dumps(letter, ensure_ascii=False)}: '
             + json.dumps([[value for point in line for value in point] for line in strokes])
             for letter, strokes in sorted(glyphs.items())]
    return {"fonts/silk.json": ('{\n  "format": "game.font",\n  "version": 1,\n  "width": 4,\n  "height": 6,\n'
                                + '  "glyphs": {\n' + ",\n".join(lines) + "\n  }\n}\n").encode("utf-8")}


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
    files.update(font_files())
    themes = read_themes(resources)
    boards = sorted(SOURCES.glob("*.json"))
    if not boards:
        fail(f"no board file in {SOURCES}")
    written = []
    for path in boards:
        made, board, picture = board_files(path, themes)
        files.update(made)
        written += [Path(name).name for name in made]
        previews[path.stem] = (board, picture, sheet, json.loads(parts["parts/parts.json"]))
    comment = "Written by game/src/assets/generate-board.py"
    files["boards/provenance.json"] = provenance(written, comment)
    files["parts/provenance.json"] = provenance(["parts.png", "parts-normal.png", "parts-shadow.png", "parts.json"], comment)
    files["effects/provenance.json"] = provenance(["glow.png", "noise.png", "drops.png", "drops-normal.png"], comment)
    files["fonts/provenance.json"] = provenance(["silk.json"], comment)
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
