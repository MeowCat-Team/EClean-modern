"""Offline checks for the default Paper smoke artifact and unmodified install."""

from pathlib import Path
import runpy
import tempfile
import unittest
from zipfile import ZipFile


smoke = runpy.run_path(str(Path(__file__).with_name("paper-smoke.py")))


class PaperSmokeArtifactTest(unittest.TestCase):
    def test_default_only_loads_the_exact_universal_artifact_for_this_version(self):
        with tempfile.TemporaryDirectory() as workspace:
            root = Path(workspace).resolve()
            (root / "build.gradle.kts").write_text('version = "0.4.0-beta.2"\n', encoding="utf-8")
            jar = root / "universal/build/libs/EClean-Modern-0.4.0-beta.2-universal.jar"
            stale = root / "universal/build/libs/EClean-Modern-0.4.0-beta.1-universal.jar"
            stale.parent.mkdir(parents=True)
            stale.write_bytes(b"A different release's artifacts are not a fallback")
            with self.assertRaises(FileNotFoundError) as missing:
                smoke["resolve_plugin"](root, None)
            self.assertIn(str(jar), str(missing.exception))
            jar.touch()
            with self.assertRaises(FileNotFoundError):
                smoke["resolve_plugin"](root, None)
            with ZipFile(jar, "w") as archive:
                archive.writestr("plugin.yml", "api-version: '26.1.2'\n")
                archive.writestr("velocity-plugin.json", '{"id": "eclean"}')
            source = smoke["resolve_plugin"](root, None)
            self.assertEqual(source, jar)
            installed = root / "EClean-Modern-smoke.jar"
            audit = smoke["copy_plugin"](source, installed, None)
            self.assertEqual(installed.read_bytes(), jar.read_bytes())
            self.assertEqual(audit["tested_sha256"], audit["source_sha256"])


if __name__ == "__main__":
    unittest.main()
