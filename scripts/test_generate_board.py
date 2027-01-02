"""Unit tests of game/src/assets/generate-board.py: python3 -I scripts/test_generate_board.py

They need Pillow, as the generator does: without it they fail with its message."""
import contextlib
import importlib.util
import io
import json
from pathlib import Path
import re
import sys
import tempfile
import unittest

from PIL import Image

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parents[1]
SPEC = importlib.util.spec_from_file_location("generate_board", ROOT / "game/src/assets/generate-board.py")
GENERATOR = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(GENERATOR)
VIEW = ROOT / "game/src/main/java/com/b3dgs/voltagedamper/view"


def constant(source, name):
    """Return the whole number a Java source gives a constant."""
    found = re.search(rf"\b{name} = (\d+);", (VIEW / source).read_text(encoding="utf-8"))
    if not found:
        raise ValueError(f"{source} has no constant {name}")
    return int(found.group(1))


class GenerateBoardTest(unittest.TestCase):
    """The generated pictures against the committed ones and the code of the game."""

    @classmethod
    def setUpClass(cls):
        cls.files, _ = GENERATOR.generate(GENERATOR.RESOURCES)

    def picture(self, name):
        """Return a generated picture."""
        return Image.open(io.BytesIO(self.files[name]))

    def test_check(self):
        """Two runs give the same bytes, and the committed files are those of the generator."""
        output = io.StringIO()
        with contextlib.redirect_stdout(output):
            GENERATOR.main(["--check"])
        self.assertIn("as committed", output.getvalue())

    def test_output(self):
        """Another folder gets every file, and the resources of the game hold no file the generator forgot."""
        with tempfile.TemporaryDirectory() as folder, contextlib.redirect_stdout(io.StringIO()):
            GENERATOR.main(["--output", folder])
            written = {path.relative_to(folder).as_posix() for path in Path(folder).rglob("*") if path.is_file()}
        self.assertEqual(set(self.files), written)
        for folder in ("boards", "parts", "effects", "fonts"):
            committed = {f"{folder}/{path.name}" for path in (GENERATOR.RESOURCES / folder).iterdir()}
            self.assertEqual({name for name in self.files if name.startswith(folder + "/")}, committed)

    def test_sizes_of_the_game(self):
        """The sizes the game reads the pictures with are those of the generator."""
        self.assertEqual(GENERATOR.ART, constant("BoardView.java", "ART"))
        self.assertEqual(GENERATOR.CHUNK, constant("BoardTextures.java", "CHUNK"))
        self.assertEqual(GENERATOR.MAP, constant("BoardTextures.java", "MAP_SCALE"))
        self.assertEqual(GENERATOR.GLOW, constant("BoardTextures.java", "GLOW_SIZE"))

    def test_board(self):
        """A board is cut in squares, rows from the top, with one relief and a small picture for each theme."""
        board = json.loads(self.files["boards/radio.json"])
        side = GENERATOR.CHUNK * GENERATOR.ART
        columns, rows = board["width"] // GENERATOR.CHUNK, board["height"] // GENERATOR.CHUNK
        themes = [theme["name"] for theme in GENERATOR.read_themes(GENERATOR.RESOURCES)]
        self.assertGreater(len(themes), 1)
        for column in range(columns):
            for row in range(rows):
                relief = self.picture(f"boards/radio-{column}-{row}-normal.png")
                self.assertEqual((side, side), relief.size)
                self.assertGreater(relief.convert("RGB").getpixel((3, 3))[2], 200, "a flat place faces the viewer")
                for theme in themes:
                    self.assertEqual((side, side), self.picture(f"boards/radio-{theme}-{column}-{row}.png").size)
        for theme in themes:
            self.assertNotIn(f"boards/radio-{theme}-{columns}-0.png", self.files)
            self.assertNotIn(f"boards/radio-{theme}-0-{rows}.png", self.files)
            self.assertEqual((board["width"] * GENERATOR.MAP, board["height"] * GENERATOR.MAP),
                             self.picture(f"boards/radio-{theme}-map.png").size)

    def test_themes(self):
        """Each theme gives the board its own colors: the mask is the color the small picture has the most."""
        themes = GENERATOR.read_themes(GENERATOR.RESOURCES)
        self.assertEqual(len(themes), len({theme["name"] for theme in themes}))
        seen = set()
        for theme in themes:
            small = self.picture(f"boards/radio-{theme['name']}-map.png").convert("RGB")
            most = max(small.getcolors(small.size[0] * small.size[1]))[1]
            mask = GENERATOR.rgb(theme["mask"])
            self.assertLess(max(abs(most[rank] - mask[rank]) for rank in range(3)), 48, theme["name"])
            seen.add(self.files[f"boards/radio-{theme['name']}-0-0.png"])
        self.assertEqual(len(themes), len(seen))

    def test_source(self):
        """The board of the game has the traces of its source, one more for each net, and its units."""
        source = json.loads((GENERATOR.SOURCES / "radio.json").read_text(encoding="utf-8"))
        board = json.loads(self.files["boards/radio.json"])
        self.assertEqual(len(source["traces"]) + len(source["nets"]), len(board["traces"]))
        self.assertEqual(source["traces"], board["traces"][:len(source["traces"])])
        self.assertEqual(source["footprints"], board["footprints"])
        self.assertEqual(source["units"], board["units"])
        for member in ("nets", "decor", "fill"):
            self.assertNotIn(member, board)
        again, decor = GENERATOR.dress(source)
        self.assertEqual(board, again)
        self.assertEqual(decor, GENERATOR.dress(source)[1])
        self.assertGreater(len(decor), len(source["decor"]))

    def test_turned(self):
        """A board that asks for it has each routed trace twice, the second one after half a turn of the board."""
        source = json.loads((GENERATOR.SOURCES / "console.json").read_text(encoding="utf-8"))
        board = json.loads(self.files["boards/console.json"])
        routed = board["traces"][len(source["traces"]):]
        self.assertTrue(source["turned"])
        self.assertNotIn("turned", board)
        self.assertEqual(2 * len(source["nets"]), len(routed))
        for one, other in zip(routed[::2], routed[1::2]):
            self.assertEqual(one["width"], other["width"])
            for rank in range(0, len(one["points"]), 2):
                self.assertAlmostEqual(source["width"], one["points"][rank] + other["points"][rank], 2)
                self.assertAlmostEqual(source["height"], one["points"][rank + 1] + other["points"][rank + 1], 2)

    def test_board_file(self):
        """The footprints of the board are inside it and apart, and each component stands on one, with a picture."""
        board = json.loads(self.files["boards/radio.json"])
        parts = json.loads(self.files["parts/parts.json"])["parts"]
        taken = {}
        for footprint in board["footprints"]:
            width, height = GENERATOR.footprint_cells(footprint)
            self.assertGreaterEqual(footprint["x"], 0, footprint["id"])
            self.assertGreaterEqual(footprint["y"], 0, footprint["id"])
            self.assertLessEqual(footprint["x"] + width, board["width"], footprint["id"])
            self.assertLessEqual(footprint["y"] + height, board["height"], footprint["id"])
            for x in range(footprint["x"], footprint["x"] + width):
                for y in range(footprint["y"], footprint["y"] + height):
                    self.assertNotIn((x, y), taken, footprint["id"])
                    taken[(x, y)] = footprint["id"]
        footprints = {footprint["id"]: footprint for footprint in board["footprints"]}
        self.assertEqual(len(board["footprints"]), len(footprints))
        for placed in board["parts"]:
            self.assertIn(placed["footprint"], footprints)
            cells = GENERATOR.SIZES[footprints[placed["footprint"]]["size"]]
            self.assertEqual(list(cells), parts[placed["part"]]["cells"], placed)

    def test_parts(self):
        """Each component has its place in the sheet, its cells with a margin, its height and its soft shadow, and the
        relief and the shadows have the same size."""
        sheet = self.picture("parts/parts.png")
        self.assertEqual(sheet.size, self.picture("parts/parts-normal.png").size)
        shadows = self.picture("parts/parts-shadow.png")
        self.assertEqual(sheet.size, shadows.size)
        data = json.loads(self.files["parts/parts.json"])
        self.assertEqual(sheet.size, (data["width"], data["height"]))
        self.assertEqual("game.parts", data["format"])
        self.assertEqual(GENERATOR.ART, data["art"])
        radii = {name: radius for name, radius, _ in GENERATOR.DISCS}
        flat = (*radii, *GENERATOR.SIGNS)
        right = 0
        for name, place in data["parts"].items():
            self.assertEqual(right, place["x"], name)
            if name in radii:
                self.assertEqual(place["width"], place["height"], name)
                self.assertGreater(place["width"], 2 * radii[name] * GENERATOR.ART, name)
            else:
                self.assertEqual(place["cells"][0] * GENERATOR.ART + 2 * GENERATOR.MARGIN, place["width"], name)
                self.assertEqual(place["cells"][1] * GENERATOR.ART + 2 * GENERATOR.MARGIN, place["height"], name)
            self.assertLessEqual(place["y"] + place["height"], sheet.size[1], name)
            box = (place["x"], place["y"], place["x"] + place["width"], place["y"] + place["height"])
            self.assertIsNotNone(sheet.crop(box).getchannel("A").getbbox(), name)
            self.assertEqual(name not in flat, place["rise"] > 0, name)
            self.assertEqual(name not in radii, shadows.crop(box).getchannel("A").getextrema()[1] > 200, name)
            self.assertEqual(((0, 0),) * 3, shadows.crop(box).getextrema()[:3], name)
            right += place["width"]
        self.assertEqual(sheet.size[0], right)

    def test_font(self):
        """The font has the capitals, the digits and the accents, each one as lines of points inside its box."""
        font = json.loads(self.files["fonts/silk.json"])
        self.assertEqual("game.font", font["format"])
        for letter in "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 .,/+-ÉÇÑÜ":
            self.assertIn(letter, font["glyphs"])
        for letter, lines in font["glyphs"].items():
            for line in lines:
                self.assertGreaterEqual(len(line), 4, letter)
                self.assertEqual(0, len(line) % 2, letter)
                self.assertTrue(all(0 <= value <= font["width"] for value in line[::2]), letter)
                self.assertTrue(all(-2 <= value <= font["height"] + 2 for value in line[1::2]), letter)

    def test_glow(self):
        """The glow is white, full at its center and gone at its edges: added to the frame, its square never shows."""
        glow = self.picture("effects/glow.png").convert("RGBA")
        last = GENERATOR.GLOW - 1
        self.assertEqual((GENERATOR.GLOW, GENERATOR.GLOW), glow.size)
        self.assertGreater(glow.getpixel((last // 2, last // 2))[3], 250)
        for place in range(GENERATOR.GLOW):
            for edge in ((place, 0), (place, last), (0, place), (last, place)):
                self.assertEqual(0, glow.getpixel(edge)[3], edge)
        self.assertEqual((255, 255, 255), glow.getpixel((last // 2, last // 2))[:3])

    def test_noise(self):
        """The noise of the solder is gray, from black to white, and its edges meet when it repeats."""
        noise = self.picture("effects/noise.png")
        side = GENERATOR.NOISE
        self.assertEqual(((side, side), "L", (0, 255)), (noise.size, noise.mode, noise.getextrema()))
        for place in range(side):
            self.assertLess(abs(noise.getpixel((0, place)) - noise.getpixel((side - 1, place))), 64)
            self.assertLess(abs(noise.getpixel((place, 0)) - noise.getpixel((place, side - 1))), 64)

    def test_provenance(self):
        """Every generated file has its entry, the board file of the game too: its source is written by hand."""
        for folder in ("boards", "parts", "effects", "fonts"):
            entries = json.loads(self.files[f"{folder}/provenance.json"])["files"]
            names = {Path(name).name for name in self.files if name.startswith(folder + "/")} - {"provenance.json"}
            self.assertEqual(names, set(entries), folder)
            for name, entry in entries.items():
                self.assertEqual("generated", entry["source"], name)


if __name__ == "__main__":
    unittest.main()
