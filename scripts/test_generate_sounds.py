#!/usr/bin/env python3
"""Tests of game/src/assets/generate-sounds.py (python3 scripts/test_generate_sounds.py, Python 3 alone).

They write the sounds in memory, compare them with the committed ones, and check what the game expects of them.
"""
import contextlib
import importlib.util
import io
import re
import tempfile
import unittest
import wave
from array import array
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "game/src/assets/generate-sounds.py"
SPEC = importlib.util.spec_from_file_location("generate_sounds", SCRIPT)
GENERATOR = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(GENERATOR)
JAVA = ROOT / "game/src/main/java/com/b3dgs/voltagedamper"


def names(source, pattern):
    """Return the names an enumeration in Java gives to its constants."""
    return set(re.findall(pattern, (JAVA / source).read_text(encoding="utf-8"), re.MULTILINE))


class GenerateSoundsTest(unittest.TestCase):
    """The generated sounds against the committed ones and the code of the game."""

    @classmethod
    def setUpClass(cls):
        cls.folder = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.folder.cleanup)
        with contextlib.redirect_stdout(io.StringIO()):
            GENERATOR.main(["--output", cls.folder.name])
        root = Path(cls.folder.name)
        cls.files = {path.relative_to(root).as_posix(): path.read_bytes() for path in root.rglob("*") if path.is_file()}

    def read(self, name):
        """Return the samples of a sound."""
        with wave.open(io.BytesIO(self.files[name])) as sound:
            self.assertEqual((1, 2, GENERATOR.RATE), sound.getparams()[:3], name)
            return array("h", sound.readframes(sound.getnframes()))

    def test_committed(self):
        """The resources of the game are the files of the generator, all of them and no other."""
        for folder in ("sounds", "music"):
            committed = {f"{folder}/{path.name}": path.read_bytes() for path in (GENERATOR.RESOURCES / folder).iterdir()}
            self.assertEqual(committed, {name: data for name, data in self.files.items() if name.startswith(folder)})

    def test_names(self):
        """Each component, each unit and each other sound of the game has its file, and no file is useless."""
        parts = names("roster/ComponentKind.java", r'^    [A-Z_]+\("([a-z-]+)", FootprintSize')
        parts |= names("roster/UnitKind.java", r'^    [A-Z_]+\("([a-z-]+)", \d')
        self.assertEqual(19, len(parts))
        expected = {f"sounds/part-{part}.wav" for part in parts}
        expected |= {f"sounds/arc-{part}.wav" for part in ("static", "arc-caster", "spark-gap")}
        expected |= {f"sounds/{name}.wav" for name in names("audio/Cue.java", r'^    [A-Z_]+\("([a-z-]+)"')}
        expected.add("sounds/hum.wav")
        self.assertEqual(expected, {name for name in self.files if re.fullmatch(r"sounds/.*\.wav", name)})

    def test_levels(self):
        """No sound is cut at the limit of its samples, none is silent, and each effect lasts 10 seconds at most."""
        for name in self.files:
            if name.endswith(".wav"):
                samples = self.read(name)
                loudest = max(abs(sample) for sample in samples)
                self.assertGreater(loudest, 8000, name)
                self.assertLessEqual(loudest, GENERATOR.PEAK, name)
                self.assertLess(abs(sum(samples)) / len(samples), 200, name)
                if name.startswith("sounds/"):
                    self.assertLess(len(samples), 10 * GENERATOR.RATE, name)


if __name__ == "__main__":
    unittest.main()
