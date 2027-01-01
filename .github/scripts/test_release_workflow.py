"""Exercise the Python validation steps used by the manual Release workflow."""

import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import textwrap
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / "workflows" / "release.yml"


def python_step(step_id):
    workflow = WORKFLOW.read_text(encoding="utf-8")
    step = workflow.split(f"\n        id: {step_id}\n", 1)[1]
    heredoc = step.split("python3 - <<'PY'\n", 1)[1]
    return textwrap.dedent(heredoc.split("\n          PY\n", 1)[0])


class ReleaseVersionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.validator = python_step("version")

    def setUp(self):
        workspace = tempfile.TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        self.output = self.root / "github-output"

        resources = self.root / "paper/src/main/resources"
        resources.mkdir(parents=True)
        (resources / "plugin.yml").write_text("api-version: '26.1.2'\n", encoding="utf-8")
        (self.root / "paper/compatibility.json").write_text(json.dumps({
            "java": 25,
            "minimum": "26.1.2",
            "maximum": "26.2",
            "versions": [
                {"minecraft": version, "build": 1, "channel": "STABLE", "sha256": "a" * 64}
                for version in ("26.1.2", "26.2")
            ],
        }), encoding="utf-8")

    def validate(self, declaration, minecraft="26.1.2"):
        (self.root / "build.gradle.kts").write_text(declaration, encoding="utf-8")
        return subprocess.run(
            [sys.executable, "-c", self.validator],
            cwd=self.root,
            env={**os.environ, "GITHUB_OUTPUT": str(self.output), "VELOCITY_SMOKE_MINECRAFT": minecraft},
            capture_output=True,
            text=True,
            timeout=10,
        )

    def test_beta_is_prerelease_and_not_latest(self):
        result = self.validate('allprojects {\n    version = "0.4.0-beta.1"\n}\n')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding="utf-8").splitlines()[:4], [
            "version=0.4.0-beta.1", "prerelease=true", "make-latest=false", "modrinth-version-type=beta",
        ])
        self.assertIn("velocity-game-version=26.1.2\n", self.output.read_text(encoding="utf-8"))

    def test_stable_keeps_default_latest_behavior(self):
        result = self.validate('  version = "0.4.0" // stable\n')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.output.read_text(encoding="utf-8").splitlines()[:4], [
            "version=0.4.0", "prerelease=false", "make-latest=", "modrinth-version-type=release",
        ])

    def test_rejects_invalid_version_before_writing_outputs(self):
        for version in ("0.4", "v0.4.0", "00.4.0", "0.4.0-beta", "0.4.0-beta.01",
                        "0.4.0-rc.1", "0.4.0+local", "0.4.0-beta.1;exit 0", "0.4.0-beta.１"):
            with self.subTest(version=version):
                result = self.validate(f'  version = "{version}"\n')
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("Expected a literal version", result.stderr)
                self.assertFalse(self.output.exists())

    def test_rejects_missing_or_duplicate_assignments(self):
        for declaration in ('// version = "0.4.0"\n', 'version = "0.4.0"\nversion = value\n'):
            with self.subTest(declaration=declaration):
                result = self.validate(declaration)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("Expected exactly one version assignment", result.stderr)
                self.assertFalse(self.output.exists())

    def test_rejects_unpinned_velocity_minecraft(self):
        result = self.validate('version = "0.4.0"\n', minecraft="26.3")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Velocity sync must use a pinned Minecraft version", result.stderr)
        self.assertFalse(self.output.exists())


class ReleaseAssetsTest(unittest.TestCase):
    def test_only_exact_ten_assets_are_accepted(self):
        version = "0.4.0-beta.1"
        paper_name = f"EClean-Modern-abc0123-{version}-paper.jar"
        paper = f"paper/build/libs/{paper_name}"
        velocity = f"velocity/build/libs/EClean-Modern-{version}-velocity.jar"
        mods = [
            f"{loader}/build/{minecraft}/libs/EClean-Modern-{version}-{loader}-mc{minecraft}.jar"
            for loader in ("fabric", "neoforge")
            for minecraft in ("26.1.2", "26.2", "26.3", "26.4")
        ]
        assets = [paper, velocity, *mods]
        stale_paper = paper.replace("abc0123", "bee0123")
        checker = (
            "from unittest.mock import patch\n"
            "with patch('subprocess.check_output', return_value='abc0123\\n'):\n"
            + textwrap.indent(python_step("assets"), "    ")
        )

        with tempfile.TemporaryDirectory() as workspace:
            root = Path(workspace)
            output = root / "github-output"
            for path in [stale_paper, *assets[1:]]:
                (root / path).parent.mkdir(parents=True, exist_ok=True)
                (root / path).write_bytes(b"mock jar")

            def validate():
                return subprocess.run(
                    [sys.executable, "-c", checker],
                    cwd=root,
                    env={**os.environ, "GITHUB_OUTPUT": str(output), "RELEASE_VERSION": version},
                    capture_output=True,
                    text=True,
                    timeout=10,
                )

            result = validate()
            self.assertNotEqual(result.returncode, 0)
            self.assertIn(paper, result.stderr)
            self.assertFalse(output.exists())

            (root / paper).write_bytes(b"mock jar")
            result = validate()
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual(output.read_text(encoding="utf-8").splitlines(), [
                f"paper-file={paper_name}", "files<<RELEASE_ASSETS", *assets, "RELEASE_ASSETS",
            ])


if __name__ == "__main__":
    unittest.main()
