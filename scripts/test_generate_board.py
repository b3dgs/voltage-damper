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
        for folder in ("parts", "effects"):
            committed = {f"{folder}/{path.name}" for path in (GENERATOR.RESOURCES / folder).iterdir()}
            self.assertEqual({name for name in self.files if name.startswith(folder + "/")}, committed)

    def test_sizes_of_the_game(self):
        """The sizes the game reads the pictures with are those of the generator."""
        self.assertEqual(GENERATOR.ART, constant("BoardView.java", "ART"))
        self.assertEqual(GENERATOR.CHUNK, constant("BoardTextures.java", "CHUNK"))
        self.assertEqual(GENERATOR.MAP, constant("BoardTextures.java", "MAP_SCALE"))
        self.assertEqual(GENERATOR.GLOW, constant("BoardTextures.java", "GLOW_SIZE"))

    def test_board(self):
        """A board is cut in squares with their relief, rows from the top, and has its small picture."""
        board = json.loads((GENERATOR.RESOURCES / "boards/radio.json").read_text(encoding="utf-8"))
        side = GENERATOR.CHUNK * GENERATOR.ART
        columns, rows = board["width"] // GENERATOR.CHUNK, board["height"] // GENERATOR.CHUNK
        for column in range(columns):
            for row in range(rows):
                self.assertEqual((side, side), self.picture(f"boards/radio-{column}-{row}.png").size)
                relief = self.picture(f"boards/radio-{column}-{row}-normal.png")
                self.assertEqual((side, side), relief.size)
                self.assertGreater(relief.convert("RGB").getpixel((3, 3))[2], 200, "a flat place faces the viewer")
        self.assertNotIn(f"boards/radio-{columns}-0.png", self.files)
        self.assertNotIn(f"boards/radio-0-{rows}.png", self.files)
        self.assertEqual((board["width"] * GENERATOR.MAP, board["height"] * GENERATOR.MAP),
                         self.picture("boards/radio-map.png").size)

    def test_board_file(self):
        """The footprints of the board are inside it and apart, and each component stands on one, with a picture."""
        board = json.loads((GENERATOR.RESOURCES / "boards/radio.json").read_text(encoding="utf-8"))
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
        """Each component has its place in the sheet, its cells with a margin, and the relief has the same size."""
        sheet = self.picture("parts/parts.png")
        self.assertEqual(sheet.size, self.picture("parts/parts-normal.png").size)
        data = json.loads(self.files["parts/parts.json"])
        self.assertEqual("game.parts", data["format"])
        self.assertEqual(GENERATOR.ART, data["art"])
        right = 0
        for name, place in data["parts"].items():
            self.assertEqual(right, place["x"], name)
            self.assertEqual(place["cells"][0] * GENERATOR.ART + 2 * GENERATOR.MARGIN, place["width"], name)
            self.assertEqual(place["cells"][1] * GENERATOR.ART + 2 * GENERATOR.MARGIN, place["height"], name)
            self.assertLessEqual(place["y"] + place["height"], sheet.size[1], name)
            box = (place["x"], place["y"], place["x"] + place["width"], place["y"] + place["height"])
            self.assertIsNotNone(sheet.crop(box).getchannel("A").getbbox(), name)
            right += place["width"]
        self.assertEqual(sheet.size[0], right)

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

    def test_provenance(self):
        """Every generated file has its entry, and the board file is told written by hand."""
        for folder in ("boards", "parts", "effects"):
            entries = json.loads(self.files[f"{folder}/provenance.json"])["files"]
            names = {Path(name).name for name in self.files if name.startswith(folder + "/")} - {"provenance.json"}
            self.assertEqual(names, set(entries) - {"radio.json"}, folder)
        self.assertIn("radio.json", json.loads(self.files["boards/provenance.json"])["files"])


if __name__ == "__main__":
    unittest.main()
