import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

from trim_icons import PREFIX, trim_icons


class TrimIconTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.folder = Path(temp.name)
        self.target = self.folder / "material-icons-extended-desktop-1.jar"
        self.first = PREFIX + "filled/PlayKt"
        self.second = PREFIX + "automirrored/filled/PlayKt"
        with ZipFile(self.target, "w") as icons:
            icons.writestr(self.first + ".class", self.second.encode())
            icons.writestr(self.second + ".class", self.first.encode())
            icons.writestr(PREFIX + "filled/UnusedKt.class", b"")
            icons.writestr("META-INF/LICENSE", b"keep")
        with ZipFile(self.folder / "ui.jar", "w") as ui:
            ui.writestr("Controls.class", b"L" + self.first.encode() + b";")

    def test_transitive_references_and_notices_survive_repeated_packaging(self):
        for _ in range(2):
            trim_icons(self.folder)
            with ZipFile(self.target) as icons:
                self.assertEqual(set(icons.namelist()), {
                    self.first + ".class", self.second + ".class", "META-INF/LICENSE",
                })
                self.assertEqual(icons.read("META-INF/LICENSE"), b"keep")

    def test_signed_archive_is_unchanged(self):
        with ZipFile(self.target, "a") as icons:
            icons.writestr("META-INF/TEST.SF", b"")
        before = self.target.read_bytes()
        trim_icons(self.folder)
        self.assertEqual(before, self.target.read_bytes())


if __name__ == "__main__":
    unittest.main()
